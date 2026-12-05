package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.MemberKind
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.SetupStep
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.settings_backup_choose
import io.github.respawnedguy.familyapp.resources.settings_backup_folder
import io.github.respawnedguy.familyapp.resources.settings_devices_count
import io.github.respawnedguy.familyapp.resources.setup_back
import io.github.respawnedguy.familyapp.resources.setup_backup_text
import io.github.respawnedguy.familyapp.resources.setup_backup_title
import io.github.respawnedguy.familyapp.resources.setup_capture_text
import io.github.respawnedguy.familyapp.resources.setup_capture_title
import io.github.respawnedguy.familyapp.resources.setup_done
import io.github.respawnedguy.familyapp.resources.setup_later
import io.github.respawnedguy.familyapp.resources.setup_next
import io.github.respawnedguy.familyapp.resources.setup_pair_button
import io.github.respawnedguy.familyapp.resources.setup_pair_text
import io.github.respawnedguy.familyapp.resources.setup_pair_title
import io.github.respawnedguy.familyapp.resources.setup_people_add
import io.github.respawnedguy.familyapp.resources.setup_people_adult
import io.github.respawnedguy.familyapp.resources.setup_people_child
import io.github.respawnedguy.familyapp.resources.setup_people_name
import io.github.respawnedguy.familyapp.resources.setup_people_text
import io.github.respawnedguy.familyapp.resources.setup_people_title
import io.github.respawnedguy.familyapp.resources.setup_progress
import io.github.respawnedguy.familyapp.resources.setup_reminders_off
import io.github.respawnedguy.familyapp.resources.setup_reminders_on
import io.github.respawnedguy.familyapp.resources.setup_reminders_text
import io.github.respawnedguy.familyapp.resources.setup_reminders_title
import io.github.respawnedguy.familyapp.resources.setup_shopping_text
import io.github.respawnedguy.familyapp.resources.setup_shopping_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * First-start setup (Ersteinrichtung) over the whole app: one important setting per step, saved the
 * moment it is chosen. "Später" ends it at any step, settings › "Ersteinrichtung" starts it again.
 * Buttons only, no swiping (design D5), no vibration.
 */
@Composable
fun SetupOverlay(data: FamilyData, model: AppModel) {
    if (!data.settings.setupOpen) return
    val c = LocalFamilyColors.current
    val step by model.setup.step.collectAsState()
    val steps = model.setup.steps
    val index = steps.indexOf(step).coerceAtLeast(0)
    Column(
        Modifier.fillMaxSize().background(c.background)
            // Catches every touch, so nothing reaches the app underneath (a plain background lets taps through).
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
            .statusBarsPadding().navigationBarsPadding().imePadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.setup_progress, index + 1, steps.size),
                Modifier.weight(1f), fontSize = 14.sp, color = c.textSecondary,
            )
            TextButton(onClick = { model.setup.finish() }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.setup_later))
            }
        }
        // The line above already says "Schritt 2 von 6": the bar stays silent for screen readers.
        LinearProgressIndicator(
            progress = { (index + 1f) / steps.size },
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}, color = c.accent, trackColor = c.chip,
        )
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StepContent(step, data, model)
        }
        SetupButtons(first = index == 0, last = index == steps.lastIndex, model)
    }
}

/** Under the setup the app is hidden from screen readers; the setup itself catches every touch. */
fun Modifier.hiddenUnderSetup(setupOpen: Boolean): Modifier = if (setupOpen) clearAndSetSemantics {} else this

