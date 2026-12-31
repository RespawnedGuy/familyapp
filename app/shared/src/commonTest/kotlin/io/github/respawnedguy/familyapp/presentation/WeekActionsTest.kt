package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.InMemoryTextStore
import io.github.respawnedguy.familyapp.domain.MemberKind
import io.github.respawnedguy.familyapp.domain.recipe.MealPlan
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class WeekPlatform : PlatformServices {
    override val speech: SpeechInput? = null
    override fun elapsedMs() = 0L
    override fun reducedMotion() = false
    override fun takePhoto(onResult: (PhotoResult) -> Unit) = onResult(PhotoResult.Cancelled)
    override fun pickBackupFolder(onResult: (String?) -> Unit) = onResult(null)
    override fun writeBackup(folder: String, backup: BackupContent): String? = null
    override fun readBackup(folder: String, code: String?): RestoreRead = RestoreRead.Failed("leer")
    override fun newRecoveryCode() = "ABCD-EFGH-JKMN-PQRS-TVWX"
    override fun requestNotificationPermission() = Unit
    override fun describeFolder(folder: String) = folder
}

/**
 * Klickwege Küche stage 2 (K4): week strip and guided planning. Every public call the screen makes on
 * a tap is counted as one tap, so the acceptance criteria are checked here: a suggested dish in two
 * taps from Heute, five evenings in at most six.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WeekActionsTest {
    private val friday = LocalDate(2026, 12, 4)
    private var ids = 0
    private var taps = 0

    private fun TestScope.model(): AppModel {
        val repo = FamilyRepository(
            InMemoryTextStore(), backgroundScope, UnconfinedTestDispatcher(testScheduler),
            { testScheduler.currentTime }, { friday }, { "id${ids++}" },
        )
        return AppModel(repo, WeekPlatform(), backgroundScope, { friday }, UnconfinedTestDispatcher(testScheduler))
            .apply { createFamily("Nils") }
    }

    /** December: kale, cabbage and leek are in season, so these are suggested without any market. */
    private fun AppModel.seasonalLibrary(count: Int) {
        listOf("Grünkohl", "Rotkohl", "Rosenkohl", "Wirsing", "Lauch", "Feldsalat", "Pastinaken").take(count).forEach {
            kitchen.recipes.createFromText("$it-Pfanne für 4 Personen\nZutaten:\n500 g $it\n2 Zwiebeln\nZubereitung:\n1. Garen.")
        }
        kitchen.close()
    }

    private fun AppModel.tapDay(index: Int) {
        taps++
        offers.week.open(offers.week.week()[index])
    }

    private fun AppModel.tapFirstSuggestion() {
        taps++
        offers.week.choose(offers.week.options().suggested.first())
    }

    @Test
    fun suggestedDishIsPlannedWithTwoTapsFromToday() = runTest {
        val m = model()
        m.seasonalLibrary(1)
        m.tapDay(0)
        assertEquals(friday, m.offers.week.sheet.value?.day)
        m.tapFirstSuggestion()
        assertEquals(2, taps)
        val meal = m.repo.current.meals.single()
        assertEquals(friday, meal.day)
        assertEquals(2, meal.servings, "family of one: preset is two, never one")
        assertTrue(m.repo.current.shopping.any { it.name == "Grünkohl" }, "ingredients on the list")
        assertTrue(m.feedback.value?.undo != null, "undo on the feedback bar")
        assertNull(m.offers.week.sheet.value?.takeIf { it.day == friday }, "sheet left today")
    }

    @Test
    fun fiveEveningsTakeSixTaps() = runTest {
        val m = model()
        m.seasonalLibrary(7)
        m.tapDay(0)
        repeat(5) { m.tapFirstSuggestion() }
        assertEquals(6, taps)
        val days = m.repo.current.meals.map { it.day }
        assertEquals((0..4).map { friday.plus(DatePeriod(days = it)) }, days)
        assertEquals(5, m.repo.current.meals.map { it.recipeId }.distinct().size, "no dish twice")
        // The sheet waits on the sixth day; closing it is no part of planning.
        assertEquals(friday.plus(DatePeriod(days = 5)), m.offers.week.sheet.value?.day)
        assertEquals(5, m.offers.week.week().count { !it.free })
    }

    @Test
    fun skipLeavesTheDayFreeAndTheEndOfTheWeekClosesTheSheet() = runTest {
        val m = model()
        m.seasonalLibrary(2)
        m.tapDay(0)
        assertTrue(m.offers.week.canSkip)
        m.offers.week.skip()
        assertEquals(friday.plus(DatePeriod(days = 1)), m.offers.week.sheet.value?.day)
        m.tapFirstSuggestion()
        assertTrue(m.offers.week.week()[0].free, "skipped day stays free")
        m.tapDay(MealPlan.DAYS_AHEAD)
        assertEquals(false, m.offers.week.canSkip, "no day left to skip to")
        m.tapFirstSuggestion()
        assertNull(m.offers.week.sheet.value, "nothing free after the last day")
    }

    @Test
    fun plannedDayOpensMoveAndRemove() = runTest {
        val m = model()
        m.seasonalLibrary(1)
        m.tapDay(0)
        m.tapFirstSuggestion()
        m.offers.week.close()
        m.tapDay(0)
        assertNull(m.offers.week.sheet.value)
        assertEquals(m.repo.current.meals.single().id, m.offers.plan.sheet.value?.mealId)
    }

    @Test
    fun searchFindsAnyRecipeAndOneWithoutServingsIsOneBatch() = runTest {
        val m = model()
        m.addMember("Lisa", MemberKind.ADULT)
        m.addMember("Ben", MemberKind.CHILD)
        m.kitchen.recipes.createFromText("Nudeln mit Pesto\nZutaten:\n500 g Nudeln\n1 Glas Pesto\nZubereitung:\n1. Kochen.")
        m.kitchen.close()
        m.tapDay(0)
        assertEquals(3, m.offers.week.sheet.value?.servings, "preset: the family's size")
        val options = m.offers.week.options()
        assertTrue(options.suggested.isEmpty())
        assertTrue(options.found.isEmpty(), "no search, no hits")
        m.offers.week.setQuery("pesto")
        val hit = m.offers.week.options().found.single()
        m.offers.week.choose(hit)
        assertEquals(1, m.repo.current.meals.single().servings)
        assertEquals("", m.offers.week.sheet.value?.query, "the next day starts without the old search")
    }

    @Test
    fun recentlyCookedDishesAreOffered() = runTest {
        val m = model()
        m.kitchen.recipes.createFromText("Pfannkuchen für 4 Personen\nZutaten:\n200 g Mehl\n3 Eier\nZubereitung:\n1. Backen.")
        val id = m.repo.current.recipes.single().id
        m.repo.recipeStore.markCooked(id)
        m.kitchen.close()
        m.tapDay(1)
        assertEquals(listOf(id), m.offers.week.options().recent.map { it.recipe.id })
    }

    @Test
    fun undoInTheSheetTakesTheDishBackAndReturnsToItsDay() = runTest {
        val m = model()
        m.seasonalLibrary(2)
        m.tapDay(0)
        m.tapFirstSuggestion()
        val planned = assertNotNull(m.offers.week.sheet.value?.last)
        assertEquals(friday, planned.day)
        assertTrue("Pfanne" in planned.title, planned.title)
        m.offers.week.undoLast()
        assertTrue(m.offers.week.week()[0].free, "out of the plan")
        assertTrue(m.repo.current.shopping.none { !it.deleted }, "off the list")
        assertEquals(friday, m.offers.week.sheet.value?.day)
        assertNull(m.offers.week.sheet.value?.last)
    }

    @Test
    fun backClosesTheGuidedSheet() = runTest {
        val m = model()
        m.seasonalLibrary(1)
        m.tapDay(0)
        assertTrue(m.handleBack())
        assertNull(m.offers.week.sheet.value)
    }

    @Test
    fun planOnTheRecipePageOpensTheSheetWithTheNextFreeDay() = runTest {
        val m = model()
        m.seasonalLibrary(2)
        m.tapDay(0)
        m.tapFirstSuggestion()
        m.offers.week.close()
        val other = m.repo.current.recipes.first { r -> m.repo.current.meals.none { it.recipeId == r.id } }
        m.offers.plan.openFor(other)
        val sheet = assertNotNull(m.offers.plan.sheet.value)
        assertEquals(friday.plus(DatePeriod(days = 1)), sheet.day)
        assertTrue(sheet.offerNotes.isEmpty(), "no market chosen, no offer notes")
        m.offers.plan.confirm()
        assertEquals(2, m.repo.current.meals.size)
    }
}
