package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.InMemoryTextStore
import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.ExtraLimits
import io.github.respawnedguy.familyapp.domain.ExtraViews
import io.github.respawnedguy.familyapp.domain.Source
import io.github.respawnedguy.familyapp.domain.VoiceClip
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

/** Records what would happen on the phone; each answer is set by the test. */
private class ExtrasPlatform : PlatformServices {
    var photo: PhotoResult = PhotoResult.Taken("/p/shrunk.jpg")
    var location: LocationResult = LocationResult.Found(51.0504, 13.7373, 15)
    var photoAsks = 0
    var locationAsks = 0
    val opened = mutableListOf<String>()

    override val canAttachPhotos = true
    override fun attachPhoto(itemId: String, fromCamera: Boolean, onResult: (PhotoResult) -> Unit) {
        photoAsks++
        onResult(photo)
    }

    override val canLocate = true
    override fun currentLocation(onResult: (LocationResult) -> Unit) {
        locationAsks++
        onResult(location)
    }

    override fun showCoordinates(lat: Double, lon: Double, label: String): Boolean {
        opened += "geo:$lat,$lon"
        return true
    }

    override fun openWebLink(url: String): Boolean {
        opened += url
        return true
    }

    val recorder = FakeRecorder()
    override val voiceRecorder: VoiceRecorder = recorder
    val player = FakePlayer()
    override val voicePlayer: VoicePlayer = player

    override val speech: SpeechInput? = null
    override fun elapsedMs() = 0L
    override fun reducedMotion() = false
    override fun takePhoto(onResult: (PhotoResult) -> Unit) = onResult(PhotoResult.Cancelled)
    override fun pickBackupFolder(onResult: (String?) -> Unit) = onResult(null)
    override fun writeBackup(folder: String, backup: BackupContent): String? = null
    override fun readBackup(folder: String, code: String?): RestoreRead = RestoreRead.Failed("leer")
    override fun newRecoveryCode() = "ABCD-EFGH-JKMN-PQRS-TVWX"
    override fun requestNotificationPermission() = Unit
    override fun describeFolder(folder: String) = folder
}

private class FakeRecorder : VoiceRecorder {
    var listener: RecordingListener? = null
    var clip: VoiceClip? = VoiceClip("/p/voice.m4a", 4_000)
    var cancelled = false
    override fun start(listener: RecordingListener) {
        this.listener = listener
    }
    override fun stop(): VoiceClip? = clip.also { listener = null }
    override fun cancel() {
        cancelled = true
        listener = null
    }
}

private class FakePlayer : VoicePlayer {
    var playing: String? = null
    var onEnd: (() -> Unit)? = null
    var fileThere = true
    override fun play(path: String, onEnd: () -> Unit): Boolean {
        if (!fileThere) return false
        playing = path
        this.onEnd = onEnd
        return true
    }
    override fun stop() {
        playing = null
    }
}

/** Task additions without UI (03.12.2026): buttons, feedback with undo, permissions only on tap. */
@OptIn(ExperimentalCoroutinesApi::class)
class ItemExtrasModelTest {
    private val day = LocalDate(2026, 12, 3)
    private var ids = 0

    private fun TestScope.model(platform: ExtrasPlatform = ExtrasPlatform()): AppModel {
        val repo = FamilyRepository(
            InMemoryTextStore(), backgroundScope, UnconfinedTestDispatcher(testScheduler),
            { testScheduler.currentTime }, { day }, { "id${ids++}" },
        )
        return AppModel(repo, platform, backgroundScope, { day }, UnconfinedTestDispatcher(testScheduler))
            .apply { createFamily("Nils") }
    }

    private fun message(m: AppModel) = m.feedback.value?.message

    @Test
    fun capturingAsksForNothingNew() = runTest {
        val platform = ExtrasPlatform()
        val m = model(platform)
        m.saveText("Elternabend Dienstag")
        assertEquals(0, platform.photoAsks)
        assertEquals(0, platform.locationAsks)
        assertNull(platform.recorder.listener)
        assertTrue(m.repo.current.extras.isEmpty(), "schnell rein: capture stays exactly as it was")
    }

    @Test
    fun photoIsAddedWithUndo() = runTest {
        val platform = ExtrasPlatform()
        val m = model(platform)
        val item = m.repo.capture("Rechnung", Source.TEXT)
        m.extras.attachPhoto(item.id, fromCamera = true)
        assertEquals("Foto hinzugefügt.", message(m))
        assertNull(m.extras.busy.value)
        assertEquals("/p/shrunk.jpg", ExtraViews.of(m.repo.current, item.id).single().filePath)
        m.undo(m.feedback.value!!)
        assertTrue(ExtraViews.of(m.repo.current, item.id).isEmpty())
    }

    @Test
    fun cameraProblemIsSaidAndNothingIsStored() = runTest {
        val platform = ExtrasPlatform().apply { photo = PhotoResult.Problem("Ohne Kamera-Erlaubnis gibt es kein Foto.") }
        val m = model(platform)
        val item = m.repo.capture("Rechnung", Source.TEXT)
        m.extras.attachPhoto(item.id, fromCamera = true)
        assertEquals("Ohne Kamera-Erlaubnis gibt es kein Foto.", message(m))
        assertTrue(m.repo.current.extras.isEmpty())
    }

    @Test
    fun zu5_fullTaskDoesNotEvenOpenTheCamera() = runTest {
        val platform = ExtrasPlatform()
        val m = model(platform)
        val item = m.repo.capture("Umzug", Source.TEXT)
        repeat(ExtraLimits.MAX_PHOTOS) { m.repo.extraStore.addPhoto(item.id, "/p/$it.jpg") }
        m.extras.attachPhoto(item.id, fromCamera = false)
        assertEquals(0, platform.photoAsks)
        assertEquals("Höchstens ${ExtraLimits.MAX_PHOTOS} Fotos pro Aufgabe.", message(m))
    }

