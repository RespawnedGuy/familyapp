package io.github.respawnedguy.familyapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.respawnedguy.familyapp.domain.ExtraViews
import io.github.respawnedguy.familyapp.presentation.AppModel

/**
 * Note and address as they are typed in the details; saved with the title ("Speichern" or closing
 * the details), not on every key. [noteOpen], [placeOpen], [linkOpen]: the "+" button was tapped.
 */
class ExtraDrafts(note: String, address: String) {
    var note by mutableStateOf(note)
    var address by mutableStateOf(address)
    var noteOpen by mutableStateOf(note.isNotEmpty())
    var placeOpen by mutableStateOf(false)
    var linkOpen by mutableStateOf(false)
}

@Composable
fun rememberExtraDrafts(model: AppModel, itemId: String): ExtraDrafts {
    val data = model.repo.current
    return remember(itemId) {
        ExtraDrafts(
            note = ExtraViews.note(data, itemId)?.text.orEmpty(),
            address = ExtraViews.place(data, itemId)?.takeIf { !it.hasGps }?.text.orEmpty(),
        )
    }
}

/** Writes note and address if they changed; quiet, like renaming. */
fun saveExtraDrafts(model: AppModel, itemId: String, drafts: ExtraDrafts) {
    model.extras.setNote(itemId, drafts.note)
    val place = ExtraViews.place(model.repo.current, itemId)
    // A GPS place stays unless the person typed an address instead.
    if (place?.hasGps != true || drafts.address.isNotBlank()) model.extras.setAddress(itemId, drafts.address)
}
