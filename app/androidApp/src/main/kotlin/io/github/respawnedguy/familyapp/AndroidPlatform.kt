package io.github.respawnedguy.familyapp

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import io.github.respawnedguy.familyapp.data.BackupCrypto
import io.github.respawnedguy.familyapp.data.BackupFolder
import io.github.respawnedguy.familyapp.data.AiProvider
import io.github.respawnedguy.familyapp.data.HttpClaudeRecipeAi
import io.github.respawnedguy.familyapp.data.HttpGeminiRecipeAi
import io.github.respawnedguy.familyapp.data.AndroidTextStore
import io.github.respawnedguy.familyapp.data.HttpInstagramPages
import io.github.respawnedguy.familyapp.data.HttpMarkets
import io.github.respawnedguy.familyapp.data.HttpInstagramVideos
import io.github.respawnedguy.familyapp.data.RecipeAi
import io.github.respawnedguy.familyapp.data.PhotoCleanup
import io.github.respawnedguy.familyapp.data.ShareRejection
import io.github.respawnedguy.familyapp.data.SharedImage
import io.github.respawnedguy.familyapp.data.SharedInput
import io.github.respawnedguy.familyapp.data.StoredPhoto
import io.github.respawnedguy.familyapp.domain.DeviceInfo
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.ResourceUsage
import io.github.respawnedguy.familyapp.domain.contacts.ContactDraft
import io.github.respawnedguy.familyapp.presentation.BackupContent
import io.github.respawnedguy.familyapp.presentation.LocationResult
import io.github.respawnedguy.familyapp.presentation.PhotoResult
import io.github.respawnedguy.familyapp.presentation.PlatformServices
import io.github.respawnedguy.familyapp.presentation.RestoreRead
import io.github.respawnedguy.familyapp.presentation.SpeechInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Android side of [PlatformServices]. Lives in the Application; the current [MainActivity]
 * attaches itself so camera, folder picker and permission requests have an activity to run in.
 */
class AndroidPlatform(private val app: FamilyApplication) : PlatformServices {

    var activity: MainActivity? = null
    var allowOnlineSpeech: () -> Boolean = { false }

    override val speech: SpeechInput = AndroidSpeech(app, { activity }, { allowOnlineSpeech() })

    /** Caption of a shared Instagram post, fetched without login or yt-dlp (ADR 0007). */
    override val instagramPages = HttpInstagramPages()

    /** Invisible WebView without login, if Instagram refuses the plain fetch (ADR 0007, seen 27.11.2026). */
    override val instagramBrowser = WebViewInstagramPages(app)

    /** Video of a shared reel for Gemini, in the cache only while it is read (ADR 0008). */
    override val instagramVideos = HttpInstagramVideos(File(app.cacheDir, "instagram-video"))

    /** Reel cover or video frame as the recipe's picture, shrunk, in the private photo folder (TE-13). */
    override val recipePhotos = AndroidRecipePhotos(File(app.filesDir, "photos"))

    /** Weekly offers: plain, honest requests to the markets (docs/angebote-und-vorschlaege.md). */
    override val marketHttp = HttpMarkets()

    /** Shared recipe pages (Chefkoch, blogs): robots.txt, then one plain request (TE-14). */
    override val recipePages = HttpMarkets.forRecipePages()

    /** Offers read on this phone; a file of its own, not part of the family data or the backup. */
    override val offerStore = AndroidTextStore(File(app.filesDir, "angebote.json"))

    /** WLAN or another connection the system calls unmetered: only then offers are read by themselves. */
    override fun unmeteredNetwork(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        return caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
    }

    /** Optional, only with the API key from the settings; the key's prefix names the provider (ADR 0007, 0008). */
    override fun recipeAi(apiKey: String): RecipeAi? = when (AiProvider.ofKey(apiKey)) {
        AiProvider.GEMINI -> HttpGeminiRecipeAi(apiKey)
        AiProvider.CLAUDE -> HttpClaudeRecipeAi(apiKey)
        null -> null
    }

    override fun elapsedMs(): Long = SystemClock.elapsedRealtime()

