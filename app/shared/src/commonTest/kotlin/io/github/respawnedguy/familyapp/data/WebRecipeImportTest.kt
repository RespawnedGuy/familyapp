package io.github.respawnedguy.familyapp.data

import io.github.respawnedguy.familyapp.data.offers.HttpAnswer
import io.github.respawnedguy.familyapp.data.offers.MarketHttp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Reading a shared recipe page: robots.txt first, one request, refusals respected (threat model TE-14). */
class WebRecipeImportTest {

    private val url = "https://blog.example.org/rezept/linsensuppe/?print=0#top"
    private val recipePage = "<script type=\"application/ld+json\">{\"@type\":\"Recipe\",\"name\":\"Linsensuppe\"," +
        "\"recipeIngredient\":[\"250 g Linsen\",\"1 Zwiebel\"],\"recipeInstructions\":\"Kochen.\"}</script>"

    private class Fake(val answers: Map<String, HttpAnswer>) : MarketHttp {
        val asked = mutableListOf<String>()
        override fun get(url: String, kind: MarketHttp.Kind): HttpAnswer {
            asked += url
            return answers[url] ?: HttpAnswer.Failed("HTTP 404")
        }
    }

    private val robots = "https://blog.example.org/robots.txt"

    @Test
    fun readsTheRecipeWhenRobotsAllow() {
        val http = Fake(mapOf(robots to HttpAnswer.Ok("User-agent: *\nDisallow: /admin/"), url to HttpAnswer.Ok(recipePage)))
        val result = WebRecipeImport(http).fetch(url)
        assertIs<WebRecipe.Found>(result)
        assertEquals("Linsensuppe", result.draft.title)
        assertEquals(2, result.draft.ingredients.size)
        assertEquals(listOf(robots, url), http.asked)
    }

    @Test
    fun missingRobotsMeansNoRules() {
        val http = Fake(mapOf(url to HttpAnswer.Ok(recipePage)))
        assertIs<WebRecipe.Found>(WebRecipeImport(http).fetch(url))
    }

    @Test
    fun robotsDisallowStopsBeforeThePage() {
        val http = Fake(mapOf(robots to HttpAnswer.Ok("User-agent: *\nDisallow: /rezept/"), url to HttpAnswer.Ok(recipePage)))
        assertEquals(WebRecipe.Refused, WebRecipeImport(http).fetch(url))
        assertEquals(listOf(robots), http.asked, "the page itself is never asked for")
    }

    @Test
    fun unreachableRobotsStops() {
        val http = Fake(mapOf(robots to HttpAnswer.Failed("HTTP 503")))
        assertEquals(WebRecipe.Failed, WebRecipeImport(http).fetch(url))
        assertEquals(1, http.asked.size)
    }

    @Test
    fun refusalsAndBotChecksAreRespected() {
        assertEquals(WebRecipe.Refused, WebRecipeImport(Fake(mapOf(robots to HttpAnswer.Refused(403)))).fetch(url))
        val page = Fake(mapOf(url to HttpAnswer.Refused(429)))
        assertEquals(WebRecipe.Refused, WebRecipeImport(page).fetch(url))
        assertEquals(2, page.asked.size, "no second try")
    }

    @Test
    fun pageWithoutRecipe() {
        val http = Fake(mapOf(url to HttpAnswer.Ok("<html>Nur Text</html>")))
        assertEquals(WebRecipe.NoRecipe, WebRecipeImport(http).fetch(url))
    }

    @Test
    fun te14_notAllowedPagesAreNeverFetched() {
        val http = Fake(emptyMap())
        listOf(
            "https://www.chefkoch.de/rezepte/1/Suppe.html", "http://blog.example.org/rezept/x",
            "https://192.168.178.1/rezept/x", "https://nas.local/rezept/x",
        ).forEach { assertEquals(WebRecipe.NotRead, WebRecipeImport(http).fetch(it), it) }
        assertTrue(http.asked.isEmpty())
    }
}
