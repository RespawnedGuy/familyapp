package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalTime

/** A clock time found in text together with the words it came from, for the reason line. */
data class FoundTime(val time: LocalTime, val phrase: String)

/**
 * Deterministic parser for clock times in German text (docs/gestaltung/termine-aufgaben, T5):
 * "14:30", "um 9 Uhr", "16.45 Uhr", "8 Uhr 15", "um 15.30", "8 Uhr abends". A range
 * ("von 14 bis 16 Uhr", "14-16 Uhr", "14:00–15:30") gives its start, the moment to be there.
 * A time turns a captured entry into an appointment suggestion. A dot without "Uhr" or "um"
 * is left alone, because "14.30" could be part of a date or price. "halb 8" stays open on purpose:
 * morning or evening is a guess. Returns all distinct times in text order.
 */
class TimeParser {

    private val range = Regex(
        """(?<![\d.:,])$HOUR(?:[.:]$MINUTE)?\s*(?:uhr\s*)?(?:-|–|bis)\s*$HOUR(?:[.:]$MINUTE)?\s*uhr$WORD_END""" +
            """|(?<![\d.:,])$HOUR:$MINUTE\s*(?:-|–|bis)\s*$HOUR:$MINUTE(?![\d:])""",
        RegexOption.IGNORE_CASE,
    )
    private val colon = Regex("""(?<![\d.:,])$HOUR:$MINUTE(?![\d:])""")
    private val withUhr = Regex(
        """(?<![\d.:,])$HOUR(?:[.:]$MINUTE)?\s*uhr(?:\s+$MINUTE(?!\d))?(?:\s+(abends|nachmittags))?$WORD_END""",
        RegexOption.IGNORE_CASE,
    )
    private val dotAfterUm = Regex(
        """(?<![$LETTER])um\s+$HOUR\.$MINUTE(?![\d.,]|\s*(?:€|euro|%|prozent))""",
        RegexOption.IGNORE_CASE,
    )

    fun find(text: String): List<FoundTime> {
        val ranges = range.findAll(text).map { m ->
            val g = m.groupValues
            // Groups 1–4 are "14 bis 16 Uhr", 5–8 are "14:00–16:00"; the start is the first pair.
            val (h, min) = if (g[1].isNotEmpty()) g[1] to g[2] else g[COLON_RANGE] to g[COLON_RANGE + 1]
            m.range.first to FoundTime(LocalTime(h.toInt(), min.ifEmpty { "0" }.toInt()), m.value.trim())
        }.toList()
        val rest = range.replace(text) { " ".repeat(it.value.length) }
        val uhr = withUhr.findAll(rest).toList()
        val spoken = uhr.map { m ->
            val (h, m1, m2) = m.destructured
            val evening = m.groupValues[EVENING]
            val minute = m1.ifEmpty { m2 }.ifEmpty { "0" }.toInt()
            val hour = h.toInt().let { if (evening.isNotEmpty() && it in 1 until NOON) it + NOON else it }
            m.range.first to FoundTime(LocalTime(hour, minute), m.value.trim())
        }
        val written = colon.findAll(rest).filterNot { c -> uhr.any { c.range.first in it.range } }.map { m ->
            val (h, min) = m.destructured
            m.range.first to FoundTime(LocalTime(h.toInt(), min.toInt()), m.value)
        }
        val dotted = dotAfterUm.findAll(rest).filterNot { d -> uhr.any { d.range.last in it.range } }.map { m ->
            val (h, min) = m.destructured
            m.range.first to FoundTime(LocalTime(h.toInt(), min.toInt()), m.value)
        }
        return (ranges + spoken + written + dotted).sortedBy { it.first }.map { it.second }.distinctBy { it.time }
    }

    private companion object {
        const val LETTER = "A-Za-zÄÖÜäöüß"
        const val WORD_END = "(?![$LETTER])"
        const val HOUR = "([01]?\\d|2[0-3])"
        const val MINUTE = "([0-5]\\d)"
        const val NOON = 12
        const val COLON_RANGE = 5
        const val EVENING = 4
    }
}