    override fun reducedMotion(): Boolean =
        Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    // ---- Camera ------------------------------------------------------------------------------

    private var photoCallback: ((PhotoResult) -> Unit)? = null

    /**
     * The file the camera app writes into. Kept on disk, not only in memory: Android may end this
     * app while the camera app is open, and the photo should not be lost then.
     */
    private val cameraPrefs get() = app.getSharedPreferences("camera", Context.MODE_PRIVATE)
    private var pendingPhoto: File?
        get() = cameraPrefs.getString(PENDING_PHOTO, null)?.let(::File)?.takeIf { it.parentFile == photoDir }
        set(value) {
            val edit = cameraPrefs.edit()
            if (value == null) edit.remove(PENDING_PHOTO) else edit.putString(PENDING_PHOTO, value.absolutePath)
            edit.apply()
        }

    val photoDir: File get() = File(app.filesDir, "photos").apply { mkdirs() }

    /**
     * The QR scanner library (ZXing) adds the CAMERA permission to the app. Once an app declares
     * it, Android refuses to open even the system camera app until the permission is granted
     * (SecurityException), so it is asked for here first, on the first photo, not at install.
     */
    override fun takePhoto(onResult: (PhotoResult) -> Unit) {
        val a = activity ?: return onResult(PhotoResult.Problem(CAMERA_BUSY))
        if (app.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCamera(a, onResult)
            return
        }
        a.requestPermission(Manifest.permission.CAMERA) { granted ->
            val current = activity
            when {
                !granted -> onResult(PhotoResult.Problem(CAMERA_DENIED))
                current == null -> onResult(PhotoResult.Problem(CAMERA_BUSY))
                else -> launchCamera(current, onResult)
            }
        }
    }

    private fun launchCamera(a: MainActivity, onResult: (PhotoResult) -> Unit) {
        val file = File(photoDir, "${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.files", file)
        pendingPhoto = file
        photoCallback = onResult
        val problem = when (val e = runCatching { a.takePicture.launch(uri) }.exceptionOrNull()) {
            null -> return
            is ActivityNotFoundException -> "Auf diesem Handy ist keine Kamera-App eingerichtet."
            is SecurityException -> CAMERA_DENIED
            else -> throw e
        }
        finishPhoto(PhotoResult.Problem(problem))
    }

    fun onPhotoResult(ok: Boolean) {
        val taken = pendingPhoto?.takeIf { ok && it.length() > 0 }?.absolutePath
        if (photoCallback == null) {
            // The app was ended while the camera was open: no one waits any more, save it anyway,
            // as a new capture or added to the task the photo was taken for.
            val forTask = pendingTask
            when {
                taken == null -> pendingPhoto?.delete()
                forTask != null -> shrinkThen(taken) { r ->
                    if (r is PhotoResult.Taken) app.model.extras.photoAfterRestart(forTask, r.path)
                }
                else -> app.model.capturePhotoAfterRestart(taken)
            }
            pendingPhoto = null
            pendingTask = null
            return
        }
        finishPhoto(if (taken != null) PhotoResult.Taken(taken) else PhotoResult.Cancelled)
    }

    private fun finishPhoto(result: PhotoResult) {
        val callback = photoCallback
        if (result !is PhotoResult.Taken) pendingPhoto?.delete()
        pendingPhoto = null
        photoCallback = null
        callback?.invoke(result)
    }

    // ---- Task additions: photos, voice, place (03.12.2026) ---------------------------------------

    /** The task a camera photo is for, kept on disk like [pendingPhoto] for the same reason. */
    private var pendingTask: String?
        get() = cameraPrefs.getString(PENDING_TASK, null)
        set(value) {
            val edit = cameraPrefs.edit()
            if (value == null) edit.remove(PENDING_TASK) else edit.putString(PENDING_TASK, value)
            edit.apply()
        }

    private var pickCallback: ((PhotoResult) -> Unit)? = null

    override val canAttachPhotos: Boolean = true

