package io.github.respawnedguy.familyapp

import io.github.respawnedguy.familyapp.data.TextStore
import io.github.respawnedguy.familyapp.presentation.BackupContent
import io.github.respawnedguy.familyapp.presentation.RestoreRead
import io.github.respawnedguy.familyapp.presentation.PhotoResult
import io.github.respawnedguy.familyapp.presentation.PlatformServices
import io.github.respawnedguy.familyapp.presentation.SpeechInput
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.datetime.LocalDate
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.arc4random_uniform

internal fun iosToday(): LocalDate {
    // Gregorian on purpose: LocalDate is ISO, a Buddhist or Japanese region calendar would give another year.
    val calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
    val c = calendar.components(NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay, NSDate())
    return LocalDate(c.year.toInt(), c.month.toInt(), c.day.toInt())
}

@OptIn(ExperimentalForeignApi::class)
internal class IosTextStore(private val path: String) : TextStore {
    override fun read(): String? = NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)

    // atomically = true: Foundation writes a temp file and renames it. False means it failed.
    override fun write(text: String) {
        check(NSString.create(string = text).writeToFile(path, true, NSUTF8StringEncoding, null)) { "Schreiben fehlgeschlagen" }
    }

    override fun preserveBroken(text: String) {
        NSString.create(string = text).writeToFile("$path.unlesbar", true, NSUTF8StringEncoding, null)
    }

    private val snapshotPath = "$path.vor-wiederherstellung"

    override fun readSnapshot(): String? = NSString.stringWithContentsOfFile(snapshotPath, NSUTF8StringEncoding, null)

    override fun writeSnapshot(text: String?) {
        if (text == null) {
            NSFileManager.defaultManager.removeItemAtPath(snapshotPath, null)
        } else {
            check(NSString.create(string = text).writeToFile(snapshotPath, true, NSUTF8StringEncoding, null)) { "Schreiben fehlgeschlagen" }
        }
    }
}

internal object IosPlatform : PlatformServices {
    override val speech: SpeechInput? = null
    override fun elapsedMs(): Long = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()
    override fun reducedMotion(): Boolean = false
    override fun takePhoto(onResult: (PhotoResult) -> Unit) = onResult(PhotoResult.Cancelled)
    override fun pickBackupFolder(onResult: (String?) -> Unit) = onResult(null)
    override fun writeBackup(folder: String, backup: BackupContent): String? = "Auf iOS noch nicht verfügbar"
    override fun readBackup(folder: String, code: String?): RestoreRead = RestoreRead.Failed("Auf iOS noch nicht verfügbar")

    // Same alphabet and length as BackupCrypto on Android; secure random from the system.
    override fun newRecoveryCode(): String {
        val alphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        return (1..20).map { alphabet[(arc4random_uniform(alphabet.length.toUInt())).toInt()] }
            .chunked(4).joinToString("-") { it.joinToString("") }
    }
    // Local notifications on iOS come with the iOS port; nothing to ask for yet.
    override fun requestNotificationPermission() = Unit
    override fun describeFolder(folder: String): String = folder
}
