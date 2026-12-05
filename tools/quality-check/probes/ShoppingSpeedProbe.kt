import io.github.respawnedguy.familyapp.data.offers.MarketSnapshot
import io.github.respawnedguy.familyapp.data.offers.MarketStatus
import io.github.respawnedguy.familyapp.data.offers.OfferCache
import io.github.respawnedguy.familyapp.domain.Stamp
import io.github.respawnedguy.familyapp.domain.offers.Chain
import io.github.respawnedguy.familyapp.domain.offers.MarketAssignment
import io.github.respawnedguy.familyapp.domain.offers.Offer
import io.github.respawnedguy.familyapp.domain.offers.OfferList
import io.github.respawnedguy.familyapp.domain.offers.ShoppingPlace
import io.github.respawnedguy.familyapp.domain.offers.Suggestions
import io.github.respawnedguy.familyapp.domain.recipe.Ingredient
import io.github.respawnedguy.familyapp.domain.recipe.Recipe
import io.github.respawnedguy.familyapp.domain.recipe.RecipeStatus
import io.github.respawnedguy.familyapp.domain.recipe.ShoppingEntry
import io.github.respawnedguy.familyapp.domain.recipe.ShoppingList
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

/**
 * Speed of what "Heute" and Familie › Einkauf compute on every draw (thread "App-Start und
 * Einkaufsliste beschleunigen", 05.12.2026). Made-up but realistically sized data: five markets with
 * about 1,200 offers, 30 recipes, 25 things on the list. Prints one line per view; the numbers are
 * JVM desktop times, a phone is several times slower. Before the fix one Heute draw took about 2 s
 * here (each offer title split and stemmed again for every line and ingredient), after it about 11 ms.
 * Fails above [BUDGET], far above today's value, so only a real step back trips it, not a slow runner.
 */
class ShoppingSpeedProbe {
    private companion object {
        val BUDGET = 250.milliseconds
    }

    private val today = LocalDate(2026, 12, 3)
    private val stamp = Stamp(0, 0, "d")

    private val products = listOf(
        "Rinderhackfleisch", "Hähnchenbrustfilet", "Zwiebeln", "Kartoffeln", "Möhren", "Paprika", "Tomaten",
        "Gurke", "Eisbergsalat", "Brokkoli", "Blumenkohl", "Grünkohl", "Lauch", "Champignons", "Äpfel", "Bananen",
        "Orangen", "Butter", "Sahne", "Milch", "Gouda", "Mozzarella", "Erdbeer-Joghurt", "Kräuterquark",
        "Spaghetti", "Penne", "Reis", "Mehl", "Zucker", "Eier", "Lachsfilet", "Schweinenacken", "Bratwurst",
        "Kaffee", "Schokolade", "Chips", "Apfelsaft", "Mineralwasser", "Tomatensauce", "Pesto", "Toastbrot",
    )
    private val prefixes = listOf("Deutsche", "Bio", "Frische", "Italienische", "Gut & Günstig", "Feine", "")
    private val sizes = listOf("500 g", "1 kg", "250 g", "Stück", "400 g Packung", "1 l Flasche", "2 kg Netz")

    private fun offers(perMarket: Map<Chain, Int>): List<Offer> = perMarket.flatMap { (chain, n) ->
        (0 until n).map { i ->
            val title = "${prefixes[i % prefixes.size]} ${products[(i * 7 + chain.ordinal) % products.size]} " +
                "${sizes[i % sizes.size]} Nr$i"
            Offer(
                chain, title.trim(), priceCents = 99 + i % 500, oldPriceCents = 199 + i % 500, savingPercent = i % 40,
                validFrom = LocalDate(2026, 11, 30), validUntil = LocalDate(2026, 12, 6),
            )
        }
    }

    private fun recipes(n: Int): List<Recipe> = (0 until n).map { r ->
        val ingredients = (0 until 9).map { k ->
            val name = products[(r * 3 + k * 5) % products.size]
            Ingredient(text = "200 g $name", amount = 200.0, unit = "g", name = name)
        }
        Recipe(
            id = "r$r", title = "Rezept $r", ingredients = ingredients, status = RecipeStatus.CONFIRMED,
            createdMs = 0, createdBy = "m0", stamp = stamp,
        )
    }

    private fun shopping(n: Int): List<ShoppingEntry> = (0 until n).map { i ->
        ShoppingEntry(id = "s$i", name = products[(i * 11) % products.size], createdMs = 0, createdBy = "m0", stamp = stamp)
    }

    private fun time(rounds: Int, block: () -> Unit): Duration {
        repeat(3) { block() } // warm-up: JIT, class loading
        return measureTime { repeat(rounds) { block() } } / rounds
    }

    @Test fun probe() {
        val markets = mapOf(
            Chain.ALDI_SUED to 120, Chain.KAUFLAND to 400, Chain.LIDL to 150, Chain.PENNY to 250, Chain.NETTO to 300,
        )
        val all = offers(markets)
        val place = ShoppingPlace(label = "Zuhause", postcode = "80331", chains = markets.keys.map { it.name }, stamp = stamp)
        val recipes = recipes(30)
        val entries = shopping(25)

        // What Heute and the tab Einkauf ask for per draw (see rememberTodayMeals, ShoppingTab, MealsCard).
        fun board() = MarketAssignment.group(
            ShoppingList.view(entries).open, place, MarketAssignment.validToday(all, today),
        )
        fun suggest() = Suggestions.recipes(recipes, all, today)
        fun produce() = Suggestions.ingredients(all, today)

        val board = time(5) { board() }
        val suggest = time(5) { suggest() }
        val produce = time(5) { produce() }
        val list = time(5) { OfferList.byMarket(all, today, "") }
        println("SPEED offers=${all.size} recipes=${recipes.size} list=${entries.size}")
        println("SPEED board=$board suggestions=$suggest produce=$produce offerList=$list")
        val heute = board + suggest
        println("SPEED heuteFrame≈$heute einkaufFrame≈${board + suggest + produce + list}")
        assertTrue(heute < BUDGET, "Heute braucht $heute je Berechnung (Grenze $BUDGET)")

        val cache = OfferCache(markets.keys.map { c ->
            MarketSnapshot(c, 0, today, MarketStatus.OK, all.filter { it.chain == c })
        })
        val store = io.github.respawnedguy.familyapp.data.InMemoryTextStore()
        OfferCache.save(store, cache)
        val load = time(5) { OfferCache.load(store) }
        val save = time(5) { OfferCache.save(store, cache) }
        println("SPEED offerCacheKB=${(store.text?.length ?: 0) / 1024} load=$load save=$save")
    }
}
