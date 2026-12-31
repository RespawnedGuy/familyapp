package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pages behind the settings start page, in the order the start page lists them (Android settings
 * guidelines: frequently used first, at most 10–15 entries per screen, the rest on sub-screens).
 */
enum class SettingsPage {
    PROFILE, CAPTURE, REMINDERS, SHOPPING, RECIPE_AI, DEVICES, BACKUP, UPDATES, MEASUREMENTS, ABOUT,
}

/**
 * Steps of the first-start setup, after the existing name question (or joining a family). The own
 * name is not asked again; recipe AI stays out on purpose because cloud AI is always optional.
 */
enum class SetupStep { CAPTURE, PEOPLE, PAIR, REMINDERS, SHOPPING, BACKUP }

/**
 * First-start setup: one important setting per step, "Zurück"/"Weiter", "Später" ends it at any
 * time and "Ersteinrichtung starten" in settings brings it back. Whether it is open is stored per
 * phone ([io.github.respawnedguy.familyapp.domain.Settings.setupOpen]), so a restart resumes it;
 * the step itself is not stored and starts at the beginning again.
 */
class SetupModel internal constructor(
    private val repo: FamilyRepository,
    private val platform: PlatformServices,
    /** Closes whatever lies over the tabs (settings, kitchen, contacts) when the setup starts. */
    private val onStart: () -> Unit,
) {
    /** False where the platform cannot pair phones yet (iOS for now): the pairing step is left out. */
    var canPair: Boolean = false

    private val can = Available(platform)

    private val _step = MutableStateFlow(steps.first())
    val step: StateFlow<SetupStep> = _step.asStateFlow()

    val open: Boolean get() = repo.current.settings.setupOpen

    /** The steps this phone shows, in order. */
    val steps: List<SetupStep>
        get() = SetupStep.entries.filter {
            when (it) {
                SetupStep.CAPTURE -> can.captureActions.size > 1
                SetupStep.PAIR -> canPair
                SetupStep.REMINDERS -> can.reminders
                SetupStep.BACKUP -> can.backup
                SetupStep.PEOPLE, SetupStep.SHOPPING -> true
            }
        }

    fun start() {
        onStart()
        _step.value = steps.first()
        repo.setSetupOpen(true)
    }

    /** "Weiter"; after the last step the setup is done. */
    fun next() {
        val all = steps
        val i = all.indexOf(_step.value)
        if (i < 0 || i == all.lastIndex) finish() else _step.value = all[i + 1]
    }

    /** "Zurück" and system back: the previous step, on the first one the setup closes. False when closed. */
    fun back(): Boolean {
        if (!open) return false
        val all = steps
        val i = all.indexOf(_step.value)
        if (i <= 0) finish() else _step.value = all[i - 1]
        return true
    }

    /** "Später" or "Fertig". Nothing is lost: every choice was saved the moment it was made. */
    fun finish() {
        repo.setSetupOpen(false)
        _step.value = steps.first()
    }

    /**
     * Reminders on or off. Switching them on here asks for the notification permission at once:
     * the person just read why reminders matter (instead of a bare prompt at the first start).
     */
    fun setReminders(on: Boolean) {
        repo.setRemindersOn(on)
        if (on && !repo.current.settings.notificationsAsked) {
            repo.recordNotificationsAsked()
            platform.requestNotificationPermission()
        }
    }
}
