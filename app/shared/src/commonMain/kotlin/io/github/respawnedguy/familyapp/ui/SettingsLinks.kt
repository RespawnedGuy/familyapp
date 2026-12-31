package io.github.respawnedguy.familyapp.ui

import androidx.compose.runtime.Composable
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.settings_backup
import io.github.respawnedguy.familyapp.resources.settings_backup_failed
import io.github.respawnedguy.familyapp.resources.settings_backup_never
import io.github.respawnedguy.familyapp.resources.settings_backup_summary
import io.github.respawnedguy.familyapp.resources.settings_off
import io.github.respawnedguy.familyapp.resources.settings_reminders
import io.github.respawnedguy.familyapp.resources.settings_reminders_summary
import io.github.respawnedguy.familyapp.resources.settings_reminders_summary_blocked
import org.jetbrains.compose.resources.stringResource

// Entries of the settings start page whose current value takes more than one line to work out.

@Composable
internal fun RemindersLink(on: Boolean, model: AppModel, onClick: () -> Unit) {
    val c = LocalFamilyColors.current
    val blocked = on && model.notificationsBlocked()
    SettingsLink(
        stringResource(Res.string.settings_reminders),
        stringResource(
            when {
                blocked -> Res.string.settings_reminders_summary_blocked
                on -> Res.string.settings_reminders_summary
                else -> Res.string.settings_off
            },
        ),
        summaryColor = if (blocked) c.overdue else null,
        onClick = onClick,
    )
}

@Composable
internal fun BackupLink(data: FamilyData, model: AppModel, onClick: () -> Unit) {
    val c = LocalFamilyColors.current
    val s = data.settings
    val summary = when {
        s.backupFolder == null -> stringResource(Res.string.settings_off)
        s.lastBackupError != null -> stringResource(Res.string.settings_backup_failed)
        s.lastBackupMs != null ->
            stringResource(Res.string.settings_backup_summary, ago(s.lastBackupMs, model.repo.now()))
        else -> stringResource(Res.string.settings_backup_never)
    }
    val failed = s.backupFolder != null && s.lastBackupError != null
    SettingsLink(
        stringResource(Res.string.settings_backup), summary,
        summaryColor = if (failed) c.overdue else null, onClick = onClick,
    )
}
