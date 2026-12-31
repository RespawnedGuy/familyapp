package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.AppInfo
import io.github.respawnedguy.familyapp.domain.CaptureAction
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.SettingsPage
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.reminders_blocked
import io.github.respawnedguy.familyapp.resources.settings_about_note
import io.github.respawnedguy.familyapp.resources.settings_backup_choose
import io.github.respawnedguy.familyapp.resources.settings_backup_code
import io.github.respawnedguy.familyapp.resources.settings_backup_code_note
import io.github.respawnedguy.familyapp.resources.settings_backup_error
import io.github.respawnedguy.familyapp.resources.settings_backup_folder
import io.github.respawnedguy.familyapp.resources.settings_backup_intro
import io.github.respawnedguy.familyapp.resources.settings_backup_never
import io.github.respawnedguy.familyapp.resources.settings_backup_now
import io.github.respawnedguy.familyapp.resources.settings_backup_other
import io.github.respawnedguy.familyapp.resources.settings_backup_stop
import io.github.respawnedguy.familyapp.resources.settings_backup_summary
import io.github.respawnedguy.familyapp.resources.settings_capture_faster
import io.github.respawnedguy.familyapp.resources.settings_capture_first
import io.github.respawnedguy.familyapp.resources.settings_capture_photo
import io.github.respawnedguy.familyapp.resources.settings_capture_text
import io.github.respawnedguy.familyapp.resources.settings_capture_voice
import io.github.respawnedguy.familyapp.resources.settings_name_label
import io.github.respawnedguy.familyapp.resources.settings_name_save
import io.github.respawnedguy.familyapp.resources.settings_profile_note
import io.github.respawnedguy.familyapp.resources.settings_reminders_note
import io.github.respawnedguy.familyapp.resources.settings_reminders_switch
import io.github.respawnedguy.familyapp.resources.settings_restore
import io.github.respawnedguy.familyapp.resources.settings_restore_note
import io.github.respawnedguy.familyapp.resources.settings_restore_title
import io.github.respawnedguy.familyapp.resources.settings_restore_undo
import io.github.respawnedguy.familyapp.resources.settings_speech_online
import io.github.respawnedguy.familyapp.resources.settings_speech_online_note
import io.github.respawnedguy.familyapp.update.UpdateController
import io.github.respawnedguy.familyapp.update.UpdateSection
import org.jetbrains.compose.resources.stringResource

/** One settings page; the top bar names it (see [title]). */
@Composable
internal fun SettingsPageContent(
    page: SettingsPage,
    data: FamilyData,
    model: AppModel,
    updates: UpdateController?,
    versionName: String,
) {
    when (page) {
        SettingsPage.PROFILE -> SettingsGroup(null) { ProfileSettings(data, model) }
        SettingsPage.CAPTURE -> SettingsGroup(null) {
            CaptureChoice(data.settings.firstCaptureAction, model)
            if (model.can.speech) OnlineSpeech(data.settings.allowOnlineSpeech, model)
        }
        SettingsPage.REMINDERS -> SettingsGroup(null) { ReminderSettings(data.settings.remindersOn, model) }
        SettingsPage.SHOPPING -> ShoppingSettings(data, model)
        SettingsPage.RECIPE_AI -> SettingsGroup(null) { RecipeAiSettings(data.settings.recipeAiKey, model) }
        SettingsPage.DEVICES -> LocalSync.current?.let { SyncSettings(it, data, model.repo.now()) }
        SettingsPage.BACKUP -> BackupSettings(data, model)
        SettingsPage.UPDATES -> updates?.let { UpdateSection(it, Modifier.padding(vertical = 8.dp)) }
        SettingsPage.MEASUREMENTS -> MeasurementsGroup(data, model)
        SettingsPage.ABOUT -> SettingsGroup(null) { AboutSettings(versionName) }
    }
}

@Composable
private fun ProfileSettings(data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    var name by remember { mutableStateOf(data.self?.name.orEmpty()) }
    OutlinedTextField(
        value = name, onValueChange = { name = it },
        label = { Text(stringResource(Res.string.settings_name_label)) },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    if (name.isNotBlank() && name.trim() != data.self?.name) {
        Button(onClick = { model.renameSelf(name) }) { Text(stringResource(Res.string.settings_name_save)) }
    }
    Text(stringResource(Res.string.settings_profile_note), fontSize = 12.sp, color = c.textTertiary)
}

/** What the first tap on "Erfassen" starts (D3); also a step of the first-start setup. */
@Composable
internal fun CaptureChoice(wished: CaptureAction, model: AppModel) {
    val chosen = model.can.capture(wished)
    val c = LocalFamilyColors.current
    Text(stringResource(Res.string.settings_capture_first), fontSize = 14.sp, color = c.textSecondary)
    val options = listOf(
        CaptureAction.VOICE to Res.string.settings_capture_voice,
        CaptureAction.PHOTO to Res.string.settings_capture_photo,
        CaptureAction.TEXT to Res.string.settings_capture_text,
    ).filter { (action, _) -> action in model.can.captureActions }
    // One radio group: TalkBack announces "1 of 3, selected"; the whole row is the target (P1-6).
    Column(Modifier.selectableGroup()) {
        options.forEach { (action, label) ->
            RadioRow(stringResource(label), chosen == action) { model.setFirstCaptureAction(action) }
        }
    }
}

@Composable
internal fun RadioRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = 12.dp), fontSize = 15.sp, color = c.text)
    }
}