    @Test
    fun zu4_locationOnlyOnTheTapAndProblemsAreSaid() = runTest {
        val platform = ExtrasPlatform()
        val m = model(platform)
        val item = m.repo.capture("Fahrrad abholen", Source.TEXT)
        assertEquals(0, platform.locationAsks)
        m.extras.locate(item.id)
        assertEquals(1, platform.locationAsks)
        assertEquals("Standort gespeichert.", message(m))
        assertEquals(15, ExtraViews.place(m.repo.current, item.id)?.accuracyM)
        assertTrue(m.extras.showCoordinates(51.0504, 13.7373))
        assertEquals(listOf("geo:51.0504,13.7373"), platform.opened)

        platform.location = LocationResult.Problem("Der Standort ist am Handy ausgeschaltet.")
        m.extras.locate(item.id)
        assertEquals("Der Standort ist am Handy ausgeschaltet.", message(m))
        assertTrue(ExtraViews.place(m.repo.current, item.id)!!.hasGps, "the earlier place stays")
    }

    @Test
    fun recordingIsAddedOnStopAndCancelThrowsItAway() = runTest {
        val platform = ExtrasPlatform()
        val m = model(platform)
        val item = m.repo.capture("Oma anrufen", Source.TEXT)
        m.extras.voice.startRecording(item.id)
        assertEquals(item.id, m.extras.voice.recording.value?.itemId)
        assertFalse(m.extras.voice.recording.value!!.started)
        platform.recorder.listener!!.onStarted()
        assertTrue(m.extras.voice.recording.value!!.started)
        m.extras.voice.stopRecording()
        assertNull(m.extras.voice.recording.value)
        assertEquals("Sprachnotiz hinzugefügt.", message(m))
        assertEquals(4_000, ExtraViews.of(m.repo.current, item.id).single().durationMs)

        m.extras.voice.startRecording(item.id)
        m.extras.voice.cancelRecording()
        assertTrue(platform.recorder.cancelled)
        assertEquals(1, ExtraViews.of(m.repo.current, item.id).size)
    }

    @Test
    fun recordingThatStopsByItselfIsKeptAndProblemsAreSaid() = runTest {
        val platform = ExtrasPlatform()
        val m = model(platform)
        val item = m.repo.capture("Oma anrufen", Source.TEXT)
        m.extras.voice.startRecording(item.id)
        platform.recorder.listener!!.onFinished(VoiceClip("/p/long.m4a", ExtraLimits.MAX_VOICE_MS))
        assertNull(m.extras.voice.recording.value)
        assertEquals("/p/long.m4a", ExtraViews.of(m.repo.current, item.id).single().filePath)

        m.extras.voice.startRecording(item.id)
        platform.recorder.listener!!.onProblem("Ohne Mikrofon-Erlaubnis gibt es keine Sprachnotiz.")
        assertNull(m.extras.voice.recording.value)
        assertEquals("Ohne Mikrofon-Erlaubnis gibt es keine Sprachnotiz.", message(m))

        platform.recorder.clip = null
        m.extras.voice.startRecording(item.id)
        m.extras.voice.stopRecording()
        assertEquals("Nichts aufgenommen.", message(m))
        assertEquals(1, ExtraViews.of(m.repo.current, item.id).size)
    }

    @Test
    fun playbackTogglesAndAMissingFileIsExplained() = runTest {
        val platform = ExtrasPlatform()
        val m = model(platform)
        val item = m.repo.capture("Oma anrufen", Source.TEXT)
        m.repo.extraStore.addVoice(item.id, VoiceClip("/p/v.m4a", 2_000))
        val voice = ExtraViews.of(m.repo.current, item.id).single()
        m.extras.voice.play(voice)
        assertEquals(voice.id, m.extras.voice.playing.value)
        assertEquals("/p/v.m4a", platform.player.playing)
        platform.player.onEnd!!()
        assertNull(m.extras.voice.playing.value)
        m.extras.voice.play(voice)
        m.extras.voice.play(voice)
        assertNull(m.extras.voice.playing.value, "second tap stops")
        platform.player.fileThere = false
        m.extras.voice.play(voice)
        assertNull(m.extras.voice.playing.value)
        assertTrue(message(m)!!.contains("nächsten Abgleich"))
    }

    @Test
    fun zu3_linkFieldStaysOpenForSomethingThatIsNoLink() = runTest {
        val platform = ExtrasPlatform()
        val m = model(platform)
        val item = m.repo.capture("Klassenfahrt", Source.TEXT)
        assertFalse(m.extras.addLink(item.id, "javascript:alert(1)"))
        assertTrue(message(m)!!.startsWith("Das ist kein Weblink"))
        assertTrue(m.extras.addLink(item.id, "schule.de/fahrt"))
        val link = ExtraViews.of(m.repo.current, item.id).single()
        assertEquals(ExtraKind.LINK, link.kind)
        assertTrue(m.extras.openLink(link.text))
        assertEquals(listOf("https://schule.de/fahrt"), platform.opened)
    }

    @Test
    fun removingShowsUndo() = runTest {
        val m = model()
        val item = m.repo.capture("Klassenfahrt", Source.TEXT)
        m.repo.extraStore.addLink(item.id, "https://schule.de")
        m.extras.remove(ExtraViews.of(m.repo.current, item.id).single())
        assertEquals("Link entfernt.", message(m))
        m.undo(m.feedback.value!!)
        assertEquals(1, ExtraViews.of(m.repo.current, item.id).size)
    }
}
