package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.InMemoryTextStore
import io.github.respawnedguy.familyapp.sync.SyncRecords
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class SetupPlatform : PlatformServices {
    var notificationRequests = 0
    override val speech: SpeechInput? = null
    override fun elapsedMs() = 0L
    override fun reducedMotion() = false
    override fun takePhoto(onResult: (PhotoResult) -> Unit) = onResult(PhotoResult.Cancelled)
    override fun pickBackupFolder(onResult: (String?) -> Unit) = onResult(null)
    override fun writeBackup(folder: String, backup: BackupContent): String? = null
    override fun readBackup(folder: String, code: String?): RestoreRead = RestoreRead.Failed("leer")
    override fun newRecoveryCode() = "ABCD-EFGH-JKMN-PQRS-TVWX"
    override fun requestNotificationPermission() { notificationRequests++ }
    override fun describeFolder(folder: String) = folder
}

/** First-start setup (Ersteinrichtung) and the settings pages behind the start page. */
@OptIn(ExperimentalCoroutinesApi::class)
class SetupModelTest {
    private val day = LocalDate(2026, 12, 5)
    private var ids = 0
    private val platform = SetupPlatform()

    private fun TestScope.repo() = FamilyRepository(
        InMemoryTextStore(), backgroundScope, UnconfinedTestDispatcher(testScheduler),
        { testScheduler.currentTime }, { day }, { "id${ids++}" },
    )

    private fun TestScope.model(repo: FamilyRepository = repo()) =
        AppModel(repo, platform, backgroundScope, { day }, UnconfinedTestDispatcher(testScheduler))

    @Test
    fun newFamilyStartsTheSetupAndOlderPhonesDoNot() = runTest {
        val fresh = model()
        fresh.beginFamily("Nils")
        assertTrue(fresh.repo.current.settings.setupOpen)
        assertEquals(SetupStep.CAPTURE, fresh.setup.step.value)

        // A phone that had the app before the setup existed decodes setupOpen = false.
        val older = model()
        older.createFamily("Nils")
        assertFalse(older.repo.current.settings.setupOpen)
    }

    @Test
    fun aFreshPhoneThatJoinsGetsTheSetupButOneWithItsOwnFamilyDoesNot() = runTest {
        val fresh = repo()
        fresh.joinFamily(SyncRecords(), selfMemberId = null) { it }
        assertTrue(fresh.current.settings.setupOpen)

        val used = repo()
        used.createFamily("Lisa")
        used.joinFamily(SyncRecords(), selfMemberId = null) { it }
        assertFalse(used.current.settings.setupOpen)
    }

    @Test
    fun stepsWalkForwardAndBackAndPairingOnlyWhereItWorks() = runTest {
        val m = model().apply { beginFamily("Nils") }
        assertEquals(SetupStep.entries - SetupStep.PAIR, m.setup.steps, "no pairing without a sync platform")
        m.setup.canPair = true
        assertEquals(SetupStep.entries, m.setup.steps)
        m.setup.next()
        m.setup.next()
        assertEquals(SetupStep.PAIR, m.setup.step.value)
        assertTrue(m.handleBack(), "system back goes one step back")
        assertEquals(SetupStep.PEOPLE, m.setup.step.value)
        repeat(SetupStep.entries.size - 2) { m.setup.next() }
        assertEquals(SetupStep.BACKUP, m.setup.step.value)
        m.setup.next()
        assertFalse(m.repo.current.settings.setupOpen, "Fertig after the last step")
        assertFalse(m.setup.back(), "closed: back is not used up")
    }

    @Test
    fun laterEndsAtOnceAndSettingsStartItAgain() = runTest {
        val m = model().apply { beginFamily("Nils") }
        m.setup.next()
        m.setup.finish()
        assertFalse(m.repo.current.settings.setupOpen)

        m.openSettings()
        m.setup.start()
        assertTrue(m.repo.current.settings.setupOpen)
        assertFalse(m.settingsOpen.value, "the setup covers settings, they close")
        assertEquals(SetupStep.CAPTURE, m.setup.step.value, "starts again at the first step")
        assertTrue(m.handleBack(), "back on the first step closes the setup")
        assertFalse(m.repo.current.settings.setupOpen)
    }

    @Test
    fun remindersStepAsksForThePermissionOnceWhenSwitchedOn() = runTest {
        val m = model().apply { beginFamily("Nils") }
        m.setup.setReminders(false)
        assertEquals(0, platform.notificationRequests)
        m.setup.setReminders(true)
        m.setup.setReminders(false)
        m.setup.setReminders(true)
        assertEquals(1, platform.notificationRequests)
        assertTrue(m.repo.current.settings.remindersOn)
    }

    @Test
    fun settingsPagesOpenDirectlyAndBackLeadsToTheStartPage() = runTest {
        val m = model().apply { createFamily("Nils") }
        m.openSettings(SettingsPage.SHOPPING)
        assertEquals(SettingsPage.SHOPPING, m.settingsPage.value)
        assertTrue(m.handleBack())
        assertNull(m.settingsPage.value)
        assertTrue(m.settingsOpen.value, "first back shows the start page")
        assertTrue(m.handleBack())
        assertFalse(m.settingsOpen.value)
        m.openSettings(SettingsPage.BACKUP)
        m.select(Tab.FAMILY)
        m.openSettings()
        assertNull(m.settingsPage.value, "a tab in between: settings open on the start page again")
    }
}
