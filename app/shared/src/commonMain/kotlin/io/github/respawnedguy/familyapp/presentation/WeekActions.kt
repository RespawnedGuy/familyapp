package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.Undo
import io.github.respawnedguy.familyapp.data.offers.OfferCache
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.offers.RecipeSuggestion
import io.github.respawnedguy.familyapp.domain.recipe.MealPlan
import io.github.respawnedguy.familyapp.domain.recipe.Recipe
import io.github.respawnedguy.familyapp.domain.recipe.RecipeViews
import io.github.respawnedguy.familyapp.domain.recipe.WeekDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate

/**
 * The guided sheet "Was gibt's am …?" (docs/gestaltung/klickwege K4) for one free [day]. [servings]
 * is preset (last used on this phone, else the family's size) and applies to every dish chosen in
 * this run; [query] searches the whole library.
 */
data class DaySheet(val day: LocalDate, val servings: Int, val query: String = "", val last: PlannedNow? = null)

/** The dish just planned in this run, shown in the sheet with "Rückgängig" (the feedback bar is behind it). */
data class PlannedNow(val title: String, val day: LocalDate)

/** A dish the sheet offers; [why] is the first reason of a suggestion ("Hackfleisch bei Lidl −24 %"). */
data class DayOption(val recipe: Recipe, val why: String? = null, val offerNotes: Map<String, String> = emptyMap())

/** What the sheet lists: suggestions by offer and season, recently cooked, search hits. */
data class DayOptions(val suggested: List<DayOption>, val recent: List<DayOption>, val found: List<DayOption>) {
    val isEmpty: Boolean get() = suggested.isEmpty() && recent.isEmpty() && found.isEmpty()
}

/**
 * Week strip and guided planning (K4). A free day opens [sheet]; one tap on a dish plans it, puts its
 * ingredients on the list (their market follows from the offers, K2) and moves the sheet to the next
 * free day, so five evenings take six taps. "Überspringen" leaves a day free. A day with a dish opens
 * the known sheet "Wann? / Für wie viele?" to move or remove it.
 */
class WeekActions internal constructor(
    private val repo: FamilyRepository,
    private val kitchen: KitchenModel,
    private val suggestions: SuggestionActions,
    private val plan: PlanActions,
) {
    private val _sheet = MutableStateFlow<DaySheet?>(null)
    val sheet: StateFlow<DaySheet?> = _sheet.asStateFlow()

    private var lastUndo: Undo? = null

    fun week(data: FamilyData = repo.current): List<WeekDay> = MealPlan.week(data.meals, repo.day())

    /** A tap on a day of the strip: free → the guided sheet, planned → move or remove its first dish. */
    fun open(day: WeekDay) {
        val meal = day.meals.firstOrNull()
        if (meal != null) {
            plan.openPlanned(meal)
        } else {
            lastUndo = null
            _sheet.value = DaySheet(day.day, presetServings())
        }
    }

    /** At most [MAX_EACH] per part; a dish appears only once, suggestions first. */
    fun options(data: FamilyData = repo.current, cache: OfferCache? = null): DayOptions {
        val s = _sheet.value ?: return DayOptions(emptyList(), emptyList(), emptyList())
        val today = repo.day()
        val cards = if (cache == null) suggestions.recipes(data) else suggestions.recipes(data, cache)
        val suggested = cards.take(MAX_EACH).map(::option)
        val planned = MealPlan.plannedRecipeIds(data.meals, today)
        val shown = suggested.map { it.recipe.id }.toSet()
        val recent = MealPlan.recentRecipes(data.meals, data.recipes, today, limit = Int.MAX_VALUE)
            .filter { it.id !in shown && it.id !in planned }.take(MAX_EACH).map { DayOption(it) }
        val found = if (s.query.isBlank()) {
            emptyList()
        } else {
            val byId = cards.associateBy { it.recipe.id }
            RecipeViews.library(data.recipes, s.query).take(MAX_FOUND)
                .map { r -> byId[r.id]?.let(::option) ?: DayOption(r) }
        }
        return DayOptions(suggested, recent, found)
    }

    /** A dish tapped: planned for the sheet's day, ingredients on the list, then on to the next free day. */
    fun choose(option: DayOption) {
        val s = _sheet.value ?: return
        val recipe = option.recipe
        // A recipe without servings is planned as one batch, never multiplied by the number of people.
        val servings = if (RecipeViews.remembers(recipe)) s.servings else RecipeViews.MIN_SERVINGS
        lastUndo = kitchen.shopping.planAndAdd(recipe, s.day, servings, option.offerNotes)
        val next = MealPlan.nextFreeDayAfter(repo.current.meals, s.day, repo.day())
        _sheet.value = next?.let { s.copy(day = it, query = "", last = PlannedNow(recipe.title, s.day)) }
    }

    /** "Rückgängig" in the sheet: the dish leaves plan and list, the sheet goes back to its day. */
    fun undoLast() {
        val s = _sheet.value ?: return
        val last = s.last ?: return
        lastUndo?.let(repo::undo)
        lastUndo = null
        _sheet.value = s.copy(day = last.day, last = null)
    }

    /** False on the last free day: "Überspringen" would only close the sheet, like "Fertig". */
    val canSkip: Boolean
        get() = _sheet.value?.let { MealPlan.nextFreeDayAfter(repo.current.meals, it.day, repo.day()) } != null

    /** "Überspringen": this day stays free, the sheet goes to the next free one or closes. */
    fun skip() {
        val s = _sheet.value ?: return
        val next = MealPlan.nextFreeDayAfter(repo.current.meals, s.day, repo.day())
        _sheet.value = next?.let { s.copy(day = it, query = "", last = null) }
    }

    fun setServings(servings: Int) {
        val people = servings.coerceIn(RecipeViews.MIN_SERVINGS, RecipeViews.MAX_SERVINGS)
        _sheet.value = _sheet.value?.copy(servings = people)
    }

    fun setQuery(query: String) {
        _sheet.value = _sheet.value?.copy(query = query.take(MAX_QUERY))
    }

    fun close() {
        _sheet.value = null
        lastUndo = null
    }

    private fun presetServings(): Int = repo.current.settings.lastServings
        ?: repo.current.members.size.coerceIn(RecipeViews.MIN_SERVINGS + 1, RecipeViews.MAX_SERVINGS)

    internal companion object {
        const val MAX_EACH = 5
        const val MAX_FOUND = 10

        /** A search is a few words; longer input is cut (nothing leaves the phone). */
        const val MAX_QUERY = 60

        fun option(s: RecipeSuggestion) = DayOption(s.recipe, s.reasons.firstOrNull(), notes(s))

        /** "bei Aldi Süd, 1,69 €" per ingredient, as the plan sheet writes it to the list (Empfehlung 12). */
        fun notes(s: RecipeSuggestion): Map<String, String> =
            s.offers.associate { it.ingredient.key to OffersModel.offerNote(it.offer) }
    }
}
