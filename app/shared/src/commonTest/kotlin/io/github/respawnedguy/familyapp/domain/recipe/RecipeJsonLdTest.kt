package io.github.respawnedguy.familyapp.domain.recipe

import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** schema.org/Recipe in the shapes recipe sites publish (invented recipes, real structures). */
class RecipeJsonLdTest {

    private val url = "https://blog.example.org/rezept/linsensuppe/"

    private fun page(vararg blocks: String) = "<html><head>" +
        blocks.joinToString("") { "<script type=\"application/ld+json\">$it</script>" } + "</head><body>x</body></html>"

    private val plain = """{"@context":"https://schema.org","@type":"Recipe","name":"Linsensuppe",
        "recipeYield":"4 Portionen","totalTime":"PT1H5M",
        "recipeIngredient":["250 g Linsen","1 Zwiebel","2 EL Olivenöl"],
        "recipeInstructions":"Zwiebel würfeln.\nLinsen 30 Minuten kochen."}"""

    @Test
    fun plainRecipe() {
        val d = RecipeJsonLd.parse(page(plain), url)!!
        assertEquals("Linsensuppe", d.title)
        assertEquals(4.0, d.servings)
        assertEquals(65, d.totalMinutes)
        assertEquals(listOf("Linsen", "Zwiebel", "Olivenöl"), d.ingredients.map { it.name })
        assertEquals(250.0, d.ingredients[0].amount)
        assertEquals(listOf("Zwiebel würfeln.", "Linsen 30 Minuten kochen."), d.steps)
        assertEquals(url, d.sourceUrl)
        assertFalse(d.needsText)
    }

    @Test
    fun graphWithHowToSectionsAndEntities() {
        val graph = """{"@context":"https://schema.org","@graph":[
            {"@type":"WebPage","name":"Seite"},
            {"@type":["Recipe","NewsArticle"],"name":"Gr&uuml;ner &amp; Salat","recipeYield":["2","2 servings"],
             "prepTime":"PT10M","cookTime":"PT0H5M",
             "recipeIngredient":["1 Kopf Salat","<b>2</b> Tomaten"],
             "recipeInstructions":[{"@type":"HowToSection","name":"Vorbereiten","itemListElement":[
                {"@type":"HowToStep","text":"1. Salat waschen."},{"@type":"HowToStep","text":"Tomaten schneiden."}]},
                {"@type":"HowToStep","name":"Anrichten"}]}]}"""
        val d = RecipeJsonLd.parse(page("""{"@type":"Organization"}""", graph), url)!!
        assertEquals("Grüner & Salat", d.title)
        assertEquals(2.0, d.servings)
        assertEquals(15, d.totalMinutes)
        assertEquals("Tomaten", d.ingredients[1].name)
        assertEquals(listOf("Salat waschen.", "Tomaten schneiden.", "Anrichten"), d.steps)
    }

    @Test
    fun noRecipeOrBrokenJson() {
        assertNull(RecipeJsonLd.parse("<html>nichts</html>", url))
        assertNull(RecipeJsonLd.parse(page("{kaputt"), url))
        assertNull(RecipeJsonLd.parse(page("""{"@type":"Article","name":"Kein Rezept"}"""), url))
        assertNull(RecipeJsonLd.parse(page("""{"@type":"Recipe"}"""), url), "no name")
    }

    @Test
    fun recipeWithoutIngredientsNeedsText() {
        val d = RecipeJsonLd.parse(page("""{"@type":"Recipe","name":"Geheimrezept"}"""), url)!!
        assertTrue(d.needsText)
    }

    @Test
    fun te14_limitsHoldAgainstHugeLists() {
        val many = (1..1_000).joinToString(",") { "\"$it g Mehl\"" }
        val d = RecipeJsonLd.parse(page("""{"@type":"Recipe","name":"Viel","recipeIngredient":[$many]}"""), url)!!
        assertEquals(RecipeJsonLd.MAX_LINES, d.ingredients.size)
    }

    @Test
    fun durations() {
        assertEquals(90, RecipeJsonLd.minutes(JsonPrimitive("PT90M")))
        assertEquals(45, RecipeJsonLd.minutes(JsonPrimitive("P0DT0H45M")))
        assertEquals(1_500, RecipeJsonLd.minutes(JsonPrimitive("P1DT1H")))
        assertNull(RecipeJsonLd.minutes(JsonPrimitive("45 Minuten")))
        assertNull(RecipeJsonLd.minutes(JsonPrimitive("PT0M")))
    }
}
