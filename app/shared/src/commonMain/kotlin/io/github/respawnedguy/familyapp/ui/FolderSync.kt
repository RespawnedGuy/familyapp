package io.github.respawnedguy.familyapp.ui

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.sync_folder_choose
import io.github.respawnedguy.familyapp.resources.sync_folder_current
import io.github.respawnedguy.familyapp.resources.sync_folder_explain
import io.github.respawnedguy.familyapp.resources.sync_folder_last
import io.github.respawnedguy.familyapp.resources.sync_folder_never
import io.github.respawnedguy.familyapp.resources.sync_folder_stop
import io.github.respawnedguy.familyapp.resources.sync_folder_title
import io.github.respawnedguy.familyapp.sync.SyncStatus
import io.github.respawnedguy.familyapp.sync.SyncUi
import org.jetbrains.compose.resources.stringResource

/** Second way to sync, through a folder every phone sees; part of "Geräte und Abgleich". */
@Composable
internal fun FolderSync(sync: SyncUi, status: SyncStatus, now: Long) {
    val c = LocalFamilyColors.current
    Text(
        stringResource(Res.string.sync_folder_title),
        fontSize = 15.sp, color = c.text, fontWeight = FontWeight.SemiBold,
    )
    Text(stringResource(Res.string.sync_folder_explain), fontSize = 12.sp, color = c.textTertiary)
    val folder = status.folder
    if (folder == null) {
        val pick = { sync.platform.pickFolder { ref -> if (ref != null) sync.controller.useFolder(ref) } }
        OutlinedButton(onClick = pick) { Text(stringResource(Res.string.sync_folder_choose)) }
    } else {
        Text(
            stringResource(Res.string.sync_folder_current, sync.platform.describeFolder(folder)),
            fontSize = 14.sp, color = c.text,
        )
        val last = status.lastFolderSyncMs?.let { stringResource(Res.string.sync_folder_last, ago(it, now)) }
            ?: stringResource(Res.string.sync_folder_never)
        Text(last, fontSize = 13.sp, color = c.textSecondary)
        TextButton(onClick = { sync.controller.useFolder(null) }) {
            Text(stringResource(Res.string.sync_folder_stop))
        }
    }
}