    override fun attachPhoto(itemId: String, fromCamera: Boolean, onResult: (PhotoResult) -> Unit) {
        val shrunk: (PhotoResult) -> Unit = { r ->
            if (r is PhotoResult.Taken) shrinkThen(r.path, onResult) else onResult(r)
        }
        if (fromCamera) {
            pendingTask = itemId
            takePhoto { r ->
                pendingTask = null
                shrunk(r)
            }
            return
        }
        val a = activity ?: return onResult(PhotoResult.Problem(PICKER_BUSY))
        pickCallback = shrunk
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (runCatching { a.pickImage.launch(request) }.isFailure) {
            pickCallback = null
            onResult(PhotoResult.Problem("Auf diesem Handy gibt es keine Bildauswahl."))
        }
    }

    /** The picked picture is copied with the same checks as a shared one (TE-1 to TE-4), then shrunk. */
    fun onImagePicked(uri: Uri?) {
        val callback = pickCallback.also { pickCallback = null } ?: return
        if (uri == null) return callback(PhotoResult.Cancelled)
        app.scope.launch {
            val image = withContext(Dispatchers.IO) { importSharedImage(uri, null) }
            when (image) {
                is SharedImage.Accepted -> callback(PhotoResult.Taken(image.path))
                is SharedImage.Rejected -> callback(PhotoResult.Problem(image.why.reason))
            }
        }
    }

    private fun shrinkThen(path: String, onResult: (PhotoResult) -> Unit) {
        app.scope.launch {
            val small = withContext(Dispatchers.IO) { TaskPhotoShrinker.shrink(File(path), photoDir) }
            onResult(small?.let { PhotoResult.Taken(it) } ?: PhotoResult.Problem("Das Bild ließ sich nicht lesen."))
        }
    }

    override val voiceRecorder = AndroidVoiceRecorder(app, { photoDir }, { activity })

    override val voicePlayer = AndroidVoicePlayer()

    private val locator = AndroidLocator(app) { activity }

    override val canLocate: Boolean = true

    override fun currentLocation(onResult: (LocationResult) -> Unit) = locator.locate(onResult)

