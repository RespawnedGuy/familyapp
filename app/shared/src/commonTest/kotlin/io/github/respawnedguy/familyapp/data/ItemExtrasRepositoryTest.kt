package io.github.respawnedguy.familyapp.data

import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.ExtraLimits
import io.github.respawnedguy.familyapp.domain.ExtraViews
import io.github.respawnedguy.familyapp.domain.ItemExtra
import io.github.respawnedguy.familyapp.domain.Source
import io.github.respawnedguy.familyapp.domain.Views
import io.github.respawnedguy.familyapp.domain.VoiceClip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Notes, places, photos, voice recordings and links of tasks, 03.12.2026. Invented content only. */
@OptIn(ExperimentalCoroutinesApi::class)
class ItemExtrasRepositoryTest {
    private val day = LocalDate(2026, 12, 3)
    private var ms = 1_000_000L

    private fun TestScope.repo(): FamilyRepository {
        var ids = 0
        return FamilyRepository(
            InMemoryTextStore(), backgroundScope, UnconfinedTestDispatcher(testScheduler), { ms++ }, { day }, { "id${ids++}" },
        ).apply { createFamily("Nils") }
    }

    private fun ExtraResult.undo(): Undo = assertIs<ExtraResult.Done>(this).undo

    @Test
    fun noteIsOneRecordPerTaskAndUndoBringsTheOldTextBack() = runTest {
        val r = repo()
        val item = r.capture("Elternabend", Source.TEXT)
        r.extraStore.setNote(item.id, "Turnbeutel mitgeben")
        val second = r.extraStore.setNote(item.id, "Turnbeutel und Hausschuhe").undo()
        val notes = r.current.extras.filter { it.kind == ExtraKind.NOTE }
        assertEquals(1, notes.size)
        assertEquals(ItemExtra.noteId(item.id), notes.single().id)
        assertEquals(r.current.selfId, notes.single().createdBy)
        r.undo(second)
        assertEquals("Turnbeutel mitgeben", ExtraViews.note(r.current, item.id)?.text)
    }

    @Test
    fun unchangedNoteGetsNoNewStampAndEmptyRemovesIt() = runTest {
        val r = repo()
        val item = r.capture("Elternabend", Source.TEXT)
        r.extraStore.setNote(item.id, "Raum 12")
        val stamp = r.current.extras.single().stamp
        r.extraStore.setNote(item.id, "Raum 12  ")
        assertEquals(stamp, r.current.extras.single().stamp, "same text after cleaning: nothing to sync")
        r.extraStore.setNote(item.id, "")
        assertNull(ExtraViews.note(r.current, item.id))
        assertTrue(r.current.extras.single().deleted)
        // No note at all and an empty text: no record is created.
        val other = r.capture("Zahnarzt", Source.TEXT)
        r.extraStore.setNote(other.id, "   ")
        assertTrue(r.current.extras.none { it.itemId == other.id })
    }

    @Test
    fun placeIsEitherAddressOrGps() = runTest {
        val r = repo()
        val item = r.capture("Fahrrad abholen", Source.TEXT)
        r.extraStore.setGps(item.id, 51.0504, 13.7373, 12)
        val gps = ExtraViews.place(r.current, item.id)!!
        assertTrue(gps.hasGps)
        assertEquals(12, gps.accuracyM)
        r.extraStore.setAddress(item.id, "Fahrradladen, Hauptstraße 3")
        val typed = ExtraViews.place(r.current, item.id)!!
        assertEquals("Fahrradladen, Hauptstraße 3", typed.text)
        assertNull(typed.lat)
        assertEquals(1, r.current.extras.size, "one place record per task")
        assertIs<ExtraResult.Refused>(r.extraStore.setGps(item.id, 0.0, 0.0, null))
    }

    @Test
    fun linksAreCheckedDeduplicatedAndLimited() = runTest {
        val r = repo()
        val item = r.capture("Klassenfahrt", Source.TEXT)
        assertIs<ExtraResult.Done>(r.extraStore.addLink(item.id, "www.schule.de/fahrt"))
        r.extraStore.addLink(item.id, "https://www.schule.de/fahrt")
        assertEquals(1, ExtraViews.of(r.current, item.id).size, "the same link twice is one link")
        assertEquals(ExtraRefusal.INVALID, assertIs<ExtraResult.Refused>(r.extraStore.addLink(item.id, "javascript:x")).why)
        repeat(ExtraLimits.MAX_LINKS - 1) { r.extraStore.addLink(item.id, "https://schule.de/$it") }
        assertEquals(ExtraRefusal.FULL, assertIs<ExtraResult.Refused>(r.extraStore.addLink(item.id, "https://schule.de/x")).why)
    }

