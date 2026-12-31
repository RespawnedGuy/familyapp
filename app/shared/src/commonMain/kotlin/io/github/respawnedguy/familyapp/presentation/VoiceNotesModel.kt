package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.ExtraRefusal
import io.github.respawnedguy.familyapp.data.ExtraResult
import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.Undo
import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.ExtraLimits
import io.github.respawnedguy.familyapp.domain.ExtraViews
import io.github.respawnedguy.familyapp.domain.ItemExtra
import io.github.respawnedguy.familyapp.domain.VoiceClip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Voice recordings of tasks: one recording and one playback at a time. The microphone is asked
 * for on the first "+ Sprachnotiz", like for speech capture.
 */
class VoiceNotesModel internal constructor(
    private val repo: FamilyRepository,
    private val platform: ExtraSources,
    private val elapsedMs: () -> Long,
    private val show: (String, Undo?) -> Unit,
) {
    private val store get() = repo.extraStore

    private val _recording = MutableStateFlow<Recording?>(null)
    val recording: StateFlow<Recording?> = _recording.asStateFlow()

    private val _playing = MutableStateFlow<String?>(null)

    /** Id of the voice recording that plays right now. */
    val playing: StateFlow<String?> = _playing.asStateFlow()

    val canRecord: Boolean get() = platform.voiceRecorder != null

    /** False on a phone without a player and for a recording whose file is not known here. */
    fun canPlay(extra: ItemExtra): Boolean = platform.voicePlayer != null && extra.filePath != null

    fun startRecording(itemId: String) {
        val recorder = platform.voiceRecorder
        when {
            recorder == null || _recording.value != null -> Unit
            !ExtraLimits.roomFor(ExtraKind.VOICE, ExtraViews.of(repo.current, itemId)) ->
                show(ExtraMessages.refusal(ExtraKind.VOICE, ExtraRefusal.FULL), null)
            else -> record(recorder, itemId)
        }
    }

    private fun record(recorder: VoiceRecorder, itemId: String) {
        stopPlaying()
        _recording.value = Recording(itemId, elapsedMs())
        recorder.start(object : RecordingListener {
            override fun onStarted() {
                _recording.value = _recording.value?.copy(startedAtMs = elapsedMs(), started = true)
            }

            override fun onFinished(clip: VoiceClip?) = finishRecording(itemId, clip)

            override fun onProblem(message: String) {
                _recording.value = null
                show(message, null)
            }
        })
    }

    /** "Stopp": the recording is added to the task. Also called when the details close mid-recording. */
    fun stopRecording() {
        val current = _recording.value ?: return
        finishRecording(current.itemId, platform.voiceRecorder?.stop())
    }

    fun cancelRecording() {
        if (_recording.value == null) return
        _recording.value = null
        platform.voiceRecorder?.cancel()
    }

    private fun finishRecording(itemId: String, clip: VoiceClip?) {
        if (_recording.value == null) return
        _recording.value = null
        if (clip == null) {
            show("Nichts aufgenommen.", null)
            return
        }
        when (val r = store.addVoice(itemId, clip)) {
            is ExtraResult.Done -> show("Sprachnotiz hinzugefügt.", r.undo)
            is ExtraResult.Refused -> show(ExtraMessages.refusal(ExtraKind.VOICE, r.why), null)
        }
    }

    fun play(extra: ItemExtra) {
        val path = extra.filePath
        val player = platform.voicePlayer
        when {
            path == null || player == null -> Unit
            _playing.value == extra.id -> stopPlaying()
            else -> {
                _playing.value = extra.id
                val started = player.play(path) { if (_playing.value == extra.id) _playing.value = null }
                if (!started) {
                    _playing.value = null
                    show("Die Sprachnotiz ist auf diesem Handy noch nicht da. Sie kommt beim nächsten Abgleich.", null)
                }
            }
        }
    }

    fun stopPlaying() {
        if (_playing.value == null) return
        _playing.value = null
        platform.voicePlayer?.stop()
    }

    /** Stops the playback if it is [id] (that recording is being removed). */
    fun stopIf(id: String) {
        if (_playing.value == id) stopPlaying()
    }
}
