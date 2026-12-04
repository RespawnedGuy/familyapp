package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

/** A date found in text together with the words it came from, for the reason line on the card. */
data class FoundDate(val date: LocalDate, val phrase: String)

/**
 * Deterministic parser for German date phrases, ported from spikes/rule-engine (same behaviour,
 * same tests) and extended for spoken input. Returns all distinct dates, sorted.
 *
 * Supported: "12.03.2027", "12.03.27", "12.03." (next occurrence), "am 12.03" (without the last
 * dot only after am/zum/den, because "bis 8.10" may be a time), "12. März [2027]",
 * "heute", "morgen", "übermorgen", weekdays ([WeekdayPhrases]: "bis Freitag", "am Fr.",
 * "übernächsten Freitag", "Freitag nächste Woche"), "in 3 Tagen", "in zwei Wochen".
 * Vague phrases ("nächste Woche", "bald") give no date on purpose:
 * the card then asks instead of guessing (HITL).
 *
 * Not a deadline, so skipped (P1-5, found with the corpus in tools/quality-check/corpus): numbers
 * after "Kapitel", "Seite", "Nr.", "Aufgabe" … ("Kapitel 4.1."), and a reference date after
 * "vom"/"von" without "bis" ("Rechnung vom 12.11."). A range ("15.-19.6.") yields both ends, so
 * the card asks instead of picking one.
 */
class GermanDateParser {

    // A two-digit year needs no space: "20.12. 16 Uhr" is the 20th at four, not 20.12.2016.
    private val fullDate = Regex(
        """(?<!\d)(\d{1,2})\.\s?(\d{1,2})\.(?:\s?(\d{4})|(\d{2}))(?![\d:]|\.\d|\s*uhr)""",
        RegexOption.IGNORE_CASE,
    )
    private val rangeDate = Regex("""(?<![\d.])(\d{1,2})\.\s?[-–]\s?(\d{1,2})\.\s?(\d{1,2})\.(?!\d)""")
    private val numbering = Regex(
        """(?:kapitel|kap\.|seite|s\.|nr\.|nummer|aufgabe|abschnitt|übung|punkt|version|raum)\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val reference = Regex("""${WORD_START}(?:vom|von)\s*$""", RegexOption.IGNORE_CASE)
    private val rangeContinues = Regex("""^\s*(?:bis|[-–])""", RegexOption.IGNORE_CASE)
    private val shortDate = Regex("""(?<![\d.])(\d{1,2})\.\s?(\d{1,2})\.(?!\d)""")
    private val bareShortDate = Regex(
        """${WORD_START}(?:am|zum|den)\s+(\d{1,2})\.(\d{1,2})(?![\d.,:]|\s*uhr)""",
        RegexOption.IGNORE_CASE,
    )
    private val monthDate = Regex(
        """(?<!\d)(\d{1,2})\.?\s+($MONTHS)(?:\s+(\d{4}))?$WORD_END""",
        RegexOption.IGNORE_CASE,
    )
    private val relative = Regex("""$WORD_START(übermorgen|morgen|heute)$WORD_END""", RegexOption.IGNORE_CASE)
    private val dayBefore = Regex(
        """$WORD_START(?:heute|gestern|montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag)\s+$""",
        RegexOption.IGNORE_CASE,
    )
    private val weekdayBeforeDate = Regex(
        """$WORD_START(montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag|mo|di|mi|do|fr|sa|so)""" +
            """\.?,?\s+(?:den\s+)?(?=\d)""",
        RegexOption.IGNORE_CASE,
    )
    private val inDays = Regex(
        """${WORD_START}in\s+(\d{1,2}|einem|einer|zwei|drei|vier|fünf|sechs|sieben|acht|neun|zehn)\s+(tag|tagen|woche|wochen)$WORD_END""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(text: String, today: LocalDate): List<LocalDate> = find(text, today).map { it.date }

    fun find(text: String, today: LocalDate): List<FoundDate> {
        val found = linkedMapOf<LocalDate, String>()
        val add = { date: LocalDate?, phrase: String ->
            if (date != null && date !in found) found[date] = phrase.trim()
        }
        explicit(text, today, add)
        val spoken = withoutConfirmingWeekdays(text, today)

        relative.findAll(spoken).filterNot { morningOfADay(spoken, it) }.forEach { m ->
            when (m.groupValues[1].lowercase()) {
                "heute" -> add(today, m.value)
                "morgen" -> add(today.plus(1, DateTimeUnit.DAY), m.value)
                "übermorgen" -> add(today.plus(2, DateTimeUnit.DAY), m.value)
            }
        }

        WeekdayPhrases.find(spoken, today) { date, phrase -> add(date, phrase) }

        inDays.findAll(spoken).forEach { m ->
            val n = number(m.groupValues[1])
            val days = if (m.groupValues[2].lowercase().startsWith("woche")) n * 7 else n
            add(today.plus(days, DateTimeUnit.DAY), m.value)
        }

        return found.entries.map { FoundDate(it.key, it.value) }.sortedBy { it.date }
    }

    /** Written dates: "12.03.2027", "12. März", "15.-19.6.", "12.03.", "am 12.03". */
    private fun explicit(text: String, today: LocalDate, add: (LocalDate?, String) -> Unit) {
        var rest = text

        fullDate.findAll(rest).filterNot { notADeadline(rest, it) }.forEach { m ->
            val (d, mo, y4) = m.destructured
            val y2 = m.groupValues[SHORT_YEAR]
            val year = if (y2.isNotEmpty()) 2000 + y2.toInt() else y4.toInt()
            add(dateOrNull(year, mo.toInt(), d.toInt()), m.value)
        }
        rest = fullDate.replace(rest, " ")

        monthDate.findAll(rest).filterNot { notADeadline(rest, it) }.forEach { m ->
            val (d, monthWord, y) = m.destructured
            val month = monthNumber(monthWord)
            val date = if (y.isNotEmpty()) dateOrNull(y.toInt(), month, d.toInt()) else nextOccurrence(today, month, d.toInt())
            add(date, m.value)
        }
        rest = monthDate.replace(rest, " ")

        rangeDate.findAll(rest).forEach { m ->
            val (from, to, mo) = m.destructured
            add(nextOccurrence(today, mo.toInt(), from.toInt()), m.value)
            add(nextOccurrence(today, mo.toInt(), to.toInt()), m.value)
        }
        rest = rangeDate.replace(rest, " ")

        shortDate.findAll(rest).filterNot { notADeadline(rest, it) }.forEach { m ->
            val (d, mo) = m.destructured
            add(nextOccurrence(today, mo.toInt(), d.toInt()), m.value)
        }
        rest = shortDate.replace(rest, " ")

        bareShortDate.findAll(rest).forEach { m ->
            val (d, mo) = m.destructured
            add(nextOccurrence(today, mo.toInt(), d.toInt()), m.value)
        }
    }

    /**
     * "Sonntag, den 20.12.": the weekday only confirms the date that follows, so it is not a second
     * date. If the weekday does not fit ("Sonntag, den 21.12."), both stay and the card asks.
     */
    private fun withoutConfirmingWeekdays(text: String, today: LocalDate): String =
        weekdayBeforeDate.replace(text) { m ->
            val following = mutableListOf<LocalDate>()
            val window = text.substring(m.range.last + 1).take(DATE_WINDOW)
            explicit(window, today) { d, _ -> if (d != null) following += d }
            val fits = following.firstOrNull()?.dayOfWeek?.isoDayNumber == WeekdayPhrases.iso(m.groupValues[1])
            if (fits) " ".repeat(m.value.length) else m.value
        }

    /** "Montag morgen", "heute morgen": the time of day, not tomorrow. */
    private fun morningOfADay(text: String, m: MatchResult): Boolean =
        m.groupValues[1].lowercase() == "morgen" && dayBefore.containsMatchIn(text.substring(0, m.range.first))

    private fun notADeadline(text: String, m: MatchResult): Boolean {
        val before = text.substring(0, m.range.first)
        if (numbering.containsMatchIn(before)) return true
        val after = text.substring(m.range.last + 1)
        return reference.containsMatchIn(before) && !rangeContinues.containsMatchIn(after)
    }

    private fun nextOccurrence(today: LocalDate, month: Int, day: Int): LocalDate? {
        // "29.2." in a non-leap year means the next leap day only if that falls within a year.
        val thisYear = dateOrNull(today.year, month, day)
        return if (thisYear == null || thisYear < today) dateOrNull(today.year + 1, month, day) else thisYear
    }

    private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate(year, month, day) }.getOrNull()

