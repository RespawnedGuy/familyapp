package io.github.respawnedguy.familyapp.sync

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** GE-3: the app folder stays out of iCloud and Finder backups, however it comes back. */
@OptIn(ExperimentalForeignApi::class)
class IosAppFolderTest {
    private val fm = NSFileManager.defaultManager

    private fun excludedFromBackup(path: String): Boolean {
        val values = NSURL.fileURLWithPath(path, isDirectory = true)
            .resourceValuesForKeys(listOf(NSURLIsExcludedFromBackupKey), error = null)
        return (values?.get(NSURLIsExcludedFromBackupKey) as? NSNumber)?.boolValue == true
    }

    @Test
    fun aRecreatedFolderIsExcludedFromBackupAgain() {
        val root = IosAppFolder.path
        assertTrue(excludedFromBackup(root))
        fm.removeItemAtPath(root, error = null)
        val photos = IosAppFolder.dir("photos")
        assertTrue(fm.fileExistsAtPath(photos))
        assertTrue(excludedFromBackup(root), "folder came back without the backup exclusion")
    }

    @Test
    fun aFailedWriteKeepsTheReason() {
        val error = assertFailsWith<IllegalStateException> {
            IosAppFolder.write(IosAppFolder.file("fehlt/ordner/datei"), byteArrayOf(1))
        }
        val reason = error.message.orEmpty().substringAfter("Schreiben fehlgeschlagen: ")
        assertTrue(reason.isNotBlank() && reason != "unbekannt", "no OS reason in: ${error.message}")
    }

    @Test
    fun writtenBytesComeBack() {
        val path = IosAppFolder.file("probe.bin")
        IosAppFolder.write(path, byteArrayOf(1, 2, 3))
        assertEquals(listOf<Byte>(1, 2, 3), IosAppFolder.read(path)?.toList())
        fm.removeItemAtPath(path, error = null)
    }
}
