package io.github.respawnedguy.familyapp.domain.recipe

import io.github.respawnedguy.familyapp.domain.Stamp
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MealPlanTest {
    private val fri = LocalDate(2026, 11, 27)
    private val sat = LocalDate(2026, 11, 28)
    private val sun = LocalDate(2026, 11, 29)
    private var n = 0

    private fun meal(day: LocalDate?, recipe: String = "r", done: Boolean = false, deleted: Boolean = false) = PlannedMeal(
        id = "m${n++}", recipeId = recipe, day = day, servings = 4, plannedBy = "me", createdMs = n.toLong(),
        done = done, deleted = deleted, stamp = Stamp(n.toLong(), 0, "d"),
    )

    @Test fun nextFreeDaySkipsPlannedDays() {
        assertEquals(fri, MealPlan.nextFreeDay(emptyList(), fri))
        assertEquals(sun, MealPlan.nextFreeDay(listOf(meal(fri), meal(sat)), fri))
        assertEquals(fri, MealPlan.nextFreeDay(listOf(meal(fri, deleted = true), meal(fri, done = true)), fri))
        val week = MealPlan.choosableDays(fri)
        assertEquals(fri, MealPlan.nextFreeDay(week.map { meal(it) }, fri), "volle Woche: heute")
        assertEquals(MealPlan.DAYS_AHEAD + 1, week.size)
    }

    @Test fun todayAndUpcoming() {
        val yesterday = meal(LocalDate(2026, 11, 26), "old")
        val noDay = meal(null, "later")
        val today = meal(fri, "a")
        val tomorrow = meal(sat, "b")
        val meals = listOf(noDay, tomorrow, yesterday, today, meal(fri, "x", deleted = true))
        assertEquals(listOf("a"), MealPlan.today(meals, fri).map { it.recipeId })
        assertEquals(listOf("a", "b", "later"), MealPlan.upcoming(meals, fri).map { it.recipeId })
        assertEquals(setOf("a", "b", "later"), MealPlan.plannedRecipeIds(meals, fri))
    }

    @Test fun weekShowsSevenDaysWithOpenDishes() {
        val week = MealPlan.week(listOf(meal(sat, "a"), meal(sat, "b", deleted = true), meal(sun, "c", done = true)), fri)
        assertEquals(MealPlan.DAYS_AHEAD + 1, week.size)
        assertEquals(listOf(fri, sat, sun), week.take(3).map { it.day })
        assertEquals(listOf("a"), week[1].meals.map { it.recipeId })
        assertEquals(listOf(true, false, true), week.take(3).map { it.free }, "erledigt oder gelöscht zählt als frei")
    }

    @Test fun nextFreeDayAfterJumpsForwardAndLeavesSkippedDaysFree() {
        val mon = LocalDate(2026, 11, 30)
        assertEquals(sat, MealPlan.nextFreeDayAfter(emptyList(), fri, fri))
        assertEquals(mon, MealPlan.nextFreeDayAfter(listOf(meal(sat), meal(sun)), fri, fri))
        // Friday was skipped and stays free, but the sheet never goes back to it.
        assertEquals(mon, MealPlan.nextFreeDayAfter(listOf(meal(sun)), sat, fri))
        val last = MealPlan.choosableDays(fri).last()
        assertNull(MealPlan.nextFreeDayAfter(emptyList(), last, fri), "Ende der Woche: Blatt schließt")
        val full = MealPlan.choosableDays(fri).map { meal(it) }
        assertNull(MealPlan.nextFreeDayAfter(full, fri, fri))
    }

    private fun recipe(id: String, cookedOn: LocalDate? = null, deleted: Boolean = false) = Recipe(
        id = id, title = id, cookedOn = cookedOn, deleted = deleted, createdMs = 0, createdBy = "me",
        stamp = Stamp(0, 0, "d"),
    )

    @Test fun recentRecipesFromCookingModeAndPastPlanLatestFirst() {
        val tue = LocalDate(2026, 11, 24)
        val wed = LocalDate(2026, 11, 25)
        val recipes = listOf(
            recipe("old"), recipe("pasta"), recipe("cooked", cookedOn = LocalDate(2026, 11, 26)),
            recipe("never"), recipe("today"), recipe("gone", cookedOn = wed, deleted = true),
        )
        val meals = listOf(
            meal(tue, "old"), meal(wed, "pasta"), meal(tue, "pasta"), meal(fri, "today"), meal(wed, "never", deleted = true),
        )
        assertEquals(listOf("cooked", "pasta", "old"), MealPlan.recentRecipes(meals, recipes, fri).map { it.id })
        assertEquals(listOf("cooked"), MealPlan.recentRecipes(meals, recipes, fri, limit = 1).map { it.id })
    }
}