    private fun monthNumber(word: String): Int {
        val w = word.lowercase().removeSuffix(".")
        return MONTH_NAMES.indexOfFirst { w == it || (w.length >= 3 && it.startsWith(w)) } + 1
    }

    private fun number(word: String): Int = word.toIntOrNull() ?: when (word.lowercase()) {
        "einem", "einer" -> 1
        "zwei" -> 2
        "drei" -> 3
        "vier" -> 4
        "fünf" -> 5
        "sechs" -> 6
        "sieben" -> 7
        "acht" -> 8
        "neun" -> 9
        else -> 10
    }

    companion object {
        // \b is ASCII-only on some platforms and would split "übermorgen"; use explicit letter classes.
        private const val LETTER = "A-Za-zÄÖÜäöüß"
        private const val WORD_START = "(?<![$LETTER])"
        private const val WORD_END = "(?![$LETTER])"
        private const val DATE_WINDOW = 20
        private const val SHORT_YEAR = 4
        val MONTH_NAMES = listOf(
            "januar", "februar", "märz", "april", "mai", "juni",
            "juli", "august", "september", "oktober", "november", "dezember",
        )
        private val MONTHS =
            "januar|jan\\.?|februar|feb\\.?|märz|mär\\.?|april|apr\\.?|mai|juni|jun\\.?|juli|jul\\.?|" +
                "august|aug\\.?|september|sept?\\.?|oktober|okt\\.?|november|nov\\.?|dezember|dez\\.?"
    }
}
