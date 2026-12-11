package io.github.respawnedguy.familyapp.sync

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingAtomic
import platform.Foundation.NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile

/**
 * The app's private folder on iOS: Application Support/FamilyApp, excluded from iCloud and Finder
 * backups like the app data on Android (threat model GE-2): a backup must not carry the family key
 * or the device id to another phone. Files are readable once the phone was unlocked after a restart.
 */
@OptIn(ExperimentalForeignApi::class)
object IosAppFolder {
    val path: String by lazy {
        val fm = NSFileManager.defaultManager
        val base = fm.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).first() as NSURL
        val dir = base.URLByAppendingPathComponent("FamilyApp")!!
        fm.createDirectoryAtURL(dir, withIntermediateDirectories = true, attributes = null, error = null)
        dir.setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)
        dir.path!!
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

    /** Atomic (temp file and rename) and protected until the first unlock. */
    @OptIn(BetaInteropApi::class)
    fun write(path: String, bytes: ByteArray) {
        val options = NSDataWritingAtomic or NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication
        check(bytes.toNSData().writeToFile(path, options, null)) { "Schreiben fehlgeschlagen" }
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
