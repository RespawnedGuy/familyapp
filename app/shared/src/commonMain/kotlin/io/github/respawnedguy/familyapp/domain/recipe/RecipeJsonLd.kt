package io.github.respawnedguy.familyapp.domain.recipe

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads a recipe out of a web page's schema.org/Recipe data (JSON-LD), the block recipe sites
 * publish for search engines: name, ingredients, steps, yield, time. Pure text work, no network.
 * Everything stays a suggestion until a person confirms it (HITL), like a shared Instagram caption.
 */
object RecipeJsonLd {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val SCRIPT = Regex(
        """<script\b[^>]*type\s*=\s*["']?application/ld\+json["']?[^>]*>(.*?)</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val TAG = Regex("""<[^>]*>""")
    private val SPACES = Regex("""[ \t ]+""")
    private val NUMBER = Regex("""\d+(?:[.,]\d+)?""")
    private val DURATION =
        Regex("""^P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:\d+(?:\.\d+)?S)?)?$""", RegexOption.IGNORE_CASE)

    /** More than this many JSON-LD blocks, ingredients or steps is not a recipe (threat model TE-14). */
    const val MAX_BLOCKS = 20
    const val MAX_LINES = 150
    const val MAX_LINE_CHARS = 1_000
    private const val MAX_DEPTH = 6
    private const val MINUTES_PER_HOUR = 60
    private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

    /** The first Recipe on the page as a draft with [url] as its source; null when there is none. */
    fun parse(html: String, url: String): RecipeDraft? =
        SCRIPT.findAll(html).take(MAX_BLOCKS)
            .mapNotNull { m -> runCatching { json.parseToJsonElement(m.groupValues[1].trim()) }.getOrNull() }
            .firstNotNullOfOrNull { findRecipe(it, 0) }
            ?.let { toDraft(it, url) }

    /** Recipe objects sit at the top, in an array or in "@graph"; sometimes in "mainEntity". */
    private fun findRecipe(element: JsonElement, depth: Int): JsonObject? {
        if (depth > MAX_DEPTH) return null
        return when (element) {
            is JsonArray -> element.firstNotNullOfOrNull { findRecipe(it, depth + 1) }
            is JsonObject -> element.takeIf { isRecipe(it) }
                ?: element["@graph"]?.let { findRecipe(it, depth + 1) }
                ?: element["mainEntity"]?.let { findRecipe(it, depth + 1) }
            else -> null
        }
    }

    private fun isRecipe(o: JsonObject): Boolean = strings(o["@type"]).any { it.substringAfterLast('/') == "Recipe" }

    private fun toDraft(o: JsonObject, url: String): RecipeDraft? {
        val title = text(o["name"])?.takeIf { it.isNotBlank() } ?: return null
        val ingredients = strings(o["recipeIngredient"] ?: o["ingredients"]).mapNotNull(::line)
            .take(MAX_LINES).map(IngredientParser::parse).filter { it.name.isNotBlank() }
        val steps = steps(o["recipeInstructions"], 0).mapNotNull(::line).take(MAX_LINES)
            .map { RecipeTextParser.NUMBERED_STEP.find(it)?.groupValues?.get(2)?.trim() ?: it }
        return RecipeDraft(
            title = title.take(MAX_LINE_CHARS),
            servings = servings(o["recipeYield"]),
            totalMinutes = minutes(o["totalTime"])
                ?: listOfNotNull(minutes(o["prepTime"]), minutes(o["cookTime"])).takeIf { it.isNotEmpty() }?.sum(),
            ingredients = ingredients,
            steps = steps,
            sourceUrl = url,
            sourceText = null,
            needsText = ingredients.isEmpty(),
        )
    }

    /** Steps come as one text, a list of texts, HowToStep objects or HowToSections holding those. */
    private fun steps(element: JsonElement?, depth: Int): List<String> = when {
        element == null || depth > MAX_DEPTH -> emptyList()
        element is JsonArray -> element.flatMap { steps(it, depth + 1) }
        element is JsonObject -> element["itemListElement"]?.let { steps(it, depth + 1) }
            ?: listOfNotNull(text(element["text"]) ?: text(element["name"]))
        else -> text(element)?.split('\n').orEmpty()
    }

    /** "4", "4 Portionen", ["4", "4 servings"] → 4. */
    private fun servings(element: JsonElement?): Double? =
        strings(element).firstNotNullOfOrNull { s -> NUMBER.find(s)?.value?.replace(',', '.')?.toDoubleOrNull() }
            ?.takeIf { it > 0 && it <= MAX_SERVINGS }

    /** ISO 8601 durations as recipe sites write them: "PT1H30M", "P0DT0H45M", "PT90M". */
    internal fun minutes(element: JsonElement?): Int? {
        val m = text(element)?.trim()?.let { DURATION.matchEntire(it) } ?: return null
        val (d, h, min) = m.destructured
        val total = (d.toIntOrNull() ?: 0) * MINUTES_PER_DAY + (h.toIntOrNull() ?: 0) * MINUTES_PER_HOUR +
            (min.toIntOrNull() ?: 0)
        return total.takeIf { it > 0 }
    }

    private fun strings(element: JsonElement?): List<String> = when (element) {
        is JsonArray -> element.mapNotNull { text(it) }
        null -> emptyList()
        else -> listOfNotNull(text(element))
    }

    /** A JSON string or number as clean text: tags out, entities decoded, spaces folded. */
    private fun text(element: JsonElement?): String? {
        val raw = (element as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content ?: return null
        return HtmlText.decodeEntities(raw.replace(TAG, " ")).replace(SPACES, " ").trim()
    }

    private fun line(s: String): String? = s.trim().takeIf { it.isNotEmpty() }?.take(MAX_LINE_CHARS)

    private const val MAX_SERVINGS = 100.0
}
