package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/** One day of the calendar with its entries, already sorted. Empty days are kept for the tiles. */
data class CalendarDay(val date: LocalDate, val entries: List<Item>)

/**
 * The tiles of "Demnächst": the next [BIG_DAYS] days large, then the rest of that month small
 * (Nils, 28.11.2026).
 */
data class CalendarTiles(val big: List<CalendarDay>, val small: List<CalendarDay>)

/**
 * "Heute" as one view (Nils, 30.11.2026): no lens and no guess from the clock, because someone
 * coming home from a night shift sleeps in the afternoon. [everyone]: today's appointments of the
 * whole family, so anyone can step in. [nextDays]: appointments of the following days.
 */
data class TodayOverview(val everyone: List<Item>, val nextDays: List<CalendarDay>)

/**
 * Read-only calendar views (docs/gestaltung/termine-aufgaben). Pure functions of the data and the
 * day, so every rule here is tested in commonTest:
 * - the calendar shows open and inbox entries with a date: appointments and task deadlines,
 * - per day all-day entries and deadlines first, then by start time,
 * - appointments in the past drop out; an overdue task stays visible until someone acts.
 */
object Calendar {

    const val BIG_DAYS = 7
    const val BIG_SHOWN = 5
    const val SMALL_SHOWN = 3

    private fun active(item: Item) = item.status == ItemStatus.OPEN || item.status == ItemStatus.INBOX

    private val byTime = compareBy<Item>({ it.time != null }, { it.time }, { it.createdMs })

    /** Every calendar entry on [day], sorted: all-day and deadlines first, then by time. */
    fun on(data: FamilyData, day: LocalDate): List<Item> =
        data.items.filter { active(it) && it.due == day }.sortedWith(byTime)

    /** Days from [from] to [to] inclusive, empty days included. */
    fun days(data: FamilyData, from: LocalDate, to: LocalDate): List<CalendarDay> {
        val byDay = data.items.filter { active(it) && it.due != null && it.due in from..to }.groupBy { it.due!! }
        return (0..from.daysUntil(to)).map { i ->
            val day = from.plus(i, DateTimeUnit.DAY)
            CalendarDay(day, byDay[day].orEmpty().sortedWith(byTime))
        }
    }

    /** Open tasks with a passed deadline, oldest first. Appointments are never overdue. */
    fun overdue(data: FamilyData, today: LocalDate): List<Item> =
        data.items.filter { active(it) && !it.isEvent && it.due != null && it.due < today }
            .sortedWith(compareBy<Item>({ it.due }, { it.createdMs }))

    /** The list view: only days with entries, from [today] for [days] days. */
    fun list(data: FamilyData, today: LocalDate, days: Int = LIST_DAYS): List<CalendarDay> =
        days(data, today, today.plus(days - 1, DateTimeUnit.DAY)).filter { it.entries.isNotEmpty() }

    /**
     * The tiles: [BIG_DAYS] days from [today], then small tiles to the end of the month in which
     * the small part starts (on 28.11. that is all of December, so there is always something to plan).
     */
    fun tiles(data: FamilyData, today: LocalDate): CalendarTiles {
        val smallStart = today.plus(BIG_DAYS, DateTimeUnit.DAY)
        val monthEnd = LocalDate(smallStart.year, smallStart.month, 1)
            .plus(1, DateTimeUnit.MONTH).plus(-1, DateTimeUnit.DAY)
        return CalendarTiles(
            big = days(data, today, smallStart.plus(-1, DateTimeUnit.DAY)),
            small = days(data, smallStart, monthEnd),
        )
    }

    /** "Heute": today's appointments of everyone and the appointments of the next [BIG_DAYS] days. */
    fun today(data: FamilyData, today: LocalDate): TodayOverview = TodayOverview(
        everyone = on(data, today).filter { it.isEvent },
        nextDays = days(data, today.plus(1, DateTimeUnit.DAY), today.plus(BIG_DAYS, DateTimeUnit.DAY))
            .map { d -> d.copy(entries = d.entries.filter { it.isEvent }) }
            .filter { it.entries.isNotEmpty() },
    )

    /**
     * "Zu tun für dich" below the urgent entries: this person's open tasks, appointments left out
     * (they are already in the calendar blocks). Overdue first, then by date, without date last.
     */
    fun myTasks(data: FamilyData): List<Item> = Views.mine(data).filter { !it.isEvent }

    /** Small note under a calendar line: an entry nobody confirmed yet is marked as such. */
    fun note(item: Item): String? = if (item.status == ItemStatus.INBOX) "noch nicht bestätigt" else null

    /** How many entries a tile cannot show: the "+x weitere". */
    fun hidden(day: CalendarDay, shown: Int): Int = (day.entries.size - shown).coerceAtLeast(0)

    const val LIST_DAYS = 42
}
