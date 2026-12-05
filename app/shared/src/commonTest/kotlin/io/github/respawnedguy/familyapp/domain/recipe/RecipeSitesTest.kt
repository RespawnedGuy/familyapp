package io.github.respawnedguy.familyapp.domain.recipe

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Recipe pages shared from a browser or an app (05.12.2026); invented titles, real address shapes. */
class RecipeSitesTest {

    private val chefkoch = "https://www.chefkoch.de/rezepte/1234567890123456/Spaghetti-Carbonara-nach-Art-des-Hauses.html"

    @Test
    fun knownSitesNeedTheirRecipePath() {
        assertTrue(RecipeSites.isRecipePage(chefkoch))
        assertTrue(RecipeSites.isRecipePage("https://www.kochbar.de/rezept/123456/Kartoffelsuppe.html"))
        assertTrue(RecipeSites.isRecipePage("https://www.gutekueche.at/kaiserschmarrn-rezept-1234"))
        assertFalse(RecipeSites.isRecipePage("https://www.chefkoch.de/"), "start page")
        assertFalse(RecipeSites.isRecipePage("https://www.chefkoch.de/rs/s0/pasta/Rezepte.html"), "search result")
        assertFalse(RecipeSites.isRecipePage("https://www.rewe.de/angebote/"), "a market page is no recipe")
    }

    @Test
    fun otherSitesNeedARecipeSegment() {
        assertTrue(RecipeSites.isRecipePage("https://blog.example.org/rezept/linsensuppe/"))
        assertTrue(RecipeSites.isRecipePage("https://example.com/recipes/lentil-soup"))
        assertTrue(RecipeSites.isRecipePage("https://example.de/rezepte-linsensuppe"))
        assertFalse(RecipeSites.isRecipePage("https://example.de/rezept"), "only the word, no recipe")
        assertFalse(RecipeSites.isRecipePage("https://schule.example.de/elternbrief.pdf"))
        assertFalse(RecipeSites.isRecipePage("ftp://example.com/recipes/x"))
    }

    @Test
    fun te14_onlyPlainPublicHttpsHostsAreRead() {
        assertTrue(RecipeSites.mayRead("https://blog.example.org/rezept/linsensuppe/"))
        listOf(
            "http://blog.example.org/rezept/x", "https://192.168.1.10/rezept/x", "https://localhost/rezept/x",
            "https://nas.local/rezept/x", "https://fritz.box:8443/rezept/x", "https://user@example.org/rezept/x",
            "https://router.lan/rezept/x", "https://[::1]/rezept/x", "https://example.org./rezept/x",
        ).forEach { assertFalse(RecipeSites.mayRead(it), it) }
    }

    @Test
    fun chefkochIsNotReadUntilItsTermsAreChecked() {
        assertFalse(RecipeSites.mayRead(chefkoch))
        assertFalse(RecipeSites.mayRead("https://m.chefkoch.de/rezepte/1/x.html"))
    }

    @Test
    fun titleComesFromTheShareWithoutSiteAndAuthor() {
        assertEquals("Spaghetti Carbonara", RecipeSites.titleFor(chefkoch, "Spaghetti Carbonara von koch123 | Chefkoch"))
        assertEquals("Linsensuppe", RecipeSites.titleFor("https://example.com/recipes/x", "Linsensuppe – Example Blog | Example"))
        assertEquals(
            "Kartoffel - Lauch Suppe",
            RecipeSites.titleFor("https://example.com/recipes/x", "Kartoffel - Lauch Suppe"),
            "a dash inside the title stays",
        )
        assertEquals("Linsensuppe", RecipeSites.titleFor("https://www.lecker.de/linsensuppe-12345.html", "Linsensuppe - LECKER"))
        assertEquals("Kuchen von Oma", RecipeSites.titleFor("https://example.com/rezept/k", "Kuchen von Oma"))
    }

    @Test
    fun titleFallsBackToTheAddress() {
        assertEquals("Spaghetti Carbonara Nach Art Des Hauses", RecipeSites.titleFor(chefkoch, ""))
        assertEquals("Lentil Soup", RecipeSites.titleFor("https://example.com/recipes/lentil-soup/", "  "))
        assertNull(RecipeSites.titleFor("https://example.com/recipes/12345", ""))
    }

    @Test
    fun sharePhrasesAreDropped() {
        assertEquals("Ofengemüse", RecipeSites.cleanTitle("Schau dir dieses Rezept an: Ofengemüse", "example.com"))
    }
}