    @Test
    fun photosAndVoiceCountAsFilesOfTheFamily() = runTest {
        val r = repo()
        val item = r.capture("Rechnung zahlen", Source.TEXT)
        r.extraStore.addPhoto(item.id, "/p/aaa.jpg")
        r.extraStore.addVoice(item.id, VoiceClip("/p/bbb.m4a", 4_200))
        assertEquals(setOf("aaa.jpg", "bbb.m4a"), usedPhotoNames(r.current))
        // Too short is a slip of the finger.
        assertIs<ExtraResult.Refused>(r.extraStore.addVoice(item.id, VoiceClip("/p/ccc.m4a", 200)))
        // Removed: the file is no longer the family's and goes with the next cleanup.
        r.extraStore.remove(ExtraViews.of(r.current, item.id).first { it.kind == ExtraKind.PHOTO }.id)
        assertEquals(setOf("bbb.m4a"), usedPhotoNames(r.current))
        val orphans = PhotoCleanup.orphans(
            listOf(StoredPhoto("/p/aaa.jpg", 0), StoredPhoto("/p/bbb.m4a", 0)),
            r.current,
            nowMs = PhotoCleanup.MIN_AGE_MS * 2,
        )
        assertEquals(listOf("/p/aaa.jpg"), orphans)
    }

    @Test
    fun zu6_deletingATaskEmptiesItsAdditionsAndUndoBringsThemBack() = runTest {
        val r = repo()
        val item = r.capture("Arzttermin", Source.TEXT)
        r.extraStore.setNote(item.id, "Impfpass mitnehmen")
        r.extraStore.setAddress(item.id, "Praxis am Markt")
        r.extraStore.addPhoto(item.id, "/p/ueberweisung.jpg")
        val undo = r.delete(item.id)
        assertTrue(r.current.extras.all { it.deleted && it.text.isEmpty() && it.filePath == null }, "deleted means gone")
        assertTrue(usedPhotoNames(r.current).isEmpty())
        r.undo(undo)
        assertEquals("Impfpass mitnehmen", ExtraViews.note(r.current, item.id)?.text)
        assertEquals("Praxis am Markt", ExtraViews.place(r.current, item.id)?.text)
        assertEquals(setOf("ueberweisung.jpg"), usedPhotoNames(r.current))
    }

    @Test
    fun undoOfAnAddRemovesItAgain() = runTest {
        val r = repo()
        val item = r.capture("Geschenk kaufen", Source.TEXT)
        val undo = r.extraStore.addLink(item.id, "https://shop.example.de/lego").undo()
        r.undo(undo)
        assertTrue(ExtraViews.of(r.current, item.id).isEmpty())
        assertTrue(r.current.extras.single().deleted, "stays as a removal marker for sync")
    }

    @Test
    fun nothingIsAddedToATaskThatIsGone() = runTest {
        val r = repo()
        assertEquals(ExtraRefusal.NO_TASK, assertIs<ExtraResult.Refused>(r.extraStore.setNote("nope", "x")).why)
        assertEquals(ExtraRefusal.NO_TASK, assertIs<ExtraResult.Refused>(r.extraStore.addPhoto("nope", "/p/a.jpg")).why)
    }

    @Test
    fun searchFindsNoteAddressAndLink() = runTest {
        val r = repo()
        val item = r.capture("Elternabend", Source.TEXT)
        r.capture("Zahnarzt", Source.TEXT)
        r.extraStore.setNote(item.id, "Turnbeutel mitgeben")
        r.extraStore.setAddress(item.id, "Aula der Grundschule")
        assertEquals(listOf(item.id), Views.search(r.current, "turnbeutel").map { it.id })
        assertEquals(listOf(item.id), Views.search(r.current, "aula elternabend").map { it.id })
        r.extraStore.setNote(item.id, "")
        assertTrue(Views.search(r.current, "turnbeutel").isEmpty(), "a removed note is not found any more")
    }

    @Test
    fun backupRestorePointsFilesToWhereTheyWereUnpacked() = runTest {
        val r = repo()
        val item = r.capture("Rechnung", Source.TEXT)
        r.extraStore.addVoice(item.id, VoiceClip("/old/phone/v1.m4a", 3_000))
        val backup = r.exportBackup()
        val other = repo()
        other.restoreBackup(backup, mapOf("v1.m4a" to "/new/phone/v1.m4a"))
        assertEquals("/new/phone/v1.m4a", other.current.extras.single().filePath)
    }
}
