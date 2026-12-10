package io.github.respawnedguy.familyapp

import kotlin.test.Test
import kotlin.test.fail

// TEMP diagnostic: which RecipeTextParser pattern does Kotlin/Native refuse?
class RegexProbeTest {
    @Test
    fun recipeParserPatternsCompile() {
        val i = setOf(RegexOption.IGNORE_CASE)
        val none = emptySet<RegexOption>()
        val patterns = listOf(
            """^(zutaten|ingredients|du brauchst|ihr braucht|das brauchst du|einkaufsliste|einkaufszettel)\b.*""" to i,
            """^(zubereitung|anleitung|so geht'?s|so gehts|so wird'?s gemacht|schritte|instructions|method|und so geht'?s)\b.*""" to i,
            """^(tipp|tipps|hinweis|nährwerte|naehrwerte|notiz|werbung|anzeige)\b.*""" to i,
            """(?:für|fuer)\s+(\d+)\s*(?:personen|portionen|pers\.?|stück|leute)""" to i,
            """(\d+)\s*(?:portionen|personen)""" to i,
            """(?:portionen|servings)\s*:?\s*(\d+)""" to i,
            """(\d+)\s*(?:min\b|minuten|min\.)""" to i,
            """(\d+(?:[.,]\d+)?)\s*(?:std\.?|stunden?)\b""" to i,
            """^(?:schritt\s*)?(\d{1,2})\s*[.):\-]\s*(.+)""" to i,
            """speicher|folg[te]|link in (der )?bio|werbung|anzeige|kommentier|abonnier|teilt? (das|es)|markier|rezept (unten|im video)""" to i,
            """^(?:[#@][\p{L}\p{N}_.]+\s*)+$""" to none,
            """(?<!\S)#[\p{L}\p{N}_]+""" to none,
            """(?<!\S)@[\p{L}\p{N}_.]+""" to none,
        )
        val broken = patterns.mapNotNull { (p, o) ->
            runCatching { Regex(p, o) }.exceptionOrNull()?.let { "$p -> ${it::class.simpleName}: ${it.message}" }
        }
        if (broken.isNotEmpty()) fail(broken.joinToString("\n"))
    }
}
