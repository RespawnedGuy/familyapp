package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PersonTilesTest {
    private val friday = LocalDate(2026, 11, 20)
    private val s = Stamp(0, 0, "d")
    private val nils = Member("n", "Nils", 0, MemberKind.ADULT, true, s)
    private val lisa = Member("l", "Lisa", 1, MemberKind.ADULT, false, s)
    private val mia = Member("m", "Mia", 2, MemberKind.CHILD, false, s)

    private fun task(
        id: String,
        assignee: String?,
        due: LocalDate? = null,
        concerns: String? = null,
        status: ItemStatus = ItemStatus.OPEN,
    ) =
        Item(id, id, Source.TEXT, 0, "n", status = status, assignee = assignee, concerns = concerns, due = due, stamp = s)

    @Test
    fun adultsCountWhatTheyLookAfterChildrenWhatConcernsThem() {
        val data = FamilyData(
            deviceId = "d", selfId = "n", members = listOf(nils, lisa, mia),
            items = listOf(
                task("a", "n", due = friday.minusDays(1)),
                task("b", "n", concerns = "m"),
                task("c", "l", due = friday),
                task("d", null, concerns = "m", status = ItemStatus.INBOX),
                task("e", "l", status = ItemStatus.DONE),
                task("f", "n").copy(kind = ItemKind.EVENT),
            ),
        )
        val tiles = PersonTiles.of(data, friday).associateBy { it.member.id }
        assertEquals(PersonTile(nils, open = 2, overdue = 1, concerns = false), tiles["n"])
        assertEquals(PersonTile(lisa, open = 1, overdue = 0, concerns = false), tiles["l"])
        // The inbox item still waits for a decision, so only the confirmed one concerns Mia.
        assertEquals(PersonTile(mia, open = 1, overdue = 0, concerns = true), tiles["m"])
    }

    @Test
    fun aFamilyOfOneGetsNoTiles() {
        val data = FamilyData(deviceId = "d", selfId = "n", members = listOf(nils), items = listOf(task("a", "n")))
        assertTrue(PersonTiles.of(data, friday).isEmpty())
    }

    private fun LocalDate.minusDays(n: Int) = LocalDate.fromEpochDays(toEpochDays() - n)
}
