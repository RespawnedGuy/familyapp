package io.github.respawnedguy.familyapp.domain.recipe

import io.github.respawnedguy.familyapp.domain.Stamp
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

/**
 * A dish planned for a day ("Wann soll es das geben?", docs/angebote-und-vorschlaege.md
 * "Essensplan"). Synced like recipes as an extra field older app versions skip; deleting is a newer
 * version with [deleted] set. [day] null means "Ohne Tag".
 */
@Serializable
data class PlannedMeal(
    val id: String,
    val recipeId: String,
    val day: LocalDate? = null,
    val servings: Int,
    val plannedBy: String,
    val createdMs: Long,
    val done: Boolean = false,
    val changedBy: String? = null,
    val deleted: Boolean = false,
    val stamp: Stamp,
)

/** One day of the week strip (docs/gestaltung/klickwege K4): free when no open dish is planned. */
data class WeekDay(val day: LocalDate, val meals: List<PlannedMeal>) {
    val free: Boolean get() = meals.isEmpty()
}

/** Read-only views of the meal plan for "Heute" and "Demnächst"; pure functions. */
object MealPlan {

    /** How many days ahead "Wann?" offers and looks for a free day. */
    const val DAYS_AHEAD = 6

    private fun live(meals: List<PlannedMeal>) = meals.filter { !it.deleted && !it.done }

    /** Dishes for [today], in the order they were planned. */
    fun today(meals: List<PlannedMeal>, today: LocalDate): List<PlannedMeal> =
        live(meals).filter { it.day == today }.sortedBy { it.createdMs }

    /** Dishes from [today] on (and those without a day at the end). */
    fun upcoming(meals: List<PlannedMeal>, today: LocalDate): List<PlannedMeal> =
        live(meals).filter { it.day == null || it.day >= today }
            .sortedWith(compareBy<PlannedMeal, LocalDate?>(nullsLast()) { it.day }.thenBy { it.createdMs })

    /** Recipes already in the plan from [today] on; not suggested again. */
    fun plannedRecipeIds(meals: List<PlannedMeal>, today: LocalDate): Set<String> =
        upcoming(meals, today).map { it.recipeId }.toSet()

    /** Default for "Wann?": the first day from [today] without a planned dish, else today. */
    fun nextFreeDay(meals: List<PlannedMeal>, today: LocalDate): LocalDate {
        val taken = live(meals).mapNotNull { it.day }.toSet()
        return (0..DAYS_AHEAD).map { today.plus(DatePeriod(days = it)) }.firstOrNull { it !in taken } ?: today
    }

    /** The days "Wann?" offers as chips: today and the next [DAYS_AHEAD] days. */
    fun choosableDays(today: LocalDate): List<LocalDate> = (0..DAYS_AHEAD).map { today.plus(DatePeriod(days = it)) }

    /** Today and the next [DAYS_AHEAD] days with their open dishes, for the week strip. */
    fun week(meals: List<PlannedMeal>, today: LocalDate): List<WeekDay> {
        val open = live(meals)
        return choosableDays(today).map { d -> WeekDay(d, open.filter { it.day == d }.sortedBy { it.createdMs }) }
    }

    /**
     * Where the guided sheet goes after a dish or "Überspringen": the first free day after [after]
     * in the week from [today], or null when the week is full. Days skipped before stay free.
     */
    fun nextFreeDayAfter(meals: List<PlannedMeal>, after: LocalDate, today: LocalDate): LocalDate? =
        week(meals, today).firstOrNull { it.free && it.day > after }?.day

    /**
     * Recipes cooked before [today], the latest first: the cooking mode's "gekocht am" or a planned day
     * that has passed (many families plan but never open the cooking mode). "Zuletzt gekocht" in the
     * guided sheet, because suggestions leave these out for three weeks. Deleted recipes never.
     */
    fun recentRecipes(
        meals: List<PlannedMeal>,
        recipes: List<Recipe>,
        today: LocalDate,
        limit: Int = RECENT,
    ): List<Recipe> {
        val planned = meals.filter { !it.deleted && it.day != null && it.day < today }
            .groupBy { it.recipeId }.mapValues { (_, list) -> list.mapNotNull { it.day }.max() }
        val last = recipes.filterNot { it.deleted }.mapNotNull { r ->
            listOfNotNull(r.cookedOn?.takeIf { it <= today }, planned[r.id]).maxOrNull()?.let { r to it }
        }
        val latestFirst = compareByDescending<Pair<Recipe, LocalDate>> { it.second }
            .thenBy { it.first.title.lowercase() }
        return last.sortedWith(latestFirst)
            .map { it.first }.take(limit)
    }

    /** Most recently cooked recipes the sheet lists. */
    const val RECENT = 5
}
