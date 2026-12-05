package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.AppInfo
import io.github.respawnedguy.familyapp.data.AiProvider
import io.github.respawnedguy.familyapp.domain.CaptureAction
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.SettingsPage
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.measure_title
import io.github.respawnedguy.familyapp.resources.offers_settings_title
import io.github.respawnedguy.familyapp.resources.recipe_ai_claude
import io.github.respawnedguy.familyapp.resources.recipe_ai_gemini
import io.github.respawnedguy.familyapp.resources.recipe_ai_title
import io.github.respawnedguy.familyapp.resources.settings_about
import io.github.respawnedguy.familyapp.resources.settings_back
import io.github.respawnedguy.familyapp.resources.settings_backup
import io.github.respawnedguy.familyapp.resources.settings_backup_failed
import io.github.respawnedguy.familyapp.resources.settings_backup_never
import io.github.respawnedguy.familyapp.resources.settings_backup_summary
import io.github.respawnedguy.familyapp.resources.settings_capture
import io.github.respawnedguy.familyapp.resources.settings_capture_summary_photo
import io.github.respawnedguy.familyapp.resources.settings_capture_summary_text
import io.github.respawnedguy.familyapp.resources.settings_capture_summary_voice
import io.github.respawnedguy.familyapp.resources.settings_devices
import io.github.respawnedguy.familyapp.resources.settings_devices_alone
import io.github.respawnedguy.familyapp.resources.settings_devices_count
import io.github.respawnedguy.familyapp.resources.settings_group_app
import io.github.respawnedguy.familyapp.resources.settings_group_daily
import io.github.respawnedguy.familyapp.resources.settings_group_family
import io.github.respawnedguy.familyapp.resources.settings_measure_summary
import io.github.respawnedguy.familyapp.resources.settings_off
import io.github.respawnedguy.familyapp.resources.settings_profile
import io.github.respawnedguy.familyapp.resources.settings_profile_summary
import io.github.respawnedguy.familyapp.resources.settings_reminders
import io.github.respawnedguy.familyapp.resources.settings_reminders_summary
import io.github.respawnedguy.familyapp.resources.settings_reminders_summary_blocked
import io.github.respawnedguy.familyapp.resources.settings_setup
import io.github.respawnedguy.familyapp.resources.settings_setup_summary
import io.github.respawnedguy.familyapp.resources.settings_shopping_no_place
import io.github.respawnedguy.familyapp.resources.settings_shopping_summary
import io.github.respawnedguy.familyapp.resources.settings_updates
import io.github.respawnedguy.familyapp.resources.settings_updates_auto
import io.github.respawnedguy.familyapp.resources.settings_updates_manual
import io.github.respawnedguy.familyapp.update.UpdateController
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Settings after the Android settings guidelines (source.android.com/docs/core/settings/settings-guidelines):
 * a start page with few entries, frequently used ones first, grouped under headings, each entry
 * showing its current value; everything else on one page per entry. Consequential actions
 * (end backup, restore) sit at the bottom of their page.
 */
@Composable
fun SettingsScreen(data: FamilyData, model: AppModel, updates: UpdateController?, versionName: String) {
    val page by model.settingsPage.collectAsState()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
    ) {
        val current = page
        if (current == null) {
            TextButton(onClick = { model.select(model.tab.value) }) { Text(stringResource(Res.string.settings_back)) }
            SettingsStart(data, model, updates, versionName)
        } else {
            TextButton(onClick = { model.openSettings() }) { Text(stringResource(Res.string.settings_back)) }
            SettingsPageContent(current, data, model, updates, versionName)
        }
    }
}

/** Title of a settings page, also shown in the top bar while it is open. */
internal val SettingsPage.title: StringResource
    get() = when (this) {
        SettingsPage.PROFILE -> Res.string.settings_profile
        SettingsPage.CAPTURE -> Res.string.settings_capture
        SettingsPage.REMINDERS -> Res.string.settings_reminders
        SettingsPage.SHOPPING -> Res.string.offers_settings_title
        SettingsPage.RECIPE_AI -> Res.string.recipe_ai_title
        SettingsPage.DEVICES -> Res.string.settings_devices
        SettingsPage.BACKUP -> Res.string.settings_backup
        SettingsPage.UPDATES -> Res.string.settings_updates
        SettingsPage.MEASUREMENTS -> Res.string.measure_title
        SettingsPage.ABOUT -> Res.string.settings_about
    }

