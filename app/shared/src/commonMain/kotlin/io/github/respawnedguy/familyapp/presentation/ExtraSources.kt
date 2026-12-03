package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.domain.VoiceClip

/** What came back from asking the phone where it is. */
sealed interface LocationResult {
    data class Found(val lat: Double, val lon: Double, val accuracyM: Int?) : LocationResult

    /** No permission, location switched off, no fix in time: said out loud, the address field always works. */
    data class Problem(val message: String) : LocationResult
}

/** Callbacks of a running voice recording. */
interface RecordingListener {
    /** The microphone records; the screen shows the running time from here. */
    fun onStarted()

    /** The recording stopped by itself at [io.github.respawnedguy.familyapp.domain.ExtraLimits.MAX_VOICE_MS]. */
    fun onFinished(clip: VoiceClip?)
    fun onProblem(message: String)
}

/** Voice recordings for tasks: a file in the private photo folder, AAC in .m4a, on the phone only. */
interface VoiceRecorder {
    /** Asks for the microphone permission if needed (same request as speech capture), then records. */
    fun start(listener: RecordingListener)

    /** Ends the recording; null if nothing usable was recorded. */
    fun stop(): VoiceClip?

    /** Ends the recording and throws the file away. */
    fun cancel()
}

/** Plays one recording at a time; a new [play] stops the one before. */
interface VoicePlayer {
    fun play(path: String, onEnd: () -> Unit): Boolean
    fun stop()
}

/**
 * What task additions need from the platform (03.12.2026). Defaults: nothing, so platforms without
 * it (desktop window, iOS for now) still show and edit notes, addresses and links.
 */
interface ExtraSources {
    /** True where [attachPhoto] can open the camera or the picture picker. */
    val canAttachPhotos: Boolean get() = false

    /**
     * A photo for a task: from the camera ([fromCamera]) or the system picture picker (no storage
     * permission). Either way it comes back shrunk to [io.github.respawnedguy.familyapp.domain.ExtraLimits]
     * and without metadata. [itemId] lets a photo survive Android ending the app while the camera is open.
     */
    fun attachPhoto(itemId: String, fromCamera: Boolean, onResult: (PhotoResult) -> Unit) =
        onResult(PhotoResult.Problem("Fotos gehen auf diesem Gerät nicht."))

    val voiceRecorder: VoiceRecorder? get() = null
    val voicePlayer: VoicePlayer? get() = null

    /** True where [currentLocation] can ask the phone. */
    val canLocate: Boolean get() = false

    /** Asks for the location permission on this tap only, then for one current position. */
    fun currentLocation(onResult: (LocationResult) -> Unit) =
        onResult(LocationResult.Problem("Standort geht auf diesem Gerät nicht. Die Adresse kannst du eintippen."))

    /** Opens the map app at the coordinates; false when no app can show them. */
    fun showCoordinates(lat: Double, lon: Double, label: String): Boolean = false
}
