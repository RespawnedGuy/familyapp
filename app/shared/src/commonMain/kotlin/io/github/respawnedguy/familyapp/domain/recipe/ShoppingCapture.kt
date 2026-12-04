package io.github.respawnedguy.familyapp.domain.recipe

import io.github.respawnedguy.familyapp.domain.offers.SeasonCalendar

/** Why a capture counts as shopping: a signal word ("kaufen") or only known groceries ("Milch, Eier"). */
enum class ShoppingSignal { WORD, KNOWN }

/** A capture the rule reads as shopping: one entry per thing, in the order spoken. */
data class ShoppingCapture(val entries: List<NewEntry>, val signal: ShoppingSignal)

/**
 * Erfassen understands shopping (docs/gestaltung/klickwege K1). Deterministic, no AI:
 * - a signal phrase ("kaufen", "besorgen", "auf die Liste", "Einkaufsliste", "wir brauchen") makes it
 *   shopping, the phrase itself is dropped ("Milch kaufen" → Milch);
 * - without one, every part must be a known grocery: staples below, the season table and every
 *   ingredient of the family's own recipes ([knownKeys]).
 * Parts are split at commas, semicolons, new lines and "und"/"sowie". Anything unsure stays a task in
 * the inbox, as before (HITL): a name, date or clock time in the text ([looksLikeTask]), a part that
 * reads like an errand ("Rasen mähen"), too many words, or a text longer than [MAX_TEXT] (threat model EK-1).
 */
object ShoppingCaptureRule {

    /** Longest capture read as a list; a longer text is a note, not a shopping list (EK-1). */
    const val MAX_TEXT = 300

    /** Most things in one capture (EK-1). */
    const val MAX_PARTS = 20

    /** A thing is a few words ("2 l fettarme Milch"); more reads like a sentence, i.e. a task. */
    private const val MAX_WORDS = 4

    private val SIGNAL_START = Regex(
        """^(?:(?:auf\s+die\s+)?einkaufsliste|auf\s+die\s+liste|einkaufen|einkauf|kaufen|besorgen|""" +
            """(?:wir\s+)?brauchen(?:\s+noch)?)(?!\p{L})\s*[:,\-–]?\s*""",
        RegexOption.IGNORE_CASE,
    )

    private val SIGNAL_END = Regex(
        """(?:\s*[:,\-–]\s*|\s+)(?:noch\s+)?(?:bitte\s+)?(?:auf\s+die\s+(?:einkaufs)?liste""" +
            """(?:\s+(?:setzen|schreiben))?|einkaufen|kaufen|besorgen|mitbringen|holen)$""",
        RegexOption.IGNORE_CASE,
    )

    /** "Setz Milch auf die Liste", "Bitte noch Milch": the polite words are no part of the thing. */
    private val FILLER_START =
        Regex("""^(?:(?:bitte|noch|auch|mal|setz|setze|schreib|schreibe)\s+)+""", RegexOption.IGNORE_CASE)
    private val SEPARATOR = Regex("""\s*(?:[,;\n]|\s+und\s+|\s+sowie\s+)\s*""", RegexOption.IGNORE_CASE)
    private val TRAILING = Regex("""[\s.!?]+$""")
    private val SPACE = Regex("""\s+""")
    private val LINE_SPACE = Regex("""[ \t]+""")

    /** Words that make a part an errand, not a thing to buy ("Rasen mähen", "Einkaufen gehen"). */
    private val ERRAND = setOf(
        "gehen", "fahren", "machen", "erledigen", "mähen", "putzen", "waschen", "aufräumen", "anrufen",
        "abholen", "bringen", "zahlen", "bezahlen", "bestellen", "buchen", "schreiben", "reparieren",
        "backen", "kochen", "planen", "fragen", "zurückgeben", "umtauschen", "abgeben", "suchen", "termin",
    )

    /**
     * Groceries and household things that are no recipe ingredient but bought every week. Keys as
     * [IngredientKey] makes them, so "Eier" and "Ei" are the same.
     */
    val STAPLES: Set<String> = setOf(
        "Milch", "Eier", "Brot", "Brötchen", "Toast", "Butter", "Margarine", "Käse", "Joghurt", "Quark", "Sahne",
        "Schmand", "Frischkäse", "Mozzarella", "Feta", "Parmesan", "Wurst", "Aufschnitt", "Schinken", "Salami",
        "Mehl", "Zucker", "Salz", "Pfeffer", "Öl", "Essig", "Nudeln", "Spaghetti", "Reis", "Haferflocken", "Müsli",
        "Cornflakes", "Kaffee", "Tee", "Kakao", "Saft", "Mineralwasser", "Sprudel", "Bier", "Wein", "Honig",
        "Marmelade", "Nutella", "Ketchup", "Senf", "Mayonnaise", "Tomatenmark", "Brühe", "Hefe", "Backpulver",
        "Backpapier", "Alufolie", "Frischhaltefolie", "Gefrierbeutel", "Müllbeutel", "Klopapier", "Toilettenpapier",
        "Küchenrolle", "Taschentücher", "Servietten", "Spülmittel", "Spültabs", "Waschmittel", "Weichspüler",
        "Zahnpasta", "Zahnbürste", "Duschgel", "Shampoo", "Seife", "Deo", "Windeln", "Feuchttücher", "Batterien",
        "Hackfleisch", "Hähnchen", "Fisch", "Tofu", "Bananen", "Zitronen", "Orangen", "Mandarinen", "Avocado",
        "Champignons", "Pilze", "Tomaten", "Paprika", "Zwiebeln", "Knoblauch", "Ingwer", "Kartoffeln", "Möhren",
        "Gurke", "Salat", "Chips", "Schokolade", "Kekse", "Eis", "Pizza", "Linsen", "Kichererbsen", "Bohnen",
    ).map(IngredientKey::of).toSet()

    /** Everything a capture without signal word may consist of: staples, season table, the family's recipes. */
    fun knownKeys(recipes: List<Recipe>): Set<String> =
        STAPLES + SeasonCalendar.ENTRIES.map { it.key } +
            recipes.filterNot { it.deleted }.flatMap { r -> r.ingredients.map { it.key } }.filter { it.isNotBlank() }

    /**
     * The capture as shopping entries, or null when it stays a task. [looksLikeTask] is true when the
     * capture rules found a member's name, a date or a clock time: then it is never a shopping list.
     */
    fun read(text: String, known: Set<String>, looksLikeTask: Boolean = false): ShoppingCapture? {
        val clean = text.trim().replace(TRAILING, "").replace(LINE_SPACE, " ")
        val unsigned = clean.replace(FILLER_START, "")
        val stripped = unsigned.replace(SIGNAL_START, "").replace(SIGNAL_END, "").replace(FILLER_START, "").trim()
        val parts = stripped.split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
        val sized = clean.length <= MAX_TEXT && parts.size in 1..MAX_PARTS
        val readable = !looksLikeTask && sized && parts.none(::isErrand)
        val entries = if (readable) parts.mapNotNull(ShoppingList::fromText) else emptyList()
        return when {
            entries.isEmpty() || entries.size != parts.size -> null
            stripped.length < unsigned.length -> ShoppingCapture(entries, ShoppingSignal.WORD)
            entries.all { IngredientKey.of(it.name) in known } -> ShoppingCapture(entries, ShoppingSignal.KNOWN)
            else -> null
        }
    }

    private fun isErrand(part: String): Boolean {
        val words = part.lowercase().split(SPACE)
        return words.size > MAX_WORDS || words.any { it in ERRAND }
    }
}
