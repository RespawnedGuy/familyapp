package io.github.respawnedguy.familyapp

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.FamilySection
import io.github.respawnedguy.familyapp.presentation.SettingsPage
import io.github.respawnedguy.familyapp.presentation.Tab
import io.github.respawnedguy.familyapp.preview.PreviewData
import io.github.respawnedguy.familyapp.preview.rememberPreviewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Quality plan P1-4/P1-6: semantic accessibility checks on the real screens with sample data.
 * Runs on the JVM (Compose Desktop), so it needs no emulator; Android-only checks such as the
 * Accessibility Test Framework come later with the emulator job.
 */
@OptIn(ExperimentalTestApi::class)
class AccessibilityTest {

    private fun ComposeUiTest.showApp(data: FamilyData = PreviewData.family()): AppModel {
        lateinit var model: AppModel
        setContent {
            model = rememberPreviewModel(data)
            App(versionName = "test", model = model, photos = null, reducedMotion = true)
        }
        waitForIdle()
        return model
    }

    /**
     * Everything tappable must offer at least 48 × 48 dp (Material; WCAG 2.5.8 asks 24 dp).
     * Touch bounds include the extra area Material adds around 40 dp buttons. The window is a
     * phone width but very tall, so no node is cut off by the window edge.
     */
    private fun ComposeUiTest.smallTouchTargets(): List<String> {
        val minPx = 47.5f * density.density
        return onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.touchBoundsInRoot.width < minPx || it.touchBoundsInRoot.height < minPx }
            .map { node ->
                val w = node.touchBoundsInRoot.width / density.density
                val h = node.touchBoundsInRoot.height / density.density
                "${label(node)} (${w.toInt()} × ${h.toInt()} dp)"
            }
    }

    private fun tallPhone(block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 411, height = 4000) { block() }

    private fun label(node: SemanticsNode): String {
        val c = node.config
        return c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: c.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
            ?: c.getOrNull(SemanticsActions.OnClick)?.label
            ?: node.children.firstNotNullOfOrNull { child -> child.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text } }
            ?: "Knoten ${node.id}"
    }

    @Test
    fun touchTargetsOnTodayAreLargeEnough() = tallPhone {
        showApp()
        assertEquals(emptyList(), smallTouchTargets())
    }

    @Test
    fun touchTargetsInSettingsAreLargeEnough() = tallPhone {
        val model = showApp()
        runOnIdle { model.openSettings() }
        waitForIdle()
        assertEquals(emptyList(), smallTouchTargets())
        SettingsPage.entries.forEach { page ->
            runOnIdle { model.openSettings(page) }
            waitForIdle()
            assertEquals(emptyList(), smallTouchTargets(), "page $page")
        }
    }

    /** Ersteinrichtung: every step, buttons only (design D5), "Später" always reachable. */
    @Test
    fun touchTargetsOnEverySetupStepAreLargeEnough() = tallPhone {
        val model = showApp()
        runOnIdle { model.setup.start() }
        waitForIdle()
        model.setup.steps.forEach { step ->
            assertEquals(step, model.setup.step.value)
            assertEquals(emptyList(), smallTouchTargets(), "step $step")
            onAllNodes(hasText("Später") and hasClickAction()).assertCountEquals(1)
            runOnIdle { model.setup.next() }
            waitForIdle()
        }
        assertTrue(!model.repo.current.settings.setupOpen, "Fertig after the last step")
    }

    /** Every tab under Familie (Nils, 27.11.2026) with the sample family, offers and recipes. */
    @Test
    fun touchTargetsOnEveryFamilyTabAreLargeEnough() = tallPhone {
        val model = showApp()
        FamilySection.entries.forEach { section ->
            runOnIdle { model.openSection(section) }
            waitForIdle()
            assertEquals(emptyList(), smallTouchTargets(), "tab $section")
        }
    }

    @Test
    fun familyTabsAnnounceWhichOneIsSelected() = runComposeUiTest {
        val model = showApp()
        runOnIdle { model.select(Tab.FAMILY) }
        waitForIdle()
        onAllNodes(isSelectable() and isSelected() and hasText("Aufgaben")).assertCountEquals(1)
        onAllNodes(isSelectable() and hasText("Einkauf")).assertCountEquals(1)
        runOnIdle { model.openSection(FamilySection.SHOPPING) }
        waitForIdle()
        onAllNodes(isSelectable() and isSelected() and hasText("Einkauf")).assertCountEquals(1)
        onAllNodes(isSelectable() and isSelected() and hasText("Aufgaben")).assertCountEquals(0)
    }

    @Test
    fun shoppingTabShowsListSuggestionsAndOffersInThatOrder() = tallPhone {
        val model = showApp()
        runOnIdle { model.openSection(FamilySection.SHOPPING) }
        waitForIdle()
        fun top(text: String) = onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes()
            .also { assertTrue(it.isNotEmpty(), "„$text“ is shown") }.first().boundsInRoot.top
        val suggestions = top("Vorgeschlagene Rezepte")
        val list = top("Einkaufsliste")
        val week = top("Essen diese Woche")
        val offers = top("Angebote in der Nähe")
        // Klickwege Küche K3/K4: the list by market first, then the week, the meal suggestions, the offers.
        assertTrue(list < week && week < suggestions, "the list, then the week strip, then suggestions")
        assertTrue(suggestions < offers, "suggestions before the offers")
        top("Hokkaido Kürbis, Stück")
        top("Grünkohl")
    }

    @Test
    fun bottomBarTabsAnnounceWhichOneIsSelected() = runComposeUiTest {
        showApp()
        val tabs = onAllNodes(isSelectable()).fetchSemanticsNodes()
        assertTrue(tabs.size >= 4, "four tabs are selectable, found ${tabs.size}")
        onAllNodes(isSelectable() and isSelected() and hasText("Heute")).assertCountEquals(1)
        onAllNodes(isSelectable() and isSelected() and hasText("Suchen")).assertCountEquals(0)
    }

    @Test
    fun sectionTitlesAreHeadings() = runComposeUiTest {
        showApp()
        val headings = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).fetchSemanticsNodes()
        assertTrue(headings.isNotEmpty(), "screen readers can jump between sections")
    }

    @Test
    fun feedbackIsAnnouncedByScreenReaders() = runComposeUiTest {
        val model = showApp()
        mainClock.autoAdvance = false
        runOnIdle { model.delete(model.repo.current.items.first { it.status == ItemStatus.INBOX }) }
        mainClock.advanceTimeBy(500)
        val live = onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion) and
                hasAnyDescendant(hasText("Gelöscht.", substring = true)),
        )
        live.assertCountEquals(1)
    }

    /**
     * Nils, 03.12.2026: a line under "Heute wichtig" opens the entry, where it can be finished
     * right away. The sample's overdue "Hausschuhe für Mia kaufen" belongs to the user.
     */
    @Test
    fun urgentLineOpensTheEntryAndFinishesIt() = tallPhone {
        val model = showApp()
        onNode(hasClickAction() and hasText("Hausschuhe für Mia kaufen") and hasText("bei dir", substring = true)).performClick()
        waitForIdle()
        onNode(hasClickAction() and hasText("Erledigt")).performClick()
        waitForIdle()
        assertEquals(ItemStatus.DONE, model.repo.current.items.first { it.id == "i-hausschuhe" }.status)
        assertTrue(onAllNodes(hasText("Eintrag")).fetchSemanticsNodes().isEmpty(), "dialog is closed")
    }

    /** "Demnächst" lines open the entry too instead of being a list to look at. */
    @Test
    fun upcomingLineOpensTheEntry() = tallPhone {
        val model = showApp()
        runOnIdle { model.select(Tab.UPCOMING) }
        waitForIdle()
        onNode(hasClickAction() and hasText("Geschenk für Pauls Geburtstag")).performClick()
        waitForIdle()
        onNodeWithText("Eintrag").assertExists()
        assertTrue(smallTouchTargets().isEmpty(), "dialog buttons are large enough: ${smallTouchTargets()}")
    }

    /** Nils, 04.12.2026: an empty section is not shown at all, heading included. */
    @Test
    fun todayShowsOnlySectionsWithContent() = tallPhone {
        showApp()
        onAllNodes(hasText("Eingang")).assertCountEquals(1)
        onAllNodes(hasText("Heute bei allen")).assertCountEquals(1)
        onAllNodes(hasText("Alles sortiert", substring = true)).assertCountEquals(0)
    }

    /** A family with nothing open sees nothing on Heute: no headings, no "all done" line. */
    @Test
    fun emptyTodayShowsNothing() = tallPhone {
        showApp(PreviewData.justCreated())
        onAllNodes(hasText("Alles sortiert", substring = true)).assertCountEquals(0)
        onAllNodes(hasText("niemand einen Termin", substring = true)).assertCountEquals(0)
        listOf("Eingang", "Heute bei allen", "Zu tun für dich", "Nächste 7 Tage", "Essen diese Woche").forEach {
            onAllNodes(hasText(it)).assertCountEquals(0)
        }
    }

    /** Klickwege Küche K4, acceptance criterion 2: a suggested dish is planned with two taps from Heute. */
    @Test
    fun suggestedDishIsPlannedWithTwoTapsFromToday() = tallPhone {
        val model = showApp()
        val before = runOnIdle { model.repo.current.meals.count { !it.deleted } }
        // The sample week has nothing planned, so Heute offers one "Essen planen" instead of seven empty cells.
        onNode(hasText("Essen planen") and hasClickAction()).performClick()
        waitForIdle()
        val day = runOnIdle { model.offers.week.sheet.value?.day }
        val dish = runOnIdle { model.offers.week.options().suggested.first().recipe.title }
        onAllNodes(hasText(dish) and hasClickAction() and hasAnyAncestor(isDialog())).onFirst().performClick()
        waitForIdle()
        val meals = runOnIdle { model.repo.current.meals.filter { !it.deleted } }
        assertEquals(before + 1, meals.size, "two taps planned one dish")
        assertEquals(day, meals.maxBy { it.createdMs }.day)
    }
}
