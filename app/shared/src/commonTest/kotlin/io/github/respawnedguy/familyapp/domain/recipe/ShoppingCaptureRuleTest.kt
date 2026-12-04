package io.github.respawnedguy.familyapp.domain.recipe

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Erfassen understands shopping (docs/gestaltung/klickwege K1, acceptance criterion 1). */
class ShoppingCaptureRuleTest {
    private val known = ShoppingCaptureRule.knownKeys(emptyList())

    private fun names(text: String, known: Set<String> = this.known) =
        assertNotNull(ShoppingCaptureRule.read(text, known), text).entries.map { it.name }

    @Test fun threeKnownThingsBecomeThreeEntriesWithoutSignalWord() {
        val capture = assertNotNull(ShoppingCaptureRule.read("Milch, Eier und Backpapier", known))
        assertEquals(listOf("Milch", "Eier", "Backpapier"), capture.entries.map { it.name })
        assertEquals(ShoppingSignal.KNOWN, capture.signal)
        // The emulator smoke test types this (English words survive the Android 8 keyboard).
        assertEquals(listOf("Butter", "Pizza", "Salami"), names("Butter, Pizza, Salami"))
    }

    @Test fun signalWordsAreDroppedAndAllowUnknownThings() {
        assertEquals(listOf("Milch"), names("Milch kaufen"))
        assertEquals(listOf("Klopapier"), names("Setz Klopapier auf die Liste"))
        assertEquals(listOf("Geschenkpapier", "Kerzen"), names("Einkaufsliste: Geschenkpapier, Kerzen"))
        assertEquals(listOf("Butter", "Milch"), names("Wir brauchen noch Butter und 2 l Milch."))
        assertEquals(listOf("Sprudel"), names("bitte noch Sprudel besorgen"))
        assertEquals(ShoppingSignal.WORD, ShoppingCaptureRule.read("Grillkohle kaufen", known)?.signal)
    }

    @Test fun amountsAreKeptAndSpokenLinesSplit() {
        val capture = assertNotNull(ShoppingCaptureRule.read("2 l Milch\n6 Eier", known))
        assertEquals(listOf(2.0, 6.0), capture.entries.map { it.amount })
        assertEquals("l", capture.entries.first().unit)
        assertEquals(false, capture.entries.any { it.ask })
    }

    @Test fun ingredientsOfTheFamilysRecipesCountAsKnown() {
        assertNull(ShoppingCaptureRule.read("Tahini", known))
        val recipe = Recipe(
            id = "r", title = "Hummus", ingredients = listOf(Ingredient("2 EL Tahini", 2.0, unit = "EL", name = "Tahini")),
            createdMs = 0, createdBy = "", stamp = io.github.respawnedguy.familyapp.domain.Stamp(0, 0, "d"),
        )
        assertEquals(listOf("Tahini"), names("Tahini", ShoppingCaptureRule.knownKeys(listOf(recipe))))
    }

    @Test fun errandsAndSentencesStayTasks() {
        listOf(
            "Zahnarzt anrufen",
            "Einkaufen gehen",
            "Kinder abholen",
            "Kuchen backen",
            "Rasen mähen und Milch kaufen",
            "Mia braucht neue Schuhe",
            "Fahrrad reparieren lassen",
            "Kaufen",
            "",
        ).forEach { assertNull(ShoppingCaptureRule.read(it, known), it) }
    }

    @Test fun aNameDateOrTimeFoundByTheCaptureRulesKeepsItATask() {
        assertNull(ShoppingCaptureRule.read("Milch kaufen", known, looksLikeTask = true))
    }

    /** Threat model EK-1: a long dictation or a huge list is never spread over the shopping list. */
    @Test fun ek1_lengthAndNumberOfPartsAreBounded() {
        val many = List(ShoppingCaptureRule.MAX_PARTS + 1) { "Milch" }.joinToString(", ")
        assertNull(ShoppingCaptureRule.read(many, known))
        val twenty = List(ShoppingCaptureRule.MAX_PARTS) { "Milch" }.joinToString(", ")
        assertEquals(ShoppingCaptureRule.MAX_PARTS, names(twenty).size)
        assertNull(ShoppingCaptureRule.read("Milch kaufen " + "x".repeat(ShoppingCaptureRule.MAX_TEXT), known))
    }

    @Test fun inboxCardsMentioningShoppingCanGoOnTheList() {
        assertEquals(true, ShoppingCaptureRule.mentionsShopping("Milch kaufen bis Freitag", known))
        assertEquals(true, ShoppingCaptureRule.mentionsShopping("Milch und Eier", known))
        assertEquals(false, ShoppingCaptureRule.mentionsShopping("Zahnarzt anrufen", known))
        val entries = ShoppingCaptureRule.fromTask("Milch und Eier kaufen bis Freitag", drop = listOf("Freitag"))
        assertEquals(listOf("Milch", "Eier"), entries.map { it.name })
        assertEquals(listOf("Batterien"), ShoppingCaptureRule.fromTask("Batterien besorgen am 4.12.", listOf("4.12.")).map { it.name })
    }

    /** EK-1 also for the button: a long card is cut and never spread over more than [MAX_PARTS] lines. */
    @Test fun ek1_theInboxButtonIsBoundedToo() {
        val many = List(40) { "Milch" }.joinToString(", ")
        assertEquals(ShoppingCaptureRule.MAX_PARTS, ShoppingCaptureRule.fromTask(many, emptyList()).size)
        assertEquals(false, ShoppingCaptureRule.mentionsShopping("kaufen " + "x".repeat(ShoppingCaptureRule.MAX_TEXT), known))
    }
}
