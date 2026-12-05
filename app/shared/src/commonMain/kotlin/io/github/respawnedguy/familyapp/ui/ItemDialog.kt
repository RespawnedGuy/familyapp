package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.item_back_to_inbox
import io.github.respawnedguy.familyapp.resources.item_concerns_prefix
import io.github.respawnedguy.familyapp.resources.item_concerns_whom
import io.github.respawnedguy.familyapp.resources.item_confirm
import io.github.respawnedguy.familyapp.resources.item_delete
import io.github.respawnedguy.familyapp.resources.item_dialog_title
import io.github.respawnedguy.familyapp.resources.item_done
import io.github.respawnedguy.familyapp.resources.item_field_title
import io.github.respawnedguy.familyapp.resources.item_finish
import io.github.respawnedguy.familyapp.resources.item_rule
import io.github.respawnedguy.familyapp.resources.item_take_mine
import io.github.respawnedguy.familyapp.resources.item_take_over
import io.github.respawnedguy.familyapp.resources.item_who_cares
import org.jetbrains.compose.resources.stringResource

/**
 * Details of one entry, opened by a tap wherever it is listed ("Heute wichtig", "Meins", Eingang,
 * Demnächst, Suchen). Nils, 03.12.2026: a list that only shows things gets in the way, it must
 * let you act. So who, for whom, until when, done, take over, put back and delete are all here.
 * Chips and buttons apply at once with undo in the snackbar, like on the inbox card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDialog(item: Item, data: FamilyData, model: AppModel, photos: PhotoLoader?, onClose: () -> Unit) {
    val c = LocalFamilyColors.current
    var title by remember(item.id) { mutableStateOf(item.title) }
    val drafts = rememberExtraDrafts(model, item.id)
    val saveTitle = {
        if (title.isNotBlank() && title != item.title) model.rename(item, title)
        saveExtraDrafts(model, item.id, drafts)
    }
    // Every way out of the dialog keeps a changed title and a typed note instead of dropping them.
    fun act(action: () -> Unit) { saveTitle(); onClose(); action() }
    val active = item.status == ItemStatus.OPEN || item.status == ItemStatus.INBOX
    AlertDialog(
        onDismissRequest = { saveTitle(); onClose() },
        title = { Text(stringResource(Res.string.item_dialog_title)) },
        text = {
            // Scrolls at 200 % font size, where photo, chips and buttons no longer fit (P1-4).
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(Res.string.item_field_title)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                item.photoPath?.let { PhotoThumb(it, photos, height = 200) }
                if (active) ItemChips(item, data, model) else StatusLabel(item, data)
                ItemExtrasSection(item.id, model, photos, drafts)
                ItemLinks(item, data, model, ::act)
                if (item.reasons.isNotEmpty()) {
                    Text(
                        stringResource(Res.string.item_rule, item.reasons.joinToString(" · ")),
                        color = c.textTertiary, fontSize = 12.sp,
                    )
                }
                ItemActions(item, data, model, ::act)
            }
        },
        confirmButton = {
            TextButton(onClick = { saveTitle(); onClose() }) { Text(stringResource(Res.string.item_finish)) }
        },
    )
}

/**
 * Who takes care, until when, for whom: the same chips as on the inbox card, applied at once.
 * An appointment also gets its time and who takes part, which replaces "betrifft".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemChips(item: Item, data: FamilyData, model: AppModel) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PersonChip(
            data = data,
            selectedId = item.assignee,
            origin = item.assigneeOrigin,
            question = stringResource(Res.string.item_who_cares),
            prefix = null,
            allowNone = false,
            onPick = { id -> id?.let { model.setAssignee(item, it) } },
        )
        DateChip(item, model.today()) { model.setDue(item, it) }
        EventChips(item, data, model)
        if (!item.isEvent) {
            PersonChip(
                data = data,
                selectedId = item.concerns,
                origin = item.concernsOrigin,
                question = stringResource(Res.string.item_concerns_whom),
                prefix = stringResource(Res.string.item_concerns_prefix),
                allowNone = true,
                onPick = { model.setConcerns(item, it) },
            )
        }
    }
}

/** The buttons of the detail dialog; [act] closes the dialog first and keeps a changed title. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemActions(item: Item, data: FamilyData, model: AppModel, act: (() -> Unit) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (item.status) {
            ItemStatus.OPEN -> Button(onClick = { act { model.complete(item) } }) {
                Text(stringResource(Res.string.item_done))
            }
            ItemStatus.INBOX -> Button(onClick = { act { model.confirm(item) } }) {
                Text(stringResource(if (item.assignee == null) Res.string.item_take_mine else Res.string.item_confirm))
            }
            else -> Unit
        }
        if (item.status == ItemStatus.OPEN && item.assignee != data.selfId) {
            TextButton(onClick = { act { model.takeOver(item) } }) { Text(stringResource(Res.string.item_take_over)) }
        }
        if (item.status != ItemStatus.INBOX) {
            TextButton(onClick = { act { model.reopen(item) } }) { Text(stringResource(Res.string.item_back_to_inbox)) }
        }
        TextButton(onClick = { act { model.delete(item) } }) { Text(stringResource(Res.string.item_delete)) }
    }
}
