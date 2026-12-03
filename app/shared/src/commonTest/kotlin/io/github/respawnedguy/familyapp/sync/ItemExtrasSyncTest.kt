package io.github.respawnedguy.familyapp.sync

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.InMemoryTextStore
import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.ExtraViews
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.domain.Source
import io.github.respawnedguy.familyapp.domain.VoiceClip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Task additions between phones (03.12.2026): merged per record, so an addition on one phone and a
 * change of the task on the other both survive, and files travel by name like capture photos.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ItemExtrasSyncTest {
    private val day = LocalDate(2026, 12, 3)

    private fun TestScope.device(name: String): Pair<FamilyRepository, () -> Unit> {
        var ms = 1_000_000L
        var ids = 0
        val repo = FamilyRepository(
            InMemoryTextStore(), backgroundScope, UnconfinedTestDispatcher(testScheduler), { ms }, { day }, { "$name-${ids++}" },
        )
        return repo to { ms += 1_000 }
    }

    private fun path(name: String) = "/local/$name"

    private fun meet(a: FamilyRepository, b: FamilyRepository) {
        val forB = SyncMerge.newerThan(a.current, SyncMerge.digest(b.current))
        val forA = SyncMerge.newerThan(b.current, SyncMerge.digest(a.current))
        b.applySync(forB, ::path)
        a.applySync(forA, ::path)
    }

    private fun TestScope.pair(): Triple<FamilyRepository, FamilyRepository, Pair<() -> Unit, () -> Unit>> {
        val (a, tickA) = device("a")
        val (b, tickB) = device("b")
        a.createFamily("Nils")
        b.joinFamily(SyncMerge.newerThan(a.current, emptyMap()), null, ::path)
        return Triple(a, b, tickA to tickB)
    }

    @Test
    fun photoOnOnePhoneAndDoneOnTheOtherBothSurvive() = runTest {
        val (a, b, ticks) = pair()
        val item = a.capture("Kaputte Lampe", Source.TEXT)
        meet(a, b)
        ticks.first()
        a.extraStore.addPhoto(item.id, "/phone-a/photos/lampe.jpg")
        ticks.second(); ticks.second()
        b.complete(item.id)
        meet(a, b)
        listOf(a, b).forEach { phone ->
            assertEquals(ItemStatus.DONE, phone.current.items.single().status)
            assertEquals(1, ExtraViews.of(phone.current, item.id).count { it.kind == ExtraKind.PHOTO })
        }
        // The other phone points to its own copy of the file, found by the same random name.
        assertEquals("/local/lampe.jpg", ExtraViews.of(b.current, item.id).single().filePath)
        assertEquals(setOf("lampe.jpg"), SyncMerge.photoNames(b.current))
    }

    @Test
    fun notesWrittenOnBothPhonesEndAsOneNote() = runTest {
        val (a, b, ticks) = pair()
        val item = a.capture("Elternabend", Source.TEXT)
        meet(a, b)
        a.extraStore.setNote(item.id, "Raum 12")
        ticks.second()
        b.extraStore.setNote(item.id, "Raum 14, nicht 12")
        meet(a, b)
        assertEquals(a.current.extras, b.current.extras)
        assertEquals("Raum 14, nicht 12", ExtraViews.note(a.current, item.id)?.text, "newest wins, no second note")
    }

    @Test
    fun zu6_deletedTaskTakesItsAdditionsAlongOnEveryPhone() = runTest {
        val (a, b, ticks) = pair()
        val item = a.capture("Arzttermin", Source.TEXT)
        a.extraStore.setNote(item.id, "Impfpass mitnehmen")
        a.extraStore.addVoice(item.id, VoiceClip("/phone-a/photos/v.m4a", 5_000))
        meet(a, b)
        assertEquals(setOf("v.m4a"), SyncMerge.photoNames(b.current))
        ticks.second()
        b.delete(item.id)
        meet(a, b)
        assertTrue(a.current.items.isEmpty())
        assertTrue(a.current.extras.all { it.deleted && it.text.isEmpty() && it.filePath == null })
        assertTrue(SyncMerge.photoNames(a.current).isEmpty(), "no phone asks for the recording any more")
    }

    @Test
    fun zu6_additionMadeOfflineOnADeletedTaskIsEmptiedToo() = runTest {
        val (a, b, ticks) = pair()
        val item = a.capture("Arzttermin", Source.TEXT)
        meet(a, b)
        ticks.first()
        a.delete(item.id)
        // Phone b has not heard of the deletion yet and adds a photo and a note.
        ticks.second(); ticks.second()
        b.extraStore.addPhoto(item.id, "/phone-b/photos/rezept.jpg")
        b.extraStore.setNote(item.id, "Versichertenkarte")
        meet(a, b)
        listOf(a, b).forEach { phone ->
            assertTrue(phone.current.items.isEmpty())
            assertTrue(phone.current.extras.all { it.deleted && it.text.isEmpty() && it.filePath == null })
            assertTrue(SyncMerge.photoNames(phone.current).isEmpty())
        }
    }

    @Test
    fun aJoiningPhoneBringsItsAdditionsAlong() = runTest {
        val (a, _) = device("a")
        val (c, _) = device("c")
        a.createFamily("Nils")
        c.createFamily("Lisa")
        val own = c.capture("Geschenk kaufen", Source.TEXT)
        c.extraStore.addLink(own.id, "https://shop.example.de/lego")
        c.joinFamily(SyncMerge.newerThan(a.current, emptyMap()), selfMemberId = null, photoPath = ::path)
        val link = ExtraViews.of(c.current, own.id).single()
        assertEquals("https://shop.example.de/lego", link.text)
        meet(a, c)
        assertEquals(link.text, ExtraViews.of(a.current, own.id).single().text)
    }

    @Test
    fun olderAppsSkipAdditionsAndNewerAppsReadOldData() = runTest {
        val (a, b, _) = pair()
        val item = a.capture("Klassenfahrt", Source.TEXT)
        a.extraStore.setNote(item.id, "Taschengeld 20 Euro")
        val records = SyncMerge.newerThan(a.current, SyncMerge.digest(b.current))
        val json = syncJson.encodeToString(SyncRecords.serializer(), records)
        // An app from before additions knows only the fields without "extras" and ignores unknown keys.
        val old = Json.parseToJsonElement(json).jsonObject
        assertTrue("extras" in old)
        val withoutExtras = JsonObject(old - "extras")
        val read = syncJson.decodeFromString(SyncRecords.serializer(), withoutExtras.toString())
        assertTrue(read.extras.isEmpty())
        assertEquals(records.items, read.items, "the task itself is unchanged: an old phone cannot erase the note")
    }
}
