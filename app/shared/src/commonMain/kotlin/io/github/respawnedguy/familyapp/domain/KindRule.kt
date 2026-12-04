package io.github.respawnedguy.familyapp.domain

/** What the words around the one found date say about the kind of entry. */
enum class DateRole {
    /** "bis 12.12.", "spätestens Freitag", "Abgabe am 3.3.": a deadline, so a task. */
    DEADLINE,

    /** "am 12.12.", "Mittwoch, den 2.12.", without a to-do verb: something happens that day. */
    ALL_DAY,

    /** A bare date ("Geburtstag Oma 8. Januar Geschenk besorgen"): stays a task, as before. */
    NONE,
}

/**
 * Appointment or deadline (docs/gestaltung/termine-aufgaben, T1 and T5), decided by fixed words
 * only. A deadline word among the three words before the date wins; "am"/"den" directly before it
 * makes an all-day appointment, unless the text names something to do ("Zahnarzt anrufen am
 * Montag"). Everything else stays a task with the date as deadline. The card shows the reason and
 * the chip "Uhrzeit" switches the kind, so a wrong guess costs one tap (HITL).
 */
internal object KindRule {
    private const val LOOK_BACK = 3
    private const val LETTER = "A-Za-zÄÖÜäöüß"
    private val WORD = Regex("[${LETTER}0-9]+")
    private val DEADLINE_WORDS = setOf(
        "bis", "spätestens", "fällig", "abgabe", "abgabetermin", "frist", "deadline",
        "anmeldeschluss", "einsendeschluss", "rückgabe",
    )
    private val DAY_WORDS = setOf("am", "den")

    /** Infinitives that mean "somebody has to do something": the entry is a task, not an event. */
    private val TASK_VERBS = listOf(
        "anrufen", "mitgeben", "mitbringen", "mitnehmen", "besorgen", "kaufen", "bezahlen", "zahlen",
        "überweisen", "einreichen", "abgeben", "abholen", "bringen", "erledigen", "vorbereiten",
        "ausfüllen", "unterschreiben", "kündigen", "buchen", "bestellen", "anmelden", "abmelden",
        "zurückgeben", "packen", "schicken", "senden", "beantragen", "verlängern", "ausmachen",
        "vereinbaren", "absagen", "backen", "putzen", "aufräumen", "waschen", "reparieren",
        "wechseln", "lesen", "üben", "lernen", "machen", "schreiben", "suchen", "fragen",
    )
    private val taskVerb = Regex(
        "(?<![$LETTER])(?:${TASK_VERBS.joinToString("|")})(?![$LETTER])",
        RegexOption.IGNORE_CASE,
    )

    fun role(text: String, phrase: String): DateRole {
        val near = nearWords(text, phrase)
        return when {
            near.any { it in DEADLINE_WORDS } -> DateRole.DEADLINE
            near.lastOrNull() in DAY_WORDS && !taskVerb.containsMatchIn(text) -> DateRole.ALL_DAY
            else -> DateRole.NONE
        }
    }

    /** The word that decided an all-day appointment ("am" or "den"), for the reason line. */
    fun marker(text: String, phrase: String): String = nearWords(text, phrase).lastOrNull().orEmpty()

    /**
     * The last words before the date, lower case, including a leading "am"/"bis" of the phrase itself
     * ("am Fr."). Weekdays are skipped: "am Sonntag, den 20.12." and "am Sa. 12.12." mean the same.
     */
    private fun nearWords(text: String, phrase: String): List<String> {
        val at = text.indexOf(phrase)
        if (at < 0) return emptyList()
        val lead = phrase.substringBefore(' ').lowercase().takeIf { ' ' in phrase && it in DEADLINE_WORDS + DAY_WORDS }
        val words = WORD.findAll(text.substring(0, at)).map { it.value.lowercase() }
            .filterNot(WeekdayPhrases::isWeekday).toList() + listOfNotNull(lead)
        return words.takeLast(LOOK_BACK)
    }
}
