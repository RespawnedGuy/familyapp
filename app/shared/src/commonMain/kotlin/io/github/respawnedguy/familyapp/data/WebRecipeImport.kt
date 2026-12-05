package io.github.respawnedguy.familyapp.data

import io.github.respawnedguy.familyapp.data.offers.HttpAnswer
import io.github.respawnedguy.familyapp.data.offers.MarketHttp
import io.github.respawnedguy.familyapp.domain.recipe.RecipeDraft
import io.github.respawnedguy.familyapp.domain.recipe.RecipeJsonLd
import io.github.respawnedguy.familyapp.domain.recipe.RecipeSites
import io.github.respawnedguy.familyapp.domain.recipe.RobotsTxt

/** What reading a shared recipe page brought. */
sealed interface WebRecipe {
    data class Found(val draft: RecipeDraft) : WebRecipe

    /** The page was read, but it carries no schema.org recipe (or one without ingredients). */
    data object NoRecipe : WebRecipe

    /** The site says no: robots.txt, HTTP 401/403/429 or a bot check. Never worked around. */
    data object Refused : WebRecipe

    /** Not allowed by the app's own rules ([RecipeSites.mayRead]): nothing was fetched. */
    data object NotRead : WebRecipe

    /** Network, timeout, redirect, server error: the person can paste the text instead. */
    data object Failed : WebRecipe
}

/**
 * Reads a shared recipe page once, on the phone, the way the site publishes it for machines:
 * robots.txt first, then one plain request for the page, then its schema.org/Recipe block
 * (docs/kochbibliothek.md "Erfassen"). Same honest client as the weekly offers: labelled as this app,
 * no cookies, no redirects, size limit, no browser engine (Nils, 27.11.2026). Blocking: off the main thread.
 */
class WebRecipeImport(private val http: MarketHttp) {

    fun fetch(url: String): WebRecipe {
        if (!RecipeSites.mayRead(url)) return WebRecipe.NotRead
        // mayRead allows only "https://" plus a plain host name, so this split is safe.
        val rest = url.substringAfter("://")
        val origin = "https://" + rest.substringBefore('/').substringBefore('?').substringBefore('#')
        val path = "/" + rest.substringAfter('/', "").substringBefore('#')
        return when (val robots = http.get("$origin/robots.txt", MarketHttp.Kind.HTML)) {
            is HttpAnswer.Refused -> WebRecipe.Refused
            // RFC 9309: robots.txt missing (4xx) means no rules; unreachable (5xx, network) means stop.
            is HttpAnswer.Failed -> if (robots.reason.startsWith("HTTP 4")) page(url) else WebRecipe.Failed
            is HttpAnswer.Ok -> if (RobotsTxt.allows(robots.text, path)) page(url) else WebRecipe.Refused
        }
    }

    private fun page(url: String): WebRecipe = when (val answer = http.get(url, MarketHttp.Kind.HTML)) {
        is HttpAnswer.Refused -> WebRecipe.Refused
        is HttpAnswer.Failed -> WebRecipe.Failed
        is HttpAnswer.Ok -> RecipeJsonLd.parse(answer.text, url)?.takeIf { !it.needsText }
            ?.let { WebRecipe.Found(it) } ?: WebRecipe.NoRecipe
    }
}
