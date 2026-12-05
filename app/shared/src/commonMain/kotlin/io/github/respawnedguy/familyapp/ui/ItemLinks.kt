package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.contacts.Contact
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.FamilySection
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.item_is_recipe
import io.github.respawnedguy.familyapp.resources.item_link_contact
import io.github.respawnedguy.familyapp.resources.item_open_contact
import io.github.respawnedguy.familyapp.resources.item_unlink_contact
import org.jetbrains.compose.resources.stringResource

/**
 * Contacts of a task and "Ist ein Rezept" in the details (05.12.2026). Linked contacts are chips;
 * a tap offers "Kontakt öffnen" and "Verknüpfung lösen". Buttons and menus only, no gestures.
 * [act] closes the dialog first (for steps that leave it) and keeps a changed title.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemLinks(item: Item, data: FamilyData, model: AppModel, act: (() -> Unit) -> Unit) {
    val links = model.taskLinks
    val linked = links.contactsOf(item, data)
    val choices = links.choices(item, data)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        linked.forEach { contact ->
            LinkedContactChip(
                contact,
                onOpen = {
                    act {
                        model.openSection(FamilySection.CONTACTS)
                        model.people.openContact(contact.id)
                    }
                },
                onUnlink = { links.unlink(item, contact) },
            )
        }
        if (choices.isNotEmpty()) ContactPicker(choices) { links.link(item, it) }
        if (links.canBeRecipe(item)) {
            TextButton(onClick = { act { links.toRecipe(item) } }) { Text(stringResource(Res.string.item_is_recipe)) }
        }
    }
}

@Composable
private fun LinkedContactChip(contact: Contact, onOpen: () -> Unit, onUnlink: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        DecisionChip(label = contact.name, missing = false, suggested = false, onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.item_open_contact)) },
                onClick = { open = false; onOpen() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.item_unlink_contact)) },
                onClick = { open = false; onUnlink() },
            )
        }
    }
}

/** "Kontakt verknüpfen": the contacts the title names come first (rule suggestion), then all others. */
@Composable
private fun ContactPicker(choices: List<Contact>, onPick: (Contact) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) { Text(stringResource(Res.string.item_link_contact)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { contact ->
                DropdownMenuItem(
                    text = { Text(contact.organization?.let { "${contact.name} · $it" } ?: contact.name) },
                    onClick = { open = false; onPick(contact) },
                )
            }
        }
    }
}
