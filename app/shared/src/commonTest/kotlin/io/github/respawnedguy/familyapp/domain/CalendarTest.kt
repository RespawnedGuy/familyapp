package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Rules of docs/gestaltung/termine-aufgaben: Demnächst as list or tiles, Heute as one view. */
class CalendarTest {
    private val monday = LocalDate(2026, 11, 30)
    private val s = Stamp(0, 0, "d")
    private val nils = Member("n", "Nils", 0, MemberKind.ADULT, true, s)
    private val lisa = Member("l", "Lisa", 1, MemberKind.ADULT, false, s)
    private val mia = Member("m", "Mia", 2, MemberKind.CHILD, false, s)
    private val ben = Member("b", "Ben", 3, MemberKind.CHILD, false, s)

    private fun event(id: String, due: LocalDate, time: LocalTime? = null, people: List<String> = emptyList(), created: Long = 0) =
        Item(
            id, id, Source.TEXT, created, "n", status = ItemStatus.OPEN, assignee = people.firstOrNull(), due = due,
            dueDecided = true, kind = ItemKind.EVENT, time = time, participants = people, stamp = s,
        )

    private fun task(id: String, due: LocalDate?, assignee: String? = "n", status: ItemStatus = ItemStatus.OPEN) =
        Item(id, id, Source.TEXT, 0, "n", status = status, assignee = assignee, due = due, dueDecided = true, stamp = s)

    private fun data(vararg items: Item) =
        FamilyData(deviceId = "d", selfId = "n", members = listOf(nils, lisa, mia, ben), items = items.toList())

    private fun day(n: Int) = LocalDate(2026, 12, n)

    @Test
    fun dayIsSortedAllDayAndDeadlinesFirstThenByTime() {
        val d = data(
            event("arzt", monday, LocalTime(14, 0)),
            event("basteln", monday, LocalTime(8, 0)),
            task("nachweis", monday),
            event("geburtstag", monday),
        )
        // Same start (none): creation order, so a deadline and an all-day appointment keep their place.
        assertEquals(listOf("nachweis", "geburtstag", "basteln", "arzt"), Calendar.on(d, monday).map { it.id })
    }

    @Test
    fun doneDismissedAndUndatedEntriesAreNotInTheCalendar() {
        val d = data(task("done", monday, status = ItemStatus.DONE), task("gone", monday, status = ItemStatus.IRRELEVANT), task("free", null))
        assertTrue(Calendar.on(d, monday).isEmpty())
        assertTrue(Calendar.list(d, monday).isEmpty())
    }

    @Test
    fun listSkipsEmptyDaysAndEndsAfterSixWeeks() {
        val d = data(event("a", monday), event("b", day(3)), event("far", LocalDate(2027, 1, 11)))
        assertEquals(listOf(monday, day(3)), Calendar.list(d, monday).map { it.date })
        assertEquals(listOf(monday, day(3), LocalDate(2027, 1, 11)), Calendar.list(d, monday, days = 43).map { it.date })
    }

    @Test
    fun tilesShowSevenBigDaysThenTheRestOfThatMonth() {
        val tiles = Calendar.tiles(data(), monday)
        assertEquals(7, tiles.big.size)
        assertEquals(monday, tiles.big.first().date)
        assertEquals(day(6), tiles.big.last().date)
        assertEquals(day(7), tiles.small.first().date)
        assertEquals(day(31), tiles.small.last().date)
    }

    @Test
    fun tilesNearTheMonthEndRunIntoTheNextMonth() {
        val tiles = Calendar.tiles(data(), LocalDate(2026, 12, 28))
        assertEquals(LocalDate(2027, 1, 3), tiles.big.last().date)
        assertEquals(LocalDate(2027, 1, 4), tiles.small.first().date)
        assertEquals(LocalDate(2027, 1, 31), tiles.small.last().date)
    }

    @Test
    fun tileCountsWhatItCannotShow() {
        val many = (0 until 7).map { event("e$it", day(1), LocalTime(8 + it, 0)) }
        val tile = Calendar.tiles(data(*many.toTypedArray()), monday).big[1]
        assertEquals(7, tile.entries.size)
        assertEquals(2, Calendar.hidden(tile, Calendar.BIG_SHOWN))
        assertEquals(4, Calendar.hidden(tile, Calendar.SMALL_SHOWN))
        assertEquals(0, Calendar.hidden(Calendar.tiles(data(), monday).big[0], Calendar.BIG_SHOWN))
    }

