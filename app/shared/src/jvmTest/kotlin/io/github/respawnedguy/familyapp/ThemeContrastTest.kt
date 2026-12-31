package io.github.respawnedguy.familyapp

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.respawnedguy.familyapp.domain.PERSON_COLOR_COUNT
import io.github.respawnedguy.familyapp.ui.DarkFamilyColors
import io.github.respawnedguy.familyapp.ui.FamilyColors
import io.github.respawnedguy.familyapp.ui.LightFamilyColors
import io.github.respawnedguy.familyapp.ui.materialColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * WCAG 2.2 contrast of the theme (direction "A, organisch", docs/gestaltung/richtungen): every text
 * colour on every surface it can stand on reaches 4.5 : 1 (1.4.3 AA), person dots stand out from
 * their own lane with 3 : 1 (1.4.11 non-text). Compose's luminance() is the WCAG relative luminance.
 */
class ThemeContrastTest {
    @Test
    fun lightThemeMeetsAa() = assertAa("hell", LightFamilyColors, initial = Color.White)

    @Test
    fun darkThemeMeetsAa() = assertAa("dunkel", DarkFamilyColors, initial = DarkFamilyColors.background)

    /** Material roles left at their default show up violet (time picker until 26.12.2026). */
    @Test
    fun noMaterialVioletShowsThrough() {
        for (c in listOf(LightFamilyColors, DarkFamilyColors)) {
            val m = materialColors(c)
            val own = with(c) {
                setOf(
                    background, card, surface, chip, text, textSecondary, accent, onAccent, overdue, overdueSoft,
                    outline,
                )
            }
            val roles = mapOf(
                "primary" to m.primary, "primaryContainer" to m.primaryContainer,
                "onPrimaryContainer" to m.onPrimaryContainer, "inversePrimary" to m.inversePrimary,
                "secondary" to m.secondary, "secondaryContainer" to m.secondaryContainer,
                "onSecondaryContainer" to m.onSecondaryContainer, "tertiary" to m.tertiary,
                "tertiaryContainer" to m.tertiaryContainer, "onTertiaryContainer" to m.onTertiaryContainer,
                "surfaceTint" to m.surfaceTint, "error" to m.error, "errorContainer" to m.errorContainer,
            )
            assertEquals(emptySet(), roles.filterValues { it !in own }.keys)
        }
    }

    @Test
    fun everyPersonColorHasALane() {
        for (c in listOf(LightFamilyColors, DarkFamilyColors)) {
            assertEquals(PERSON_COLOR_COUNT, c.persons.toSet().size)
            assertEquals(PERSON_COLOR_COUNT, c.lanes.toSet().size)
        }
    }

    private fun assertAa(name: String, c: FamilyColors, initial: Color) {
        val surfaces = mapOf(
            "background" to c.background, "card" to c.card, "surface" to c.surface, "chip" to c.chip,
            "overdueSoft" to c.overdueSoft,
        ) + c.lanes.mapIndexed { i, lane -> "lane.${i + 1}" to lane }
        val texts = mapOf(
            "text" to c.text, "textSecondary" to c.textSecondary, "textTertiary" to c.textTertiary,
            "overdue" to c.overdue, "dueSoon" to c.dueSoon,
        )
        val problems = buildList {
            for ((t, fg) in texts) for ((s, bg) in surfaces) check("$t on $s", fg, bg, TEXT)
            check("onAccent on accent", c.onAccent, c.accent, TEXT)
            check("accent on background", c.accent, c.background, TEXT)
            c.persons.forEachIndexed { i, p ->
                check("initial on person.${i + 1}", initial, p, TEXT)
                check("person.${i + 1} on lane.${i + 1}", p, c.lane(i), NON_TEXT)
                check("person.${i + 1} on background", p, c.background, NON_TEXT)
            }
        }
        assertTrue(problems.isEmpty(), "theme \"$name\" below WCAG AA:\n" + problems.joinToString("\n"))
    }

    private fun MutableList<String>.check(what: String, fg: Color, bg: Color, min: Double) {
        val ratio = contrast(fg, bg)
        if (ratio < min) add("$what: %.2f < %.1f".format(ratio, min))
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private companion object {
        const val TEXT = 4.5
        const val NON_TEXT = 3.0
    }
}
