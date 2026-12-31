package io.github.respawnedguy.familyapp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.CaptureAction
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Views
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.Feedback
import io.github.respawnedguy.familyapp.presentation.KitchenRoute
import io.github.respawnedguy.familyapp.presentation.RestoreCodeRequest
import io.github.respawnedguy.familyapp.presentation.Tab
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.app_tagline
import io.github.respawnedguy.familyapp.resources.common_cancel
import io.github.respawnedguy.familyapp.resources.feedback_undo
import io.github.respawnedguy.familyapp.resources.nav_capture
import io.github.respawnedguy.familyapp.resources.onboarding_invited
import io.github.respawnedguy.familyapp.resources.onboarding_name_placeholder
import io.github.respawnedguy.familyapp.resources.onboarding_name_question
import io.github.respawnedguy.familyapp.resources.onboarding_no_account
import io.github.respawnedguy.familyapp.resources.onboarding_start
import io.github.respawnedguy.familyapp.resources.restore_code_example
import io.github.respawnedguy.familyapp.resources.restore_code_open
import io.github.respawnedguy.familyapp.resources.restore_code_prompt
import io.github.respawnedguy.familyapp.resources.restore_code_title
import io.github.respawnedguy.familyapp.resources.restore_code_wrong
import io.github.respawnedguy.familyapp.resources.save_problem_retry
import io.github.respawnedguy.familyapp.resources.tab_family
import io.github.respawnedguy.familyapp.resources.tab_search
import io.github.respawnedguy.familyapp.resources.tab_today
import io.github.respawnedguy.familyapp.resources.tab_upcoming
import io.github.respawnedguy.familyapp.resources.update_banner_hide
import io.github.respawnedguy.familyapp.sync.SyncUi
import io.github.respawnedguy.familyapp.ui.Button
import io.github.respawnedguy.familyapp.ui.CaptureSheet
import io.github.respawnedguy.familyapp.ui.CookOverlay
import io.github.respawnedguy.familyapp.ui.DaySheetDialog
import io.github.respawnedguy.familyapp.ui.FamilyIcons
import io.github.respawnedguy.familyapp.ui.FamilyScreen
import io.github.respawnedguy.familyapp.ui.FamilyTheme
import io.github.respawnedguy.familyapp.ui.FitLabel
import io.github.respawnedguy.familyapp.ui.JoinFamilyForm
import io.github.respawnedguy.familyapp.ui.KitchenScreen
import io.github.respawnedguy.familyapp.ui.LocalFamilyColors
import io.github.respawnedguy.familyapp.ui.LocalSync
import io.github.respawnedguy.familyapp.ui.MainTopBar
import io.github.respawnedguy.familyapp.ui.Motion
import io.github.respawnedguy.familyapp.ui.OutlinedButton
import io.github.respawnedguy.familyapp.ui.PairingOverlay
import io.github.respawnedguy.familyapp.ui.PeopleScreen
import io.github.respawnedguy.familyapp.ui.PhotoLoader
import io.github.respawnedguy.familyapp.ui.PlanSheetDialog
import io.github.respawnedguy.familyapp.ui.Radius
import io.github.respawnedguy.familyapp.ui.SearchScreen
import io.github.respawnedguy.familyapp.ui.SettingsScreen
import io.github.respawnedguy.familyapp.ui.SetupOverlay
import io.github.respawnedguy.familyapp.ui.TextButton
import io.github.respawnedguy.familyapp.ui.TodayScreen
import io.github.respawnedguy.familyapp.ui.UpcomingScreen
import io.github.respawnedguy.familyapp.ui.hiddenUnderSetup
import io.github.respawnedguy.familyapp.ui.mainTitle
import io.github.respawnedguy.familyapp.update.UpdateController
import io.github.respawnedguy.familyapp.update.UpdateSection
import io.github.respawnedguy.familyapp.update.UpdateState
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Root of the shared UI (Android now, iOS later). Navigation A from the design doc:
 * Heute · Familie · Erfassen (centre) · Demnächst · Suchen, settings behind the own avatar.
 */
