package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.presentation.AppModel

/** One loud button for the next step, the rest quiet; every one ends the dialog via [act]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemActions(item: Item, data: FamilyData, model: AppModel, act: (() -> Unit) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (item.status) {
            ItemStatus.OPEN -> Button(onClick = { act { model.complete(item) } }) { Text("Erledigt") }
            ItemStatus.INBOX -> Button(onClick = { act { model.confirm(item) } }) {
                Text(if (item.assignee == null) "Mach ich" else "Passt")
            }
            else -> Unit
        }
        if (item.status == ItemStatus.OPEN && item.assignee != data.selfId) {
            TextButton(onClick = { act { model.takeOver(item) } }) { Text("Übernehme ich") }
        }
        if (item.status != ItemStatus.INBOX) {
            TextButton(onClick = { act { model.reopen(item) } }) { Text("Zurück in den Eingang") }
        }
        TextButton(onClick = { act { model.delete(item) } }) { Text("Löschen") }
    }
}