@Composable
private fun SetupButtons(first: Boolean, last: Boolean, model: AppModel) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!first) {
            OutlinedButton(onClick = { model.setup.back() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(stringResource(Res.string.setup_back), fontSize = 16.sp)
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        Button(onClick = { model.setup.next() }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
            Text(stringResource(if (last) Res.string.setup_done else Res.string.setup_next), fontSize = 16.sp)
        }
    }
}

@Composable
private fun StepContent(step: SetupStep, data: FamilyData, model: AppModel) {
    val s = data.settings
    when (step) {
        SetupStep.CAPTURE -> {
            StepIntro(Res.string.setup_capture_title, Res.string.setup_capture_text)
            CaptureChoice(s.firstCaptureAction) { model.setFirstCaptureAction(it) }
        }
        SetupStep.PEOPLE -> {
            StepIntro(Res.string.setup_people_title, Res.string.setup_people_text)
            PeopleStep(data, model)
        }
        SetupStep.PAIR -> {
            StepIntro(Res.string.setup_pair_title, Res.string.setup_pair_text)
            PairStep()
        }
        SetupStep.REMINDERS -> {
            StepIntro(Res.string.setup_reminders_title, Res.string.setup_reminders_text)
            Column(Modifier.selectableGroup()) {
                val options = listOf(true to Res.string.setup_reminders_on, false to Res.string.setup_reminders_off)
                options.forEach { (on, label) ->
                    RadioRow(stringResource(label), s.remindersOn == on) { model.setup.setReminders(on) }
                }
            }
        }
        SetupStep.SHOPPING -> {
            StepIntro(Res.string.setup_shopping_title, Res.string.setup_shopping_text)
            PlaceAndMarkets(data.place, model)
        }
        SetupStep.BACKUP -> {
            StepIntro(Res.string.setup_backup_title, Res.string.setup_backup_text)
            BackupStep(data, model)
        }
    }
}

@Composable
private fun StepIntro(title: StringResource, text: StringResource) {
    val c = LocalFamilyColors.current
    Text(
        stringResource(title), Modifier.semantics { heading() },
        fontSize = 26.sp, fontWeight = FontWeight.Bold, color = c.text,
    )
    Text(stringResource(text), fontSize = 15.sp, color = c.textSecondary)
}

/** Who belongs to the family: the list grows as names are added, the own name is already there. */
@Composable
private fun PeopleStep(data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(MemberKind.CHILD) }
    val add = {
        model.addMember(name, kind)
        name = ""
    }
    data.members.forEach { member ->
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            PersonDot(member, 32.dp)
            Text(member.name, Modifier.padding(start = 12.dp), fontSize = 16.sp, color = c.text)
        }
    }
    OutlinedTextField(
        value = name, onValueChange = { name = it },
        label = { Text(stringResource(Res.string.setup_people_name)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) add() }),
        modifier = Modifier.fillMaxWidth(),
    )
    Column(Modifier.selectableGroup()) {
        RadioRow(stringResource(Res.string.setup_people_child), kind == MemberKind.CHILD) { kind = MemberKind.CHILD }
        RadioRow(stringResource(Res.string.setup_people_adult), kind == MemberKind.ADULT) { kind = MemberKind.ADULT }
    }
    OutlinedButton(onClick = add, enabled = name.isNotBlank()) { Text(stringResource(Res.string.setup_people_add)) }
}

/** Opens the existing QR pairing (it lies over the setup); the count shows when it worked. */
@Composable
private fun PairStep() {
    val c = LocalFamilyColors.current
    val sync = LocalSync.current ?: return
    val status by sync.controller.status.collectAsState()
    Button(onClick = { sync.controller.invite() }, modifier = Modifier.heightIn(min = 52.dp)) {
        Text(stringResource(Res.string.setup_pair_button))
    }
    if (status.devices.isNotEmpty()) {
        Text(stringResource(Res.string.settings_devices_count, status.devices.size), fontSize = 15.sp, color = c.text)
    }
}

@Composable
private fun BackupStep(data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    val folder = data.settings.backupFolder
    if (folder == null) {
        Button(onClick = { model.chooseBackupFolder() }, modifier = Modifier.heightIn(min = 52.dp)) {
            Text(stringResource(Res.string.settings_backup_choose))
        }
    } else {
        Text(
            stringResource(Res.string.settings_backup_folder, model.describeFolder(folder)),
            fontSize = 15.sp, color = c.text,
        )
    }
    data.settings.backupCode?.let { RecoveryCode(it) }
}
