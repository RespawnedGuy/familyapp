package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Nils, 04.12.2026: Heute leaves out what is not needed; an empty day is one calm line. */
class TodayContentTest {
    private val friday = LocalDate(2026, 11, 20)
    private val s = Stamp(0, 0, "d")
    private val nils = Member("n", "Nils", 0, MemberKind.ADULT, true, s)
    private val lisa = Member("l", "Lisa", 1, MemberKind.ADULT, false, s)
    private val mia = Member("m", "Mia", 2, MemberKind.CHILD, false, s)
    private val planner = ReminderPlanner()

    private fun item(id: String, status: ItemStatus, assignee: String? = null, due: LocalDate? = null) =
        Item(id, id, Source.TEXT, 0, "n", status = status, assignee = assignee, due = due, dueDecided = due != null, stamp = s)

    private fun data(vararg items: Item) =
        FamilyData(deviceId = "d", selfId = "n", members = listOf(nils, lisa, mia), items = items.toList())

    private fun of(d: FamilyData, paired: Boolean = true) = TodayContent.of(d, friday, planner, paired)

    @Test
    fun aFamilyWithNothingOpenIsEmpty() {
        val c = of(data(item("old", ItemStatus.DONE, "n").copy(doneOn = friday)))
        assertTrue(c.isEmpty)
        assertTrue(c.tiles.isEmpty(), "nobody carries anything, so no tile")
        // Done work still shows under the calm line, but it does not fill the screen by itself.
        assertEquals(1, c.doneThisWeek)
    }

    @Test
    fun anInboxEntryAloneFillsTheScreen() {
        val c = of(data(item("new", ItemStatus.INBOX)))
        assertFalse(c.isEmpty)
        assertEquals(listOf("new"), c.inbox.map { it.id })
        assertTrue(c.everyone.isEmpty() && c.mine.isEmpty() && c.urgent.isEmpty() && c.nextDays.isEmpty())
    }

    @Test
    fun onlyPeopleWhoCarrySomethingGetATile() {
        val c = of(data(item("a", ItemStatus.OPEN, "l")))
        assertEquals(listOf("l"), c.tiles.map { it.member.id })
        assertFalse(c.isEmpty)
    }

    @Test
    fun urgentEntriesAreNotRepeatedUnderTheOwnTasks() {
        val c = of(data(item("due", ItemStatus.OPEN, "n", due = friday), item("later", ItemStatus.OPEN, "n")))
        assertEquals(listOf("due"), c.urgent.map { it.itemId })
        assertEquals(listOf("later"), c.mine.map { it.id })
    }

    @Test
    fun appointmentsOfTheNextDaysCountAndEmptyDaysAreLeftOut() {
        val monday = LocalDate(2026, 11, 23)
        val swim = item("swim", ItemStatus.OPEN, "n", due = monday).copy(kind = ItemKind.EVENT, time = LocalTime(16, 0))
        val c = of(data(swim))
        assertEquals(listOf(monday), c.nextDays.map { it.date })
        assertFalse(c.isEmpty)
    }

    @Test
    fun theLocalOnlyHintAloneFillsTheScreen() {
        val many = (1..Views.LOCAL_ONLY_MIN_ITEMS).map { item("d$it", ItemStatus.DONE, "n") }
        val c = of(data(*many.toTypedArray()), paired = false)
        assertTrue(c.localOnlyHint)
        assertFalse(c.isEmpty)
    }
}