@Suppress("LongParameterList") // the root takes every platform service once
@Composable
fun App(
    versionName: String,
    model: AppModel,
    photos: PhotoLoader?,
    reducedMotion: Boolean,
    updates: UpdateController? = null,
    /** Pairing and sync (ADR 0003, 0006); null where the platform cannot sync yet. */
    sync: SyncUi? = null,
) {
    FamilyTheme {
        val c = LocalFamilyColors.current
        val data by model.repo.data.collectAsState()
        // Phones without pairing (iOS for now) skip that step of the first-start setup.
        SideEffect { model.setup.canPair = sync != null }
        CompositionLocalProvider(LocalSync provides sync) {
            Box(Modifier.fillMaxSize().background(c.background)) {
                if (data.selfId == null) {
                    Onboarding(model)
                } else {
                    Main(data, model, photos, reducedMotion, updates, versionName)
                }
                if (sync != null) PairingOverlay(sync, data, model)
                if (updates != null) UpdateBanner(updates, Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

object AppInfo {
    const val NAME = "FamilyApp"

    fun versionLabel(versionName: String): String =
        if (versionName.isBlank()) "Version unbekannt" else "Version $versionName"
}

@Composable
private fun Onboarding(model: AppModel) {
    val c = LocalFamilyColors.current
    var name by remember { mutableStateOf("") }
    var invited by remember { mutableStateOf(false) }
    val sync = LocalSync.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(21.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp, Alignment.CenterVertically),
    ) {
        Spacer(Modifier.height(55.dp))
        if (invited && sync != null) {
            JoinFamilyForm(sync, name, hasOwnData = false) { invited = false }
        } else {
            Text(AppInfo.NAME, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = c.text)
            Text(stringResource(Res.string.app_tagline), fontSize = 17.sp, color = c.textSecondary)
            Text(
                stringResource(Res.string.onboarding_name_question),
                fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.text,
                modifier = Modifier.padding(top = 21.dp),
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(stringResource(Res.string.onboarding_name_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { model.beginFamily(name) }),
                modifier = Modifier.fillMaxWidth(),
            )
            // The place is kept, so nothing jumps when the button appears with the first letter.
            Box(Modifier.fillMaxWidth().heightIn(min = 55.dp)) {
                if (name.isNotBlank()) {
                    Button(
                        onClick = { model.beginFamily(name) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 55.dp),
                    ) { Text(stringResource(Res.string.onboarding_start), fontSize = 16.sp) }
                }
            }
            Text(
                stringResource(Res.string.onboarding_no_account),
                fontSize = 13.sp, color = c.textTertiary,
            )
            if (sync != null) {
                OutlinedButton(onClick = { invited = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 55.dp)) {
                    Text(stringResource(Res.string.onboarding_invited), fontSize = 16.sp)
                }
            }
        }
        model.repo.loadProblem?.let { Text(it, fontSize = 13.sp, color = c.overdue) }
    }
}

@Composable
private fun Main(
    data: FamilyData,
    model: AppModel,
    photos: PhotoLoader?,
    reducedMotion: Boolean,
    updates: UpdateController?,
    versionName: String,
) {
    val c = LocalFamilyColors.current
    val tab by model.tab.collectAsState()
    val settingsOpen by model.settingsOpen.collectAsState()
    val capture by model.capture.collectAsState()
    val feedback by model.feedback.collectAsState()
    val saveProblem by model.repo.saveProblem.collectAsState()
    val restoreCode by model.restoreCode.collectAsState()
    val kitchen by model.kitchen.route.collectAsState()
    val people by model.people.route.collectAsState()
    val planSheet by model.offers.plan.sheet.collectAsState()
    val daySheet by model.offers.week.sheet.collectAsState()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().hiddenUnderSetup(data.settings.setupOpen)) {
            val kitchenRoute = kitchen
            val peopleRoute = people
            MainTopBar(settingsOpen, peopleRoute, kitchenRoute, data, model)
            saveProblem?.let { SaveProblemBanner(it) { model.retrySave() } }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (settingsOpen) {
                    SettingsScreen(data, model, updates, versionName)
                } else if (peopleRoute != null) {
                    PeopleScreen(peopleRoute, data, model, photos, reducedMotion)
                } else if (kitchenRoute != null) {
                    KitchenScreen(kitchenRoute, data, model, photos)
                } else when (tab) {
                    Tab.TODAY -> TodayScreen(data, model, photos, reducedMotion)
                    Tab.FAMILY -> FamilyScreen(data, model, photos, reducedMotion)
                    Tab.UPCOMING -> UpcomingScreen(data, model, photos)
                    Tab.SEARCH -> SearchScreen(data, model, photos)
                }
                FeedbackBar(feedback, model, reducedMotion, Modifier.align(Alignment.BottomCenter))
            }
            val first = model.can.capture(data.settings.firstCaptureAction)
            BottomBar(tab.takeUnless { settingsOpen }, Views.inbox(data).size, first, model)
        }
        // Cooking mode covers everything, bars included (concept "Kochmodus").
        (kitchen as? KitchenRoute.Cook)?.let { CookOverlay(it, data, model) }
        // First-start setup covers everything; pairing and the update banner still lie above it.
        SetupOverlay(data, model)
        CaptureSheet(capture, model, reducedMotion)
        restoreCode?.let { RestoreCodeDialog(it, model) }
        planSheet?.let { PlanSheetDialog(it, model) }
        daySheet?.let { DaySheetDialog(it, data, model) }
    }
}

/** Stays until saving works again (P0-1): data loss must never be silent. */
@Composable
private fun SaveProblemBanner(message: String, onRetry: () -> Unit) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 5.dp).clip(RoundedCornerShape(Radius.Card))
            .background(c.card).border(1.dp, c.overdue, RoundedCornerShape(Radius.Card)).padding(13.dp)
            .semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Text(message, color = c.overdue, fontSize = 14.sp)
        TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(Res.string.save_problem_retry))
        }
    }
}