    /** geo: with a pin; the map app gets only these coordinates, nothing else about the task. */
    override fun showCoordinates(lat: Double, lon: Double, label: String): Boolean =
        launch(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")))

    // ---- Backup folder (Storage Access Framework) ---------------------------------------------

    private var folderCallback: ((String?) -> Unit)? = null

    override fun pickBackupFolder(onResult: (String?) -> Unit) {
        val a = activity ?: return onResult(null)
        folderCallback = onResult
        a.openTree.launch(null)
    }

    fun onFolderPicked(uri: Uri?) {
        val callback = folderCallback.also { folderCallback = null } ?: return
        if (uri == null) return callback(null)
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { app.contentResolver.takePersistableUriPermission(uri, flags) }
        callback(uri.toString())
    }

    override fun writeBackup(folder: String, backup: BackupContent): String? = runCatching {
        BackupFolder(SafBackupFiles(app.contentResolver, Uri.parse(folder))).write(backup)
        null
    }.getOrElse { e ->
        when (e) {
            is SecurityException -> "Kein Zugriff mehr auf den Ordner. Bitte neu wählen."
            else -> e.message ?: e.javaClass.simpleName
        }
    }

    override fun readBackup(folder: String, code: String?): RestoreRead = runCatching {
        BackupFolder(SafBackupFiles(app.contentResolver, Uri.parse(folder))).read(code, photoDir)
    }.getOrElse { e ->
        RestoreRead.Failed(if (e is SecurityException) "Kein Zugriff auf den Ordner." else e.message ?: e.javaClass.simpleName)
    }

    override fun newRecoveryCode(): String = BackupCrypto.newCode()

    override fun notificationsBlocked(): Boolean =
        app.getSystemService(android.app.NotificationManager::class.java)?.areNotificationsEnabled() == false

    override fun requestNotificationPermission() {
        activity?.requestNotifications()
    }

    /** Deletes photo files no item uses any more (P0-4); runs once at app start. */
    fun cleanOrphanPhotos(data: FamilyData) {
        runCatching {
            val files = photoDir.listFiles().orEmpty().filter { it.isFile }.map { StoredPhoto(it.absolutePath, it.lastModified()) }
            PhotoCleanup.orphans(files, data, System.currentTimeMillis()).forEach { File(it).delete() }
        }
    }

    override fun describeFolder(folder: String): String = runCatching {
        val id = DocumentsContract.getTreeDocumentId(Uri.parse(folder))
        val path = id.substringAfter(':', id)
        val root = id.substringBefore(':', "")
        when {
            root == "primary" -> "Interner Speicher/${path}"
            path.isNotBlank() -> path
            else -> id
        }
    }.getOrDefault(folder)

    /**
     * Copies an image shared from another app into private storage (quality plan P1-8, threat model
     * TE-1 to TE-4 in docs/qualitaet/bedrohungsmodell.md). Only content:// from a provider of another
     * app: a file:// link or our own FileProvider could point into this app's private files. The
     * copy stops after 20 MB whatever size the sender claims, and the image decoder must read a
     * plausible picture size from the copied bytes, so a renamed APK or HTML file is not kept.
     */
    fun importSharedImage(uri: Uri, declaredType: String?): SharedImage {
        val type = runCatching { app.contentResolver.getType(uri) }.getOrNull() ?: declaredType
        val file = File(photoDir, "${UUID.randomUUID()}.jpg")
        val rejection = SharedInput.precheck(uri.scheme, isOwnProvider(uri.authority.orEmpty()), type)
            ?: runCatching { copyAndCheck(uri, file) }.getOrElse { ShareRejection.UNREADABLE }
        if (rejection == null) return SharedImage.Accepted(file.absolutePath)
        file.delete()
        return SharedImage.Rejected(rejection)
    }

    /** Fails closed: if the package manager cannot answer, the provider counts as our own. */
    private fun isOwnProvider(authority: String): Boolean =
        authority == app.packageName || authority.startsWith("${app.packageName}.") ||
            runCatching { app.packageManager.resolveContentProvider(authority, 0)?.packageName == app.packageName }
                .getOrDefault(true)

    private fun copyAndCheck(uri: Uri, file: File): ShareRejection? {
        val input = app.contentResolver.openInputStream(uri) ?: throw IOException("Kein Inhalt")
        val copied = input.use { i ->
            file.outputStream().use { o -> SharedInput.copyLimited({ i.read(it) }, { b, n -> o.write(b, 0, n) }) }
        }
        if (copied == null) return ShareRejection.TOO_LARGE
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        return SharedInput.postcheck(bounds.outWidth, bounds.outHeight)
    }

    // ---- Contacts without address-book permission (docs/kontakte-und-portfolio.md, E1) ---------

    private var contactCallback: ((ContactDraft?) -> Unit)? = null

    override val canPickContacts: Boolean = true

    /**
     * Picks one phone number with the system picker. The returned data URI comes with a temporary
     * read grant for exactly that row, so no READ_CONTACTS is needed (and Android 17 replaces the
     * picker with its own for apps targeting API 37). Mail and address come with "Kontakt teilen".
     */
    override fun pickContact(onResult: (ContactDraft?) -> Unit) {
        val a = activity ?: return onResult(null)
        contactCallback = onResult
        try {
            val pick = Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)
            a.pickContact.launch(pick)
        } catch (e: ActivityNotFoundException) {
            onContactPicked(null)
        }
    }

    fun onContactPicked(uri: Uri?) {
        val callback = contactCallback.also { contactCallback = null } ?: return
        if (uri == null) return callback(null)
        val columns = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val draft = runCatching {
            app.contentResolver.query(uri, columns, null, null, null)?.use { c ->
                if (c.moveToFirst()) ContactDraft(c.getString(0).orEmpty(), listOfNotNull(c.getString(1))) else null
            }
        }.getOrNull()
        callback(draft)
    }