@Composable
private fun SettingsStart(data: FamilyData, model: AppModel, updates: UpdateController?, versionName: String) {
    val c = LocalFamilyColors.current
    val s = data.settings
    val open = { page: SettingsPage -> model.openSettings(page) }
    ProfileHeader(data) { open(SettingsPage.PROFILE) }

    SettingsHeading(Res.string.settings_group_daily)
    SettingsLink(stringResource(Res.string.settings_capture), stringResource(captureSummary(s.firstCaptureAction))) {
        open(SettingsPage.CAPTURE)
    }
    val blocked = s.remindersOn && model.notificationsBlocked()
    SettingsLink(
        stringResource(Res.string.settings_reminders),
        stringResource(
            when {
                blocked -> Res.string.settings_reminders_summary_blocked
                s.remindersOn -> Res.string.settings_reminders_summary
                else -> Res.string.settings_off
            },
        ),
        summaryColor = if (blocked) c.overdue else null,
    ) { open(SettingsPage.REMINDERS) }
    SettingsLink(stringResource(Res.string.offers_settings_title), shoppingSummary(data)) {
        open(SettingsPage.SHOPPING)
    }
    SettingsLink(stringResource(Res.string.recipe_ai_title), recipeAiSummary(s.recipeAiKey)) {
        open(SettingsPage.RECIPE_AI)
    }

    SettingsDivider()
    SettingsHeading(Res.string.settings_group_family)
    LocalSync.current?.let { sync ->
        val status by sync.controller.status.collectAsState()
        val devices = status.devices.size
        SettingsLink(
            stringResource(Res.string.settings_devices),
            if (devices == 0) stringResource(Res.string.settings_devices_alone)
            else stringResource(Res.string.settings_devices_count, devices),
        ) { open(SettingsPage.DEVICES) }
    }
    BackupLink(data, model) { open(SettingsPage.BACKUP) }

    SettingsDivider()
    SettingsHeading(Res.string.settings_group_app)
    SettingsLink(stringResource(Res.string.settings_setup), stringResource(Res.string.settings_setup_summary)) {
        model.setup.start()
    }
    if (updates != null) {
        SettingsLink(
            stringResource(Res.string.settings_updates),
            stringResource(
                if (updates.autoCheckEnabled) Res.string.settings_updates_auto else Res.string.settings_updates_manual,
            ),
        ) { open(SettingsPage.UPDATES) }
    }
    SettingsLink(stringResource(Res.string.measure_title), stringResource(Res.string.settings_measure_summary)) {
        open(SettingsPage.MEASUREMENTS)
    }
    SettingsLink(stringResource(Res.string.settings_about), AppInfo.versionLabel(versionName)) {
        open(SettingsPage.ABOUT)
    }
}

private fun captureSummary(action: CaptureAction): StringResource = when (action) {
    CaptureAction.VOICE -> Res.string.settings_capture_summary_voice
    CaptureAction.PHOTO -> Res.string.settings_capture_summary_photo
    CaptureAction.TEXT -> Res.string.settings_capture_summary_text
}

@Composable
private fun shoppingSummary(data: FamilyData): String {
    val place = data.place ?: return stringResource(Res.string.settings_shopping_no_place)
    val markets = place.markets.joinToString(", ") { it.label }
    return if (markets.isEmpty()) {
        place.label
    } else {
        stringResource(Res.string.settings_shopping_summary, markets, place.label)
    }
}

@Composable
private fun recipeAiSummary(key: String?): String = when (key?.let(AiProvider::ofKey)) {
    AiProvider.GEMINI -> stringResource(Res.string.recipe_ai_gemini)
    AiProvider.CLAUDE -> stringResource(Res.string.recipe_ai_claude)
    null -> stringResource(Res.string.settings_off)
}

@Composable
private fun BackupLink(data: FamilyData, model: AppModel, onClick: () -> Unit) {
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

/** Own name on top, like the account header of Android's settings. */
@Composable
private fun ProfileHeader(data: FamilyData, onClick: () -> Unit) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonDot(data.self, 48.dp)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(data.self?.name.orEmpty(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            Text(stringResource(Res.string.settings_profile_summary), fontSize = 13.sp, color = c.textSecondary)
        }
        Icon(FamilyIcons.ChevronRight, contentDescription = null, tint = c.textTertiary)
    }
}

@Composable
private fun SettingsHeading(text: StringResource) {
    val c = LocalFamilyColors.current
    Text(
        stringResource(text),
        Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() },
        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.accent,
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(top = 8.dp), color = LocalFamilyColors.current.outline)
}

/** One entry of the start page: title, current value below, the whole row is the target (P1-6). */
@Composable
private fun SettingsLink(title: String, summary: String, summaryColor: Color? = null, onClick: () -> Unit) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = c.text)
            Text(summary, fontSize = 13.sp, color = summaryColor ?: c.textSecondary)
        }
        Icon(FamilyIcons.ChevronRight, null, Modifier.size(24.dp), tint = c.textTertiary)
    }
}