    @Test
    fun overdueHoldsTasksNeverPastAppointments() {
        val d = data(task("late", LocalDate(2026, 11, 27)), event("past", LocalDate(2026, 11, 27)), task("today", monday))
        assertEquals(listOf("late"), Calendar.overdue(d, monday).map { it.id })
    }

    @Test
    fun todayShowsEveryonesAppointmentsAndTheNextSevenDays() {
        val d = data(
            event("arzt", monday, LocalTime(14, 0), listOf("l", "m", "b")),
            event("beirat", monday, LocalTime(18, 30), listOf("n")),
            task("frist", monday, assignee = "l"),
            event("sport", day(1), LocalTime(7, 45), listOf("m")),
            task("geschenk", day(1)),
            event("nikolaus", day(6)),
            event("tooFar", day(8)),
            event("yesterday", LocalDate(2026, 11, 29)),
        )
        val today = Calendar.today(d, monday)
        assertEquals(listOf("arzt", "beirat"), today.everyone.map { it.id })
        // Deadlines are tasks: they wait in "Zu tun", not a second time among the appointments.
        assertEquals(listOf(day(1) to listOf("sport"), day(6) to listOf("nikolaus")), today.nextDays.map { it.date to it.entries.map { e -> e.id } })
    }

    @Test
    fun myTasksLeaveAppointmentsOut() {
        val d = data(task("mine", day(2)), event("termin", day(2), people = listOf("n")), task("lisas", day(2), assignee = "l"))
        assertEquals(listOf("mine"), Calendar.myTasks(d).map { it.id })
    }

    @Test
    fun peopleAreParticipantsOrElseTheTwoPersonChips() {
        assertEquals(listOf("l", "m", "b"), event("x", monday, people = listOf("l", "m", "b", "m")).people)
        val t = task("y", monday, assignee = "l").copy(concerns = "m")
        assertEquals(listOf("l", "m"), t.people)
        assertEquals(listOf("l"), t.copy(concerns = "l").people)
        assertTrue(task("z", monday, assignee = null).people.isEmpty())
    }

    @Test
    fun pastAppointmentsAreNeitherOverdueNorLoad() {
        val past = event("past", LocalDate(2026, 11, 27), people = listOf("l"))
        assertFalse(Views.isOverdue(past, monday))
        assertEquals(0, Views.loads(data(past), monday).first { it.member.id == "l" }.open)
        assertEquals(1, Views.loads(data(event("soon", day(2), people = listOf("l"))), monday).first { it.member.id == "l" }.open)
    }

    @Test
    fun appointmentsNeverRemindLikeDeadlines() {
        val d = data(event("arzt", LocalDate(2026, 11, 27), people = listOf("n")), task("frist", LocalDate(2026, 11, 27)))
        assertEquals(setOf("frist"), ReminderPlanner().all(d).map { it.itemId }.toSet())
    }

    @Test
    fun formatTexts() {
        assertEquals("14:05", CalendarFormat.lead(event("a", monday, LocalTime(14, 5))))
        assertEquals("ganztags", CalendarFormat.lead(event("b", monday)))
        assertEquals("Frist", CalendarFormat.lead(task("c", monday)))
        assertEquals("Heute", CalendarFormat.dayHeading(monday, monday))
        assertEquals("Morgen", CalendarFormat.dayHeading(day(1), monday))
        assertEquals("Mittwoch", CalendarFormat.dayHeading(day(2), monday))
        assertEquals("Montag, 30. November · KW 49", CalendarFormat.todayLine(monday))
        assertEquals("30. November\nKW 49", CalendarFormat.dateAndWeek(monday))
        assertEquals("Dezember", CalendarFormat.month(day(31)))
    }

    @Test
    fun unconfirmedEntriesSaySo() {
        assertEquals("noch nicht bestätigt", Calendar.note(task("x", monday, status = ItemStatus.INBOX)))
        assertEquals(null, Calendar.note(task("y", monday)))
    }
}
