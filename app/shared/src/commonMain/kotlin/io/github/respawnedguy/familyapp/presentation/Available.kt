package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.domain.CaptureAction

/**
 * What this phone can do. Premise of 31.12.2026: a function and its button exist only where they are
 * needed and can be used. So the screens ask here instead of showing a button that ends in a message.
 */
class Available internal constructor(private val platform: PlatformServices) {
    /** The ways to capture on this phone; typing always works. */
    val captureActions: List<CaptureAction>
        get() = CaptureAction.entries.filter {
            when (it) {
                CaptureAction.VOICE -> platform.speech != null
                CaptureAction.PHOTO -> platform.canTakePhoto
                CaptureAction.TEXT -> true
            }
        }

    /** The [wished] first action, or typing where the phone cannot do it. */
    fun capture(wished: CaptureAction): CaptureAction =
        if (wished in captureActions) wished else CaptureAction.TEXT

    val speech: Boolean get() = platform.speech != null

    /** Backups need a folder of the phone or a synced one. */
    val backup: Boolean get() = platform.canUseFolders

    val reminders: Boolean get() = platform.canNotify

    /** Dialler, messages, mail, maps and the phone's contacts. */
    val otherApps: Boolean get() = platform.canOpenApps
}
