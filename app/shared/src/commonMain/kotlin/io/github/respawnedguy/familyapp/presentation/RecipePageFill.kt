package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.Undo
import io.github.respawnedguy.familyapp.data.WebRecipe
import io.github.respawnedguy.familyapp.data.WebRecipeImport
import io.github.respawnedguy.familyapp.domain.recipe.Recipe
import io.github.respawnedguy.familyapp.domain.recipe.RecipeImport
import io.github.respawnedguy.familyapp.domain.recipe.RecipeSites
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A shared recipe page (Chefkoch, a blog) that came as a link: saved at once with its title, then,
 * where allowed, its schema.org recipe is read in the background and put into the suggestion
 * (05.12.2026). Sites that may not be read keep link and title; the person pastes the text.
 */
internal class RecipePageFill(
    private val repo: FamilyRepository,
    private val show: (String, Undo?) -> Unit,
    private val background: Background,
    private val web: WebRecipeImport?,
) {
    private val store get() = repo.recipeStore

    fun start(recipe: Recipe, url: String, undo: Undo) {
        val fetcher = web
        when {
            !RecipeSites.isRecipePage(url) || fetcher == null -> show(RecipeActions.SHARED_LINK_ONLY, undo)
            !RecipeSites.mayRead(url) -> show(notRead(url), undo)
            else -> {
                show(FETCHING_PAGE, undo)
                background.scope.launch {
                    val result = withContext(background.io) { runCatching { fetcher.fetch(url) }.getOrNull() }
                    fill(recipe, url, result ?: WebRecipe.Failed)
                }
            }
        }
    }

    /** The page's recipe goes in only if nobody touched the suggestion meanwhile. */
    private fun fill(added: Recipe, url: String, result: WebRecipe) {
        val untouched = store.recipe(added.id)?.stamp == added.stamp
        when {
            !untouched -> Unit
            result is WebRecipe.Found -> show(PAGE_FILLED, store.fillSuggestion(added.id, result.draft))
            result == WebRecipe.Refused -> show(PAGE_REFUSED, null)
            result == WebRecipe.NotRead -> show(notRead(url), null)
            result == WebRecipe.NoRecipe -> show(PAGE_WITHOUT_RECIPE, null)
            else -> show(PAGE_FAILED, null)
        }
    }

    private fun notRead(url: String) = "Link als Rezeptvorschlag gespeichert. ${RecipeImport.host(url)} " +
        "wird nicht automatisch ausgelesen. Zutaten bitte im Vorschlag einfügen."

    companion object {
        const val FETCHING_PAGE = "Link als Rezeptvorschlag gespeichert. Lese das Rezept von der Seite …"
        const val PAGE_FILLED = "Rezept von der Seite gelesen. Bitte im Vorschlag prüfen."
        const val PAGE_REFUSED =
            "Die Seite möchte nicht automatisch gelesen werden. Zutaten bitte im Vorschlag einfügen."
        const val PAGE_WITHOUT_RECIPE =
            "Auf der Seite steht kein lesbares Rezept. Zutaten bitte im Vorschlag einfügen."
        const val PAGE_FAILED = "Seite gerade nicht erreichbar. Zutaten bitte im Vorschlag einfügen."
    }
}
