package io.github.respawnedguy.familyapp.sync

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingAtomic
import platform.Foundation.NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import kotlin.concurrent.AtomicInt

/**
 * The app's private folder on iOS: Application Support/FamilyApp, excluded from iCloud and Finder
 * backups like the app data on Android (threat model GE-2): a backup must not carry the family key
 * or the device id to another phone. Files are readable once the phone was unlocked after a restart.
 */
@OptIn(ExperimentalForeignApi::class)
object IosAppFolder {
    private val rootPath: String by lazy {
        val base = NSFileManager.defaultManager
            .URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).first() as NSURL
        base.URLByAppendingPathComponent("FamilyApp")!!.path!!
    }
    private val excluded = AtomicInt(0)

    /**
     * Creates the folder and marks it as excluded from backups until both have worked once, and
     * again whenever the folder is gone, so no later call can recreate it without the exclusion.
     */
    val path: String
        get() {
            if (excluded.value == 0 || !NSFileManager.defaultManager.fileExistsAtPath(rootPath)) {
                excluded.value = if (createExcluded(rootPath)) 1 else 0
            }
            return rootPath
        }

    fun file(name: String): String = "$path/$name"

    fun dir(name: String): String = file(name).also {
        NSFileManager.defaultManager.createDirectoryAtPath(
            it,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
    }

    fun read(path: String): ByteArray? = NSData.dataWithContentsOfFile(path)?.toByteArray()

    /** Atomic (temp file and rename) and protected until the first unlock; failures keep the OS reason. */
    @OptIn(BetaInteropApi::class)
    fun write(path: String, bytes: ByteArray) = memScoped {
        val options = NSDataWritingAtomic or NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication
        val error = alloc<ObjCObjectVar<NSError?>>()
        val written = bytes.toNSData().writeToFile(path, options, error.ptr)
        check(written) { "Schreiben fehlgeschlagen: ${error.value?.localizedDescription ?: "unbekannt"}" }
    }

    private fun createExcluded(path: String): Boolean {
        // A fresh URL: NSURL caches resource values, a recreated folder must get the flag anew.
        val url = NSURL.fileURLWithPath(path, isDirectory = true)
        val created = NSFileManager.defaultManager
            .createDirectoryAtURL(url, withIntermediateDirectories = true, attributes = null, error = null)
        return created &&
            url.setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)
    }
}

/** [SyncState] with the family key in the private, not backed-up folder. */
class IosSyncStore(private val path: String) : SyncStore {
    override fun read(): String? = IosAppFolder.read(path)?.decodeToString()
    override fun write(text: String) = IosAppFolder.write(path, text.encodeToByteArray())
}

/** Photos in the private photo folder; names are checked by [PhotoFiles.isSafeName] before use. */
class IosPhotoFiles(private val dir: String) : PhotoFiles {
    override fun pathFor(name: String): String = "$dir/$name"
    override fun exists(name: String): Boolean =
        PhotoFiles.isSafeName(name) && NSFileManager.defaultManager.fileExistsAtPath(pathFor(name))
    override fun read(name: String): ByteArray? =
        if (PhotoFiles.isSafeName(name)) IosAppFolder.read(pathFor(name)) else null
    override fun write(name: String, bytes: ByteArray) {
        require(PhotoFiles.isSafeName(name)) { "Ungültiger Fotoname" }
        IosAppFolder.write(pathFor(name), bytes)
    }
}
