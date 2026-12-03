package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/** What the deterministic rules found in a captured text. Everything here is a suggestion. */
data class Suggestions(
    val concerns: String? = null,
    val due: LocalDate? = null,
    val reasons: List<String> = emptyList(),
    /** A clock time makes the entry an appointment suggestion. */
    val time: LocalTime? = null,
    /** For an appointment: everyone named in the text takes part (several possible). */
    val participants: List<String> = emptyList(),
)

/**
 * Deterministic rules applied when something is captured (no AI, see KONZEPT.md):
 * - a member's name in the text suggests "betrifft" (whom it concerns),
 * - exactly one date in the text suggests "bis wann",
 * - exactly one clock time suggests an appointment; then every named member takes part
 *   ("Lisa mit Mia und Ben um 14 Uhr zum Kinderarzt"), because an appointment can involve several.
 * Ambiguous findings (two names, two dates) suggest nothing and say so; the card then asks.
 * "Kümmert sich" is never guessed: that is the decision the family makes (HITL).
 */
class CaptureRules(
    private val dates: GermanDateParser = GermanDateParser(),
    private val times: TimeParser = TimeParser(),
) {

    fun analyze(text: String, members: List<Member>, today: LocalDate): Suggestions {
        val reasons = mutableListOf<String>()
        val named = members.filter { mentions(text, it.name) }
        val time = time(text, reasons)
        // An appointment can involve several people; a task asks whom it concerns instead.
        val participants = if (time != null && named.size > 1) named.map { it.id } else emptyList()
        val concerns = concerns(named, participants, reasons)
        val found = dates.find(text, today)
        val due = when {
            found.size == 1 -> found.first().also { reasons += "„${it.phrase}“ → ${DateFormat.short(it.date)}" }.date
            found.size > 1 -> null.also { reasons += several("Daten", found.map { it.phrase }) }
            else -> null
        }
        return Suggestions(concerns, due, reasons, time, participants)
    }

    private fun time(text: String, reasons: MutableList<String>): LocalTime? {
        val found = times.find(text)
        return when {
            found.size == 1 -> found.first().let { hit ->
                reasons += "„${hit.phrase}“ → Termin um ${CalendarFormat.time(hit.time)}"
                hit.time
            }
            found.size > 1 -> null.also { reasons += several("Uhrzeiten", found.map { it.phrase }) }
            else -> null
        }
    }

    private fun concerns(named: List<Member>, participants: List<String>, reasons: MutableList<String>) = when {
        named.size == 1 -> named.first().also { reasons += "Name „${it.name}“ im Text" }.id
        participants.isNotEmpty() -> null.also { reasons += "Dabei: ${named.joinToString { it.name }}" }
        named.size > 1 -> null.also { reasons += several("Namen", named.map { it.name }) }
        else -> null
    }

    private fun several(what: String, found: List<String>) =
        "Mehrere $what erkannt (${found.joinToString()}), bitte wählen"

    /** Whole-word, case-insensitive match; also the German genitive "Mias". */
    private fun mentions(text: String, name: String): Boolean {
        val n = name.trim()
        if (n.length < 2) return false
        val pattern = Regex("(?<![$LETTER])${Regex.escape(n)}s?(?![$LETTER])", RegexOption.IGNORE_CASE)
        return pattern.containsMatchIn(text)
    }

    private companion object {
        const val LETTER = "A-Za-zÄÖÜäöüß"
    }
}
