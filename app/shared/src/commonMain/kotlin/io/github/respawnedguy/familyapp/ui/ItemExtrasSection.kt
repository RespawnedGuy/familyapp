package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.ExtraLimits
import io.github.respawnedguy.familyapp.domain.ExtraRules
import io.github.respawnedguy.familyapp.domain.ExtraViews
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.ItemExtra
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.ItemExtrasModel
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.common_photo
import io.github.respawnedguy.familyapp.resources.extras_accuracy
import io.github.respawnedguy.familyapp.resources.extras_add_gallery
import io.github.respawnedguy.familyapp.resources.extras_add_link
import io.github.respawnedguy.familyapp.resources.extras_add_note
import io.github.respawnedguy.familyapp.resources.extras_add_photo
import io.github.respawnedguy.familyapp.resources.extras_add_place
import io.github.respawnedguy.familyapp.resources.extras_add_voice
import io.github.respawnedguy.familyapp.resources.extras_address
import io.github.respawnedguy.familyapp.resources.extras_address_instead
import io.github.respawnedguy.familyapp.resources.extras_close
import io.github.respawnedguy.familyapp.resources.extras_gps
import io.github.respawnedguy.familyapp.resources.extras_link_add
import io.github.respawnedguy.familyapp.resources.extras_link_field
import io.github.respawnedguy.familyapp.resources.extras_link_open
import io.github.respawnedguy.familyapp.resources.extras_locate
import io.github.respawnedguy.familyapp.resources.extras_locating
import io.github.respawnedguy.familyapp.resources.extras_no_browser
import io.github.respawnedguy.familyapp.resources.extras_no_map
import io.github.respawnedguy.familyapp.resources.extras_note
import io.github.respawnedguy.familyapp.resources.extras_photo_missing
import io.github.respawnedguy.familyapp.resources.extras_photo_open
import io.github.respawnedguy.familyapp.resources.extras_photo_preparing
import io.github.respawnedguy.familyapp.resources.extras_remove
import io.github.respawnedguy.familyapp.resources.extras_show_map
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Everything a task can carry besides its title, all optional (03.12.2026): note, place (address or
 * the phone's position), photos, voice recordings, links. Only what exists is shown, plus one row
 * of "+" buttons, so a task without additions stays as short as before. Buttons only, no gestures
 * (design D5). Removing goes through the feedback bar with undo, without a question first.
 */
@Composable
fun ItemExtrasSection(itemId: String, model: AppModel, photos: PhotoLoader?, drafts: ExtraDrafts) {
    val data by model.repo.data.collectAsState()
    val extras = ExtraViews.of(data, itemId)
    val m = model.extras
    val busy by m.busy.collectAsState()
    val place = ExtraViews.place(data, itemId)

    // Closing the details mid-recording keeps what was said; playback ends with them.
    DisposableEffect(itemId) {
        onDispose {
            m.voice.stopRecording()
            m.voice.stopPlaying()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (drafts.noteOpen || drafts.note.isNotEmpty()) NoteField(drafts)
        if (drafts.placeOpen || place != null || drafts.address.isNotEmpty()) {
            val locating = busy?.let { it.itemId == itemId && it.what == ExtraKind.PLACE } == true
            PlaceBlock(itemId, model, drafts, place, locating)
        }
        val preparing = busy?.let { it.itemId == itemId && it.what == ExtraKind.PHOTO } == true
        PhotosBlock(extras, photos, m, preparing)
        VoiceBlock(itemId, extras, data, model)
        LinksBlock(itemId, extras, model, drafts)
        AddButtons(itemId, extras, model, drafts, idle = busy == null)
    }
}

@Composable
private fun NoteField(drafts: ExtraDrafts) {
    OutlinedTextField(
        value = drafts.note,
        onValueChange = { drafts.note = it.take(ExtraLimits.MAX_NOTE_CHARS) },
        label = { Text(stringResource(Res.string.extras_note)) },
        minLines = 2,
        maxLines = 8,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotosBlock(extras: List<ItemExtra>, photos: PhotoLoader?, m: ItemExtrasModel, preparing: Boolean) {
    val photoExtras = extras.filter { it.kind == ExtraKind.PHOTO }
    if (photoExtras.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            photoExtras.forEach { ExtraPhoto(it, photos, onRemove = { m.remove(it) }) }
        }
    }
    if (preparing) {
        Text(
            stringResource(Res.string.extras_photo_preparing),
            color = LocalFamilyColors.current.textSecondary,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun LinksBlock(itemId: String, extras: List<ItemExtra>, model: AppModel, drafts: ExtraDrafts) {
    val c = LocalFamilyColors.current
    val noBrowser = stringResource(Res.string.extras_no_browser)
    val remove = stringResource(Res.string.extras_remove)
    extras.filter { it.kind == ExtraKind.LINK }.forEach { link ->
        val label = ExtraRules.linkLabel(link.text)
        val describe = stringResource(Res.string.extras_link_open, label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = c.accent,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .clickable { openLink(model, link.text, noBrowser) }
                    .semantics { contentDescription = describe },
            )
            TextButton(onClick = { model.extras.remove(link) }) { Text(remove) }
        }
    }
    if (drafts.linkOpen) {
        LinkField(onAdd = { text -> if (model.extras.addLink(itemId, text)) drafts.linkOpen = false })
    }
}

private fun openLink(model: AppModel, url: String, noBrowser: String) {
    if (!model.extras.openLink(url)) model.show(noBrowser)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddButtons(
    itemId: String,
    extras: List<ItemExtra>,
    model: AppModel,
    drafts: ExtraDrafts,
    /** False while the camera, the picker or the location is still at work. */
    idle: Boolean,
) {
    val m = model.extras
    val placeShown = extras.any { it.kind == ExtraKind.PLACE }
    val recording by m.voice.recording.collectAsState()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!drafts.noteOpen && drafts.note.isEmpty()) {
            OutlinedButton(onClick = { drafts.noteOpen = true }) { Text(stringResource(Res.string.extras_add_note)) }
        }
        if (!drafts.placeOpen && !placeShown && drafts.address.isEmpty()) {
            OutlinedButton(onClick = { drafts.placeOpen = true }) { Text(stringResource(Res.string.extras_add_place)) }
        }
        if (m.canAttachPhotos && idle && ExtraLimits.roomFor(ExtraKind.PHOTO, extras)) {
            OutlinedButton(onClick = { m.attachPhoto(itemId, fromCamera = true) }) {
                Text(stringResource(Res.string.extras_add_photo))
            }
            OutlinedButton(onClick = { m.attachPhoto(itemId, fromCamera = false) }) {
                Text(stringResource(Res.string.extras_add_gallery))
            }
        }
        if (m.voice.canRecord && recording == null && ExtraLimits.roomFor(ExtraKind.VOICE, extras)) {
            OutlinedButton(onClick = { m.voice.startRecording(itemId) }) {
                Text(stringResource(Res.string.extras_add_voice))
            }
        }
        if (!drafts.linkOpen && ExtraLimits.roomFor(ExtraKind.LINK, extras)) {
            OutlinedButton(onClick = { drafts.linkOpen = true }) { Text(stringResource(Res.string.extras_add_link)) }
        }
    }
}

@Composable
private fun PlaceBlock(itemId: String, model: AppModel, drafts: ExtraDrafts, place: ItemExtra?, locating: Boolean) {
    val m = model.extras
    val noMap = stringResource(Res.string.extras_no_map)
    val showMap = stringResource(Res.string.extras_show_map)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val lat = place?.lat
        val lon = place?.lon
        if (place != null && lat != null && lon != null) GpsPlace(place, lat, lon, model)
        OutlinedTextField(
            value = drafts.address,
            onValueChange = { drafts.address = it.take(ExtraLimits.MAX_ADDRESS_CHARS) },
            label = { Text(stringResource(Res.string.extras_address)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (locating) {
                val color = LocalFamilyColors.current.textSecondary
                Text(stringResource(Res.string.extras_locating), color = color, fontSize = 14.sp)
            } else if (m.canLocate) {
                TextButton(onClick = { m.locate(itemId) }) { Text(stringResource(Res.string.extras_locate)) }
            }
            val typed = drafts.address.trim()
            if (typed.isNotEmpty()) {
                TextButton(onClick = { if (!m.showAddress(typed)) model.show(noMap) }) { Text(showMap) }
            }
        }
    }
}

@Composable
private fun GpsPlace(place: ItemExtra, lat: Double, lon: Double, model: AppModel) {
    val c = LocalFamilyColors.current
    val noMap = stringResource(Res.string.extras_no_map)
    val showMap = stringResource(Res.string.extras_show_map)
    val coordinates = ExtraRules.coordinates(lat, lon)
    val shown = place.accuracyM?.let { stringResource(Res.string.extras_accuracy, coordinates, it) } ?: coordinates
    Text(stringResource(Res.string.extras_gps), color = c.textSecondary, fontSize = 12.sp)
    Text(shown, color = c.text, fontSize = 15.sp)
    Row {
        TextButton(onClick = { if (!model.extras.showCoordinates(lat, lon)) model.show(noMap) }) { Text(showMap) }
        TextButton(onClick = { model.extras.remove(place) }) { Text(stringResource(Res.string.extras_remove)) }
    }
    Text(stringResource(Res.string.extras_address_instead), color = c.textTertiary, fontSize = 12.sp)
}

@Composable
private fun ExtraPhoto(extra: ItemExtra, photos: PhotoLoader?, onRemove: () -> Unit) {
    val c = LocalFamilyColors.current
    val path = extra.filePath ?: return
    var full by remember { mutableStateOf(false) }
    val thumb by produceState<ImageBitmap?>(null, path) {
        value = photos?.let { withContext(Dispatchers.Default) { it.load(path, THUMB_PX) } }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(12.dp)
        val box = Modifier.size(96.dp).clip(shape)
        val image = thumb
        if (image != null) {
            Image(
                image,
                contentDescription = stringResource(Res.string.extras_photo_open),
                modifier = box.clickable { full = true },
                contentScale = ContentScale.Crop,
            )
        } else {
            // Not on this phone yet (comes with the next sync) or no loader on this platform.
            Text(
                stringResource(Res.string.extras_photo_missing),
                color = c.textTertiary,
                fontSize = 11.sp,
                modifier = Modifier.width(96.dp),
            )
        }
        TextButton(onClick = onRemove) { Text(stringResource(Res.string.extras_remove), fontSize = 13.sp) }
    }
    if (full && photos != null) {
        val big by produceState<ImageBitmap?>(null, path) {
            value = withContext(Dispatchers.Default) { photos.load(path, FULL_PX) }
        }
        AlertDialog(
            onDismissRequest = { full = false },
            confirmButton = {
                TextButton(onClick = { full = false }) { Text(stringResource(Res.string.extras_close)) }
            },
            text = {
                big?.let {
                    Image(
                        it,
                        stringResource(Res.string.common_photo),
                        Modifier.fillMaxWidth(),
                        contentScale = ContentScale.Fit,
                    )
                }
            },
        )
    }
}

@Composable
private fun LinkField(onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(ExtraLimits.MAX_LINK_CHARS) },
            label = { Text(stringResource(Res.string.extras_link_field)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        if (text.isNotBlank()) {
            TextButton(onClick = { onAdd(text) }) { Text(stringResource(Res.string.extras_link_add)) }
        }
    }
}

private const val THUMB_PX = 300
private const val FULL_PX = 2048