    /** A shared .vcf from another app's provider, at most 1 MB (KT-1); null when refused or unreadable. */
    fun readSharedVCard(uri: Uri): String? {
        if (!SharedInput.vcardAllowed(uri.scheme, isOwnProvider(uri.authority.orEmpty()))) return null
        return runCatching {
            val out = ByteArrayOutputStream()
            val copied = app.contentResolver.openInputStream(uri)?.use { i ->
                SharedInput.copyLimited({ i.read(it) }, { b, n -> out.write(b, 0, n) }, SharedInput.MAX_VCARD_BYTES)
            }
            if (copied == null) null else out.toByteArray().decodeToString()
        }.getOrNull()
    }

    override fun dial(number: String): Boolean = launch(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))

    override fun sendSms(number: String): Boolean =
        launch(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)))

    override fun sendMail(address: String): Boolean =
        launch(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, arrayOf(address)))

    override fun showAddress(address: String): Boolean =
        launch(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(address))))

    override fun openWebLink(url: String): Boolean {
        val web = url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)
        return web && launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
    }

    /** The contacts app opens with the fields filled in; the person saves there (no WRITE_CONTACTS, KT-5). */
    override fun addToPhoneBook(draft: ContactDraft): Boolean {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).setType(ContactsContract.RawContacts.CONTENT_TYPE)
            .putExtra(ContactsContract.Intents.Insert.NAME, draft.name)
        val phoneKeys = listOf(
            ContactsContract.Intents.Insert.PHONE,
            ContactsContract.Intents.Insert.SECONDARY_PHONE,
            ContactsContract.Intents.Insert.TERTIARY_PHONE,
        )
        draft.phones.zip(phoneKeys).forEach { (phone, key) -> intent.putExtra(key, phone) }
        val mailKeys = listOf(
            ContactsContract.Intents.Insert.EMAIL,
            ContactsContract.Intents.Insert.SECONDARY_EMAIL,
            ContactsContract.Intents.Insert.TERTIARY_EMAIL,
        )
        draft.emails.zip(mailKeys).forEach { (mail, key) -> intent.putExtra(key, mail) }
        draft.address?.let { intent.putExtra(ContactsContract.Intents.Insert.POSTAL, it) }
        draft.organization?.let { intent.putExtra(ContactsContract.Intents.Insert.COMPANY, it) }
        return launch(intent)
    }

    private fun launch(intent: Intent): Boolean = runCatching {
        val a = activity
        if (a != null) a.startActivity(intent) else app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    // ---- Measurements on the real phone (quality plan P1-10) -------------------------------------

    override fun deviceInfo() = DeviceInfo(
        model = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        osVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        appVersion = BuildConfig.VERSION_NAME,
    )

    /** PSS of this process (what Android itself shows as memory use) and the size of all app files. */
    override fun resourceUsage() = ResourceUsage(
        memoryKb = runCatching { Debug.getPss() }.getOrNull()?.takeIf { it > 0 },
        storageBytes = runCatching { sizeOf(app.filesDir) + sizeOf(app.cacheDir) }.getOrNull(),
    )

    private fun sizeOf(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    override fun formatLocalTime(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).truncatedTo(ChronoUnit.SECONDS)
            .toOffsetDateTime().toString()

    /** Cooking mode: the flag belongs to the window, so it ends with the activity at the latest. */
    override fun keepScreenOn(on: Boolean) {
        val window = activity?.window ?: return
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun shareText(subject: String, text: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, text)
        val chooser = Intent.createChooser(send, subject)
        val a = activity
        return runCatching {
            if (a != null) {
                a.startActivity(chooser)
            } else {
                app.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }.isSuccess
    }
}

private const val PENDING_PHOTO = "pendingPhoto"
private const val PENDING_TASK = "pendingTask"
private const val PICKER_BUSY = "Bildauswahl gerade nicht erreichbar. Bitte nochmal tippen."
private const val CAMERA_BUSY = "Kamera gerade nicht erreichbar. Bitte nochmal tippen."
private const val CAMERA_DENIED = "Ohne Kamera-Erlaubnis gibt es kein Foto. " +
    "Erlauben kannst du sie in den Android-Einstellungen unter Apps, FamilyApp, Berechtigungen. " +
    "Sprechen und Tippen gehen immer."