@Composable
private fun OnlineSpeech(allowed: Boolean, model: AppModel) {
    val c = LocalFamilyColors.current
    SwitchRow(
        stringResource(Res.string.settings_speech_online),
        stringResource(Res.string.settings_speech_online_note),
        allowed,
    ) { model.setAllowOnlineSpeech(it) }
    Text(stringResource(Res.string.settings_capture_faster), fontSize = 12.sp, color = c.textTertiary)
}

@Composable
private fun ReminderSettings(on: Boolean, model: AppModel) {
    val c = LocalFamilyColors.current
    SwitchRow(
        stringResource(Res.string.settings_reminders_switch),
        stringResource(Res.string.settings_reminders_note),
        on,
    ) { model.setRemindersOn(it) }
    // FMEA F4: switched on here but blocked by the system would fail silently.
    if (on && model.notificationsBlocked()) {
        Text(stringResource(Res.string.reminders_blocked), fontSize = 13.sp, color = c.overdue)
    }
}

/** Whole row is one switch for screen readers and a large touch target (P1-6). */
@Composable
private fun SwitchRow(title: String, note: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = c.text)
            Text(note, fontSize = 12.sp, color = c.textTertiary)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Backup on top, restoring (which replaces the current state) in its own group at the bottom. */
@Composable
private fun BackupSettings(data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    val s = data.settings
    SettingsGroup(null) {
        Text(stringResource(Res.string.settings_backup_intro), fontSize = 13.sp, color = c.textSecondary)
        val folder = s.backupFolder
        if (folder == null) {
            Button(onClick = { model.chooseBackupFolder() }) { Text(stringResource(Res.string.settings_backup_choose)) }
        } else {
            Text(
                stringResource(Res.string.settings_backup_folder, model.describeFolder(folder)),
                fontSize = 14.sp, color = c.text,
            )
            val last = s.lastBackupMs
                ?.let { stringResource(Res.string.settings_backup_summary, ago(it, model.repo.now())) }
                ?: stringResource(Res.string.settings_backup_never)
            Text(last, fontSize = 13.sp, color = c.textSecondary)
            s.lastBackupError?.let {
                Text(stringResource(Res.string.settings_backup_error, it), fontSize = 13.sp, color = c.overdue)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { model.backupNow() }) { Text(stringResource(Res.string.settings_backup_now)) }
                OutlinedButton(onClick = { model.chooseBackupFolder() }) {
                    Text(stringResource(Res.string.settings_backup_other))
                }
            }
        }
        s.backupCode?.let { RecoveryCode(it) }
        if (folder != null) {
            TextButton(onClick = { model.stopBackups() }) { Text(stringResource(Res.string.settings_backup_stop)) }
        }
    }
    SettingsGroup(stringResource(Res.string.settings_restore_title)) {
        Text(stringResource(Res.string.settings_restore_note), fontSize = 12.sp, color = c.textTertiary)
        OutlinedButton(onClick = { model.restoreFromFolder() }) { Text(stringResource(Res.string.settings_restore)) }
        if (model.hasRestoreSnapshot()) {
            TextButton(onClick = { model.restoreSnapshot() }) { Text(stringResource(Res.string.settings_restore_undo)) }
        }
    }
}

/** The recovery code, readable character by character for screen readers; also in the setup. */
@Composable
internal fun RecoveryCode(code: String) {
    val c = LocalFamilyColors.current
    Text(
        stringResource(Res.string.settings_backup_code),
        fontSize = 14.sp, color = c.text, fontWeight = FontWeight.SemiBold,
    )
    Text(
        code, fontSize = 20.sp, color = c.text, fontFamily = FontFamily.Monospace,
        modifier = Modifier.semantics { contentDescription = code.toList().joinToString(" ") },
    )
    Text(stringResource(Res.string.settings_backup_code_note), fontSize = 12.sp, color = c.textTertiary)
}

@Composable
private fun AboutSettings(versionName: String) {
    val c = LocalFamilyColors.current
    Text("${AppInfo.NAME} · ${AppInfo.versionLabel(versionName)}", fontSize = 14.sp, color = c.text)
    Text(stringResource(Res.string.settings_about_note), fontSize = 12.sp, color = c.textTertiary)
    OffersAttribution()
}
