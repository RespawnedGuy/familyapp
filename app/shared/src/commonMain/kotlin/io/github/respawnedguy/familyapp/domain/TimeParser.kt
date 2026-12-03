package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalTime

/** A clock time found in text together with the words it came from, for the reason line. */
data class FoundTime(val time: LocalTime, val phrase: String)

/**
 * Deterministic parser for clock times in German text (docs/gestaltung/termine-aufgaben, T5):
 * "14:30", "um 9 Uhr", "16.45 Uhr", "8 Uhr 15". A time turns a captured entry into an appointment
 * suggestion. A dot without "Uhr" is left alone, because "14.30" could be part of a date or price.
 * Returns all distinct times in text order.
 */
class TimeParser {

    private val colon = Regex("""(?<![\d.:,])([01]?\d|2[0-3]):([0-5]\d)(?![\d:])""")
    private val withUhr = Regex(
        """(?<![\d.:,])([01]?\d|2[0-3])(?:[.:]([0-5]\d))?\s*uhr(?:\s+([0-5]\d)(?!\d))?(?![$LETTER])""",
        RegexOption.IGNORE_CASE,
    )

    fun find(text: String): List<FoundTime> {
        val uhr = withUhr.findAll(text).toList()
        val spoken = uhr.map { m ->
            val (h, m1, m2) = m.destructured
            val minute = m1.ifEmpty { m2 }.ifEmpty { "0" }.toInt()
            m.range.first to FoundTime(LocalTime(h.toInt(), minute), m.value.trim())
        }
        val written = colon.findAll(text).filterNot { c -> uhr.any { c.range.first in it.range } }.map { m ->
            val (h, min) = m.destructured
            m.range.first to FoundTime(LocalTime(h.toInt(), min.toInt()), m.value)
        }
        return (spoken + written).sortedBy { it.first }.map { it.second }.distinctBy { it.time }
    }

    private companion object {
        const val LETTER = "A-Za-zÄÖÜäöüß"
    }
}
