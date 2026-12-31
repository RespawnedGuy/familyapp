package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.ExtraLimits
import io.github.respawnedguy.familyapp.domain.ExtraRules
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.ItemExtra
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.VoiceNotesModel
import kotlinx.coroutines.delay
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.extras_discard
import io.github.respawnedguy.familyapp.resources.extras_mic_starting
import io.github.respawnedguy.familyapp.resources.extras_recording
import io.github.respawnedguy.familyapp.resources.extras_recording_limit
import io.github.respawnedguy.familyapp.resources.extras_remove
import io.github.respawnedguy.familyapp.resources.extras_voice_by
import io.github.respawnedguy.familyapp.resources.extras_voice_length
import io.github.respawnedguy.familyapp.resources.extras_voice_play
import io.github.respawnedguy.familyapp.resources.extras_voice_stop
import org.jetbrains.compose.resources.stringResource

/** Voice notes of a task and, while it runs, the recording with "Stopp" and "Verwerfen". */
@Composable
internal fun VoiceBlock(itemId: String, extras: List<ItemExtra>, data: FamilyData, model: AppModel) {
    val voice = model.extras.voice
    val recording by voice.recording.collectAsState()
    extras.filter { it.kind == ExtraKind.VOICE }.forEach { extra ->
        VoiceRow(extra, data.member(extra.createdBy)?.name, voice, onRemove = { model.extras.remove(extra) })
    }
    recording?.takeIf { it.itemId == itemId }?.let { RecordingRow(it.started, it.startedAtMs, model) }
}

@Composable
private fun VoiceRow(extra: ItemExtra, by: String?, voice: VoiceNotesModel, onRemove: () -> Unit) {
    val c = LocalFamilyColors.current
    val playing by voice.playing.collectAsState()
    val length = extra.durationMs?.let { ExtraRules.duration(it) }.orEmpty()
    Row(verticalAlignment = Alignment.CenterVertically) {
        val label = if (playing == extra.id) Res.string.extras_voice_stop else Res.string.extras_voice_play
        if (voice.canPlay(extra)) OutlinedButton(onClick = { voice.play(extra) }) { Text(stringResource(label)) }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(stringResource(Res.string.extras_voice_length, length), color = c.text, fontSize = 15.sp)
            by?.let { Text(stringResource(Res.string.extras_voice_by, it), color = c.textTertiary, fontSize = 12.sp) }
        }
        TextButton(onClick = onRemove) { Text(stringResource(Res.string.extras_remove)) }
    }
}

@Composable
private fun RecordingRow(started: Boolean, startedAtMs: Long, model: AppModel) {
    val c = LocalFamilyColors.current
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(started, startedAtMs) {
        while (started) {
            elapsed = model.elapsedMs() - startedAtMs
            delay(TICK_MS)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (started) {
                    stringResource(Res.string.extras_recording, ExtraRules.duration(elapsed))
                } else {
                    stringResource(Res.string.extras_mic_starting)
                },
                color = c.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            val limit = ExtraRules.duration(ExtraLimits.MAX_VOICE_MS)
            Text(stringResource(Res.string.extras_recording_limit, limit), color = c.textTertiary, fontSize = 12.sp)
        }
        TextButton(onClick = { model.extras.voice.cancelRecording() }) {
            Text(stringResource(Res.string.extras_discard))
        }
        // Nothing is recorded yet while the microphone starts: only "Verwerfen" makes sense then.
        if (started) {
            OutlinedButton(onClick = { model.extras.voice.stopRecording() }) {
                Text(stringResource(Res.string.extras_voice_stop))
            }
        }
    }
}

private const val TICK_MS = 250L
