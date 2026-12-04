package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

/**
 * Weekday phrases for [GermanDateParser]. A bare weekday ("bis Freitag") is its next occurrence
 * after today. Also: "übernächsten Freitag" (one week later), "Freitag nächste Woche" and
 * "nächste Woche Freitag" (that day in the next calendar week) and the short forms "am Fr.",
 * "bis Mo", "ab Sa" (only after am/bis/ab and capitalised, because "so" and "mi" are also words).
 */
internal object WeekdayPhrases {
    private const val DAYS_PER_WEEK = 7
    private const val LETTER = "A-Za-zÄÖÜäöüß"
    private const val NAMES = "montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag"
    private val NAME_LIST = NAMES.split('|')
    private val SHORT_LIST = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    private val WEEKDAY_WORDS = NAME_LIST.toSet() + SHORT_LIST.map { it.lowercase() }

    private val afterNext = Regex(
        """(?<![$LETTER])übernächste[nmr]?\s+($NAMES)(?![$LETTER])""",
        RegexOption.IGNORE_CASE,
    )
    private val nextWeek = Regex(
        """(?<![$LETTER])(?:(?:nächste|kommende)\s+woche\s+($NAMES)|""" +
            """($NAMES)\s+(?:nächster|nächste|kommender|kommende)\s+woche)(?![$LETTER])""",
        RegexOption.IGNORE_CASE,
    )
    private val short = Regex("""(?<![$LETTER])(?:[Aa]m|[Bb]is|[Aa]b)\s+(Mo|Di|Mi|Do|Fr|Sa|So)\.?(?![$LETTER])""")
    private val plain = Regex("""(?<![$LETTER])($NAMES)(?![$LETTER])""", RegexOption.IGNORE_CASE)

    fun find(text: String, today: LocalDate, add: (LocalDate, String) -> Unit) {
        var rest = text
        afterNext.findAll(rest).forEach { m ->
            add(next(today, iso(m.groupValues[1])).plus(DAYS_PER_WEEK, DateTimeUnit.DAY), m.value)
        }
        rest = afterNext.replace(rest, " ")
        nextWeek.findAll(rest).forEach { m ->
            val name = m.groupValues[1].ifEmpty { m.groupValues[2] }
            val nextMonday = today.plus(DAYS_PER_WEEK - today.dayOfWeek.isoDayNumber + 1, DateTimeUnit.DAY)
            add(nextMonday.plus(iso(name) - 1, DateTimeUnit.DAY), m.value)
        }
        rest = nextWeek.replace(rest, " ")
        short.findAll(rest).forEach { m -> add(next(today, SHORT_LIST.indexOf(m.groupValues[1]) + 1), m.value) }
        rest = short.replace(rest, " ")
        plain.findAll(rest).forEach { m -> add(next(today, iso(m.groupValues[1])), m.value) }
    }

    /** 1 for Monday … 7 for Sunday; takes the full name or the short form ("Mi", "Sa."). */
    fun iso(name: String): Int {
        val word = name.lowercase().removeSuffix(".")
        return NAME_LIST.indexOfFirst { it.startsWith(word) } + 1
    }

    /** True for a weekday name or short form, which [KindRule] skips when reading the words before a date. */
    fun isWeekday(word: String): Boolean = word.length >= 2 && word in WEEKDAY_WORDS

    /** Next occurrence after today: said on a Friday, "Freitag" means the Friday in a week. */
    private fun next(today: LocalDate, isoDay: Int): LocalDate {
        val diff = (isoDay - today.dayOfWeek.isoDayNumber + DAYS_PER_WEEK) % DAYS_PER_WEEK
        return today.plus(if (diff == 0) DAYS_PER_WEEK else diff, DateTimeUnit.DAY)
    }
}
