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
    /** Appointment (a time, or "am 12.12." without a to-do) or task; see [KindRule]. */
    val kind: ItemKind = ItemKind.TASK,
)

/**
 * Deterministic rules applied when something is captured (no AI, see KONZEPT.md):
 * - a member's name in the text suggests "betrifft" (whom it concerns),
 * - exactly one date in the text suggests "bis wann",
 * - exactly one clock time suggests an appointment; then every named member takes part
 *   ("Lisa mit Mia und Ben um 14 Uhr zum Kinderarzt"), because an appointment can involve several,
 * - "am 12.12." without a time and without a to-do verb suggests an all-day appointment
 *   ("Weihnachtsmarkt am 12.12."), "bis 12.12." a deadline even with a time ([KindRule]).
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
        val found = dates.find(text, today)
        val role = role(text, found)
        val time = if (role == DateRole.DEADLINE) deadlineTime(text, reasons) else time(text, reasons)
        val event = time != null || role == DateRole.ALL_DAY
        // An appointment can involve several people; a task asks whom it concerns instead.
        val participants = if (event && named.size > 1) named.map { it.id } else emptyList()
        val concerns = concerns(named, participants, reasons)
        val due = when {
            found.size == 1 -> found.first().also { reasons += "„${it.phrase}“ → ${DateFormat.short(it.date)}" }.date
            found.size > 1 -> null.also { reasons += several("Daten", found.map { it.phrase }) }
            else -> null
        }
        if (time == null && role == DateRole.ALL_DAY) {
            reasons += "„${KindRule.marker(text, found.first().phrase)}“ vor dem Datum → Termin, ganztags"
        }
        return Suggestions(concerns, due, reasons, time, participants, if (event) ItemKind.EVENT else ItemKind.TASK)
    }

    /**
     * One date decides by its words. Several dates ("am 3.12. oder am 10.12.") leave the date open,
     * but if every one of them is "am …", it is still an appointment: only the day is unclear.
     */
    private fun role(text: String, found: List<FoundDate>): DateRole {
        val roles = found.map { KindRule.role(text, it.phrase) }
        return when {
            roles.size == 1 -> roles.first()
            roles.isNotEmpty() && roles.all { it == DateRole.ALL_DAY } -> DateRole.ALL_DAY
            else -> DateRole.NONE
        }
    }

    /** "bis Freitag 12 Uhr": the time belongs to the deadline, the entry stays a task. */
    private fun deadlineTime(text: String, reasons: MutableList<String>): LocalTime? {
        if (times.find(text).isNotEmpty()) reasons += "Frist vor dem Datum → Aufgabe, die Uhrzeit bleibt im Titel"
        return null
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