/** Asks for the recovery code when a backup does not open with the code on this phone. */
@Composable
private fun RestoreCodeDialog(request: RestoreCodeRequest, model: AppModel) {
    val c = LocalFamilyColors.current
    var code by remember(request) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { model.cancelRestore() },
        title = { Text(stringResource(Res.string.restore_code_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        if (request.wrong) Res.string.restore_code_wrong else Res.string.restore_code_prompt,
                    ),
                    color = if (request.wrong) c.overdue else c.text,
                )
                OutlinedTextField(
                    value = code, onValueChange = { code = it }, singleLine = true,
                    label = { Text(stringResource(Res.string.restore_code_example)) },
                )
            }
        },
        confirmButton = {
            if (code.isNotBlank()) {
                TextButton(onClick = { model.restoreWithCode(code) }) {
                    Text(stringResource(Res.string.restore_code_open))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { model.cancelRestore() }) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

@Composable
private fun BottomBar(selected: Tab?, inboxCount: Int, first: CaptureAction, model: AppModel) {
    val c = LocalFamilyColors.current
    Row(
        // Minimum instead of fixed height: labels must not be cut off at 200 % font size (P1-6).
        Modifier.fillMaxWidth().background(c.background).navigationBarsPadding().heightIn(min = 55.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavItem(Tab.TODAY, FamilyIcons.Today, selected == Tab.TODAY, badge = inboxCount) { model.select(Tab.TODAY) }
        NavItem(Tab.FAMILY, FamilyIcons.Family, selected == Tab.FAMILY) { model.select(Tab.FAMILY) }
        // Erfassen: centre, slightly raised (D2). The first tap starts speech at once (D3).
        val capture = stringResource(Res.string.nav_capture)
        Column(
            Modifier.weight(1f).semantics { role = Role.Button }
                .clickable(onClickLabel = capture) { model.startCapture("Knopf", model.elapsedMs()) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                // Rounded square in ink, no shadow ("A organisch"): the one loud shape in the bar.
                Modifier.offset(y = (-8).dp).size(width = 55.dp, height = 55.dp)
                    .clip(RoundedCornerShape(Radius.Sheet)).background(c.accent),
                contentAlignment = Alignment.Center,
            ) {
                val icon = when (first) {
                    CaptureAction.VOICE -> FamilyIcons.Mic
                    CaptureAction.PHOTO -> FamilyIcons.Camera
                    CaptureAction.TEXT -> FamilyIcons.Keyboard
                }
                Icon(icon, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(34.dp))
            }
            FitLabel(
                capture,
                TextStyle(color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                Modifier.offset(y = (-5).dp).padding(horizontal = 2.dp),
            )
        }
        NavItem(Tab.UPCOMING, FamilyIcons.Upcoming, selected == Tab.UPCOMING) { model.select(Tab.UPCOMING) }
        NavItem(Tab.SEARCH, FamilyIcons.Search, selected == Tab.SEARCH) { model.select(Tab.SEARCH) }
    }
}

internal val Tab.label: StringResource
    get() = when (this) {
        Tab.TODAY -> Res.string.tab_today
        Tab.FAMILY -> Res.string.tab_family
        Tab.UPCOMING -> Res.string.tab_upcoming
        Tab.SEARCH -> Res.string.tab_search
    }

@Composable
private fun RowScope.NavItem(tab: Tab, icon: ImageVector, selected: Boolean, badge: Int = 0, onClick: () -> Unit) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.weight(1f).heightIn(min = 55.dp).selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Box(
                Modifier.clip(RoundedCornerShape(Radius.Chip)).background(if (selected) c.chip else c.background)
                    .padding(horizontal = 13.dp, vertical = 5.dp),
            ) {
                val tint = if (selected) c.text else c.textSecondary
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            }
            if (badge > 0) {
                Text(
                    badge.toString(),
                    Modifier.align(Alignment.TopEnd).clip(CircleShape).background(c.accent).padding(horizontal = 5.dp),
                    color = c.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        FitLabel(
            stringResource(tab.label),
            TextStyle(
                color = if (selected) c.text else c.textSecondary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            Modifier.padding(horizontal = 2.dp),
        )
    }
}

/** Bottom message with "Rückgängig", visible for 6 s (design: undo beats warning dialogs). */
@Composable
private fun FeedbackBar(feedback: Feedback?, model: AppModel, reducedMotion: Boolean, modifier: Modifier) {
    val c = LocalFamilyColors.current
    var last by remember { mutableStateOf<Feedback?>(null) }
    if (feedback != null) last = feedback
    // People who set a longer "time to take action" in the system get it here too (WCAG 2.2.1).
    val a11y = LocalAccessibilityManager.current
    LaunchedEffect(feedback?.id) {
        val f = feedback ?: return@LaunchedEffect
        val visible = a11y?.calculateRecommendedTimeoutMillis(
            Motion.UNDO_VISIBLE_MS,
            containsIcons = false,
            containsText = true,
            containsControls = f.undo != null || f.action != null,
        ) ?: Motion.UNDO_VISIBLE_MS
        delay(visible)
        model.dismissFeedback(f.id)
    }
    val enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically(tween(Motion.FEEDBACK_MS, easing = Motion.Standard)) { it } + fadeIn()
    val exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically(tween(Motion.FEEDBACK_MS, easing = Motion.Standard)) { it } + fadeOut()
    AnimatedVisibility(feedback != null, modifier = modifier, enter = enter, exit = exit) {
        val f = last ?: return@AnimatedVisibility
        Row(
            // Polite live region: TalkBack reads "Gespeichert." without the person looking for it (WCAG 4.1.3).
            Modifier.padding(13.dp).fillMaxWidth().clip(RoundedCornerShape(Radius.Card))
                .background(c.text).padding(start = 13.dp, end = 5.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(f.message, Modifier.weight(1f).padding(vertical = 13.dp), color = c.background, fontSize = 14.sp)
            f.action?.let { action ->
                TextButton(onClick = { model.runAction(f) }) { Text(action.label, color = c.background) }
            }
            if (f.undo != null) {
                TextButton(onClick = { model.undo(f) }) {
                    Text(stringResource(Res.string.feedback_undo), color = c.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * The updater must stay reachable on every screen, also during onboarding (the CI update test
 * installs a fresh app and expects "Installieren" right after the start).
 */
@Composable
private fun UpdateBanner(updates: UpdateController, modifier: Modifier) {
    val state by updates.state.collectAsState()
    var hiddenFor by remember { mutableStateOf<UpdateState?>(null) }
    val active = state is UpdateState.Available || state is UpdateState.Downloading || state is UpdateState.NeedsPermission ||
        state is UpdateState.Installing || state is UpdateState.Failed
    if (!active || hiddenFor == state) return
    val c = LocalFamilyColors.current
    Column(modifier.statusBarsPadding().padding(13.dp).clip(RoundedCornerShape(Radius.Card)).background(c.background)) {
        UpdateSection(updates, withSettings = false)
        TextButton(onClick = { hiddenFor = state }, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(Res.string.update_banner_hide))
        }
    }
}
