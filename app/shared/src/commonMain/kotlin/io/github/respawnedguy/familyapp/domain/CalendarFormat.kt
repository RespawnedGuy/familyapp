package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number

/** Texts of the calendar views (Heute, Demnächst). Status is written out, never colour alone. */
object CalendarFormat {
    private val LONG_DAYS = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")

    private val MONTHS = listOf(
        "Januar", "Februar", "März", "April", "Mai", "Juni",
        "Juli", "August", "September", "Oktober", "November", "Dezember",
    )

    /** "Dezember", for "Bis Ende Dezember" above the small tiles. */
    fun month(date: LocalDate): String = MONTHS[date.month.number - 1]

    /** "Montag, 30. November · KW 49": date, weekday and week always on top (design principle 5). */
    fun todayLine(date: LocalDate): String =
        "${weekdayLong(date)}, ${date.day}. ${month(date)} · KW ${DateFormat.isoWeek(date)}"

    /** "28. November" over "KW 48": beside the weekday that titles "Heute". */
    fun dateAndWeek(date: LocalDate): String = "${date.day}. ${month(date)}\nKW ${DateFormat.isoWeek(date)}"

    private fun two(n: Int) = n.toString().padStart(2, '0')

    /** "14:30" for an appointment's start, always two digits so a column of times lines up. */
    fun time(t: LocalTime): String = "${two(t.hour)}:${two(t.minute)}"

    /** "Montag", for day headings in the list. */
    fun weekdayLong(date: LocalDate): String = LONG_DAYS[date.dayOfWeek.isoDayNumber - 1]

    /** What stands before the title: start time, "ganztags" for an all-day appointment, "Frist" for a task. */
    fun lead(item: Item): String = when {
        !item.isEvent -> "Frist"
        item.time != null -> time(item.time)
        else -> "ganztags"
    }

    /** Heading of a day: "Heute", "Morgen" or the weekday, plus the date ("Mo 30.11."). */
    fun dayHeading(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Heute"
        today.plusDays(1) -> "Morgen"
        else -> weekdayLong(date)
    }

    private fun LocalDate.plusDays(n: Int): LocalDate = LocalDate.fromEpochDays(toEpochDays() + n)
}
