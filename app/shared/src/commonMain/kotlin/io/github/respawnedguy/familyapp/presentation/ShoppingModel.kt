package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.Undo
import io.github.respawnedguy.familyapp.data.plus
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.GermanDateParser
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.domain.TimeParser
import io.github.respawnedguy.familyapp.domain.offers.Chain
import io.github.respawnedguy.familyapp.domain.offers.MarketAssignment
import io.github.respawnedguy.familyapp.domain.offers.MarketChoice
import io.github.respawnedguy.familyapp.domain.offers.MarketGroup
import io.github.respawnedguy.familyapp.domain.offers.MarketPick
import io.github.respawnedguy.familyapp.domain.offers.MarketReason
import io.github.respawnedguy.familyapp.domain.offers.Offer
import io.github.respawnedguy.familyapp.domain.offers.OfferList
import io.github.respawnedguy.familyapp.domain.recipe.IngredientKey
import io.github.respawnedguy.familyapp.domain.recipe.NewEntry
import io.github.respawnedguy.familyapp.domain.recipe.Recipe
import io.github.respawnedguy.familyapp.domain.recipe.RecipeViews
import io.github.respawnedguy.familyapp.domain.recipe.ShoppingCaptureRule
import io.github.respawnedguy.familyapp.domain.recipe.ShoppingEntry
import io.github.respawnedguy.familyapp.domain.recipe.ShoppingLine
import io.github.respawnedguy.familyapp.domain.recipe.ShoppingList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** A capture that went onto the shopping list instead of the inbox (K1): what to say, how to take it back. */
data class CapturedShopping(val message: String, val undo: Undo)

/**
 * The list as the tab Einkauf shows it (docs/gestaltung/klickwege K3): open lines grouped by market,
 * basics as "Hast du noch …?", ticked lines below. [atMarket] set: only that market's group.
 */
data class ShoppingBoard(
    val groups: List<MarketGroup>,
    val ask: List<ShoppingLine>,
    val checked: List<ShoppingLine>,
    val atMarket: Chain? = null,
) {
    val open: Int get() = groups.sumOf { it.lines.size }
    val isEmpty: Boolean get() = groups.isEmpty() && ask.isEmpty() && checked.isEmpty()

    /** "Ich bin bei …": only [at]'s lines; null keeps all. Cheap, so the whole board is matched only once. */
    fun only(at: Chain?): ShoppingBoard =
        if (at == null) copy(atMarket = null) else copy(groups = groups.filter { it.chain == at }, atMarket = at)
}

/** The shared shopping list: from recipes, typed, spoken, ticked, cleared after shopping. */
class ShoppingActions internal constructor(
    private val repo: FamilyRepository,
    private val nav: KitchenModel,
    private val show: (String, Undo?) -> Unit,
    /** Where each line is bought; also names the market in the capture's feedback. */
    val markets: MarketActions,
) {
    private val store get() = repo.shoppingStore

    /** Erfassen → list (K1), and "Auf die Einkaufsliste" on unsure inbox cards. */
    val captures = CaptureToList(repo, show, markets)

    /** All ingredients at the chosen servings; basics (salt, oil) come as "Hast du noch …?". */
    fun addRecipe(recipe: Recipe) {
        repo.rememberServings(recipe, nav.servings.value)
        val entries = ShoppingList.fromRecipe(recipe, RecipeViews.factor(recipe, nav.servings.value))
        if (entries.isEmpty()) {
            show(NOTHING_TO_BUY, null)
            return
        }
        val undo = store.addEntries(entries, recipe.id)
        val asks = entries.count { it.ask }
        val message = if (asks == 0) {
            "${entries.size} Zutaten auf der Einkaufsliste."
        } else {
            "${entries.size - asks} Zutaten auf der Einkaufsliste, $asks als Frage „Hast du noch …?“."
        }
        show(message, undo)
    }

    /**
     * A suggestion tapped, "Wann?" and "Für wie viele?" answered (docs/angebote-und-vorschlaege.md
     * "Ablauf"): the ingredients go on the list and the dish into the plan, one undo for both.
     */
    fun planAndAdd(recipe: Recipe, day: LocalDate?, servings: Int, offers: Map<String, String> = emptyMap()): Undo {
        val people = servings.coerceIn(RecipeViews.MIN_SERVINGS, RecipeViews.MAX_SERVINGS)
        repo.rememberServings(recipe, people)
        val entries = ShoppingList.fromRecipe(recipe, RecipeViews.factor(recipe, people))
        val undo = repo.mealStore.plan(recipe.id, day, people) + store.addEntries(entries, recipe.id, offers)
        show(planMessage(recipe.title, day, people, entries.size, repo.day()), undo)
        return undo
    }

    /** "Milch und Klopapier" or "2 l Milch, Eier": every part becomes its own line. */
    fun addTyped(text: String) {
        val entries = ShoppingList.splitTyped(text)
        if (entries.isNotEmpty()) store.addEntries(entries)
    }

    /**
     * "Auf die Liste" on an offer under Familie › Einkauf: the product as it is called in the leaflet,
     * with market and price beside it (Empfehlung 12), undo on the feedback bar. Market text enters
     * the synced family data only on a tap and never longer than [MAX_OFFER_NAME] (threat model AN-8).
     * The person chose this product at this market, so the line stays there (K2).
     */
    fun addOffer(offer: Offer) {
        val name = offer.title.trim().take(MAX_OFFER_NAME).trim()
        if (name.isEmpty()) return
        val undo = store.addEntries(
            listOf(NewEntry(name, null, null, ask = false)),
            offers = mapOf(IngredientKey.of(name) to OffersModel.offerNote(offer)),
            market = offer.chain,
        )
        show("„$name“ steht auf der Einkaufsliste.", undo)
    }

    /** Names of the lines still to buy, lower case, so an offer already on the list says so. */
    fun openNames(entries: List<ShoppingEntry> = repo.current.shopping): Set<String> =
        entries.filter { !it.deleted && !it.checked && !it.ask }.map { it.name.trim().lowercase() }.toSet()

    fun toggle(line: ShoppingLine) {
        store.setChecked(line.entryIds, !line.checked)
    }

    fun needIt(line: ShoppingLine) {
        store.needIt(line.entryIds)
    }

    fun remove(line: ShoppingLine) = show("${line.name} entfernt.", store.remove(line.entryIds))

    fun clearChecked() = show(CLEARED, store.clearChecked())

    companion object {
        const val NOTHING_TO_BUY = "Dieses Rezept hat keine Zutaten zum Einkaufen."
        const val CLEARED = "Abgehakte Einträge entfernt."

        /** Same limit as the market parsers (AN-2), checked again where the text enters the family data. */
        const val MAX_OFFER_NAME = 160

        /** The capture's feedback names at most this many things, then "und 4 weitere". */
        private const val NAMED_IN_FEEDBACK = 4

        private val WEEKDAYS = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

        /** "Heute", "Morgen" or the weekday ("Do"); null day: "ohne Tag". */
        fun dayLabel(day: LocalDate?, today: LocalDate): String = when {
            day == null -> "ohne Tag"
            day == today -> "heute"
            day == today.plus(DatePeriod(days = 1)) -> "morgen"
            else -> WEEKDAYS[day.dayOfWeek.ordinal]
        }

        fun planMessage(title: String, day: LocalDate?, servings: Int, count: Int, today: LocalDate): String {
            val people = if (servings == 1) "1 Person" else "$servings Personen"
            val list = if (count == 1) "1 Zutat auf der Liste" else "$count Zutaten auf der Liste"
            return "$title: ${dayLabel(day, today)}, $people, $list."
        }

        /** "Auf der Einkaufsliste: Milch (Lidl 0,99 €), Eier (Aldi Süd), Backpapier." */
        fun capturedMessage(where: List<Pair<String, MarketPick?>>): String {
            val named = where.take(NAMED_IN_FEEDBACK).joinToString(", ") { (name, pick) ->
                pick?.let { "$name (${MarketActions.shortLabel(it)})" } ?: name
            }
            val more = where.size - NAMED_IN_FEEDBACK
            return "Auf der Einkaufsliste: $named" + (if (more > 0) " und $more weitere." else ".")
        }
    }
}

/**
 * Erfassen understands shopping (docs/gestaltung/klickwege K1): a capture the rule reads as shopping
 * goes onto the list; an unsure one stays in the inbox and its card offers "Auf die Einkaufsliste".
 */
class CaptureToList internal constructor(
    private val repo: FamilyRepository,
    private val show: (String, Undo?) -> Unit,
    private val markets: MarketActions,
) {
    private val dates = GermanDateParser()
    private val times = TimeParser()

    /**
     * Erfassen understands shopping (K1): "Milch, Eier und Backpapier" becomes three lines, each with
     * its market, without a further tap. Null: the rule is unsure ([looksLikeTask]: a name, date or
     * time was found), the capture goes to the inbox as before.
     */
    fun fromCapture(text: String, looksLikeTask: Boolean): CapturedShopping? {
        val data = repo.current
        val capture = ShoppingCaptureRule.read(text, ShoppingCaptureRule.knownKeys(data.recipes), looksLikeTask)
            ?: return null
        val undo = repo.shoppingStore.addEntries(capture.entries)
        val where = capture.entries.map { e -> e.name to markets.pickFor(e.name, data) }
        return CapturedShopping(ShoppingActions.capturedMessage(where), undo)
    }

    /** The inbox card may offer "Auf die Einkaufsliste": a task without photo that mentions shopping. */
    fun canMove(item: Item): Boolean {
        val plainTask = item.status == ItemStatus.INBOX && item.photoPath == null && !item.isEvent
        val known = ShoppingCaptureRule.knownKeys(repo.current.recipes)
        return plainTask && ShoppingCaptureRule.mentionsShopping(item.title, known)
    }

    /** "Auf die Einkaufsliste" on an inbox card: the card goes, its parts go on the list; one undo for both. */
    fun move(item: Item) {
        val drop = dates.find(item.title, repo.day()).map { it.phrase } + times.find(item.title).map { it.phrase }
        val entries = ShoppingCaptureRule.fromTask(item.title, drop)
        if (entries.isEmpty()) return
        val undo = repo.delete(item.id) + repo.shoppingStore.addEntries(entries)
        val data = repo.current
        show(ShoppingActions.capturedMessage(entries.map { it.name to markets.pickFor(it.name, data) }), undo)
    }
}

/**
 * Market per line (docs/gestaltung/klickwege K2, K3): the list grouped by market, "Wo kaufen?" with
 * prices, the Stammmarkt, and "Ich bin bei …" (only this market's lines, per phone, not synced).
 */
class MarketActions internal constructor(
    private val repo: FamilyRepository,
    private val show: (String, Undo?) -> Unit,
    /** Offers of the chosen markets on this phone (cache), whatever their dates. */
    private val offers: () -> List<Offer>,
) {
    private val _atMarket = MutableStateFlow<Chain?>(null)
    val atMarket: StateFlow<Chain?> = _atMarket.asStateFlow()

    private fun today(all: List<Offer>) = MarketAssignment.validToday(all, repo.day())

    /** The whole list for the tab Einkauf; [all] are the cached offers the screen already holds. */
    fun board(
        data: FamilyData = repo.current,
        all: List<Offer> = offers(),
        at: Chain? = _atMarket.value,
    ): ShoppingBoard {
        val view = ShoppingList.view(data.shopping)
        val groups = MarketAssignment.group(view.open, data.place, today(all))
        return ShoppingBoard(groups, view.ask, view.checked).only(at)
    }

    /** Market for a thing about to go on the list (the capture's feedback names it). */
    internal fun pickFor(name: String, data: FamilyData): MarketPick? {
        val key = IngredientKey.of(name)
        val line = ShoppingLine(key, name, null, emptyList(), emptySet(), checked = false, ask = false)
        return MarketAssignment.pick(line, data.place, today(offers()))
    }

    /** "Wo kaufen?": every chosen market, the ones with an offer for this line first, cheapest first. */
    fun choices(line: ShoppingLine, data: FamilyData = repo.current): List<MarketChoice> =
        MarketAssignment.choices(line, data.place, today(offers()))

    /**
     * A market chosen for a line: the line goes there, and the family's list remembers it for this
     * thing whenever no offer fits (K2). One undo for both.
     */
    fun choose(line: ShoppingLine, chain: Chain) {
        val undo = repo.shoppingStore.setMarket(line.entryIds, chain) + repo.placeStore.rememberMarket(line.key, chain)
        show("${line.name} bei ${chain.label}.", undo)
    }

    /** "Ich bin bei …": only this market's lines; null shows all again. */
    fun setAtMarket(chain: Chain?) {
        _atMarket.value = chain
    }

    /** Stammmarkt (Einstellungen › Einkauf). */
    fun setHome(chain: Chain) = repo.placeStore.setHomeChain(chain)

    companion object {
        /** "Lidl 0,99 €", "Lidl, Angebot", "Kaufland" – what the capture's feedback says. */
        fun shortLabel(pick: MarketPick): String {
            val offer = pick.offer
            return when {
                offer == null -> pick.chain.label
                offer.priceCents != null -> "${pick.chain.label} ${OfferList.price(offer.priceCents)}"
                else -> "${pick.chain.label}, Angebot"
            }
        }

        /** Second line of a list entry: "0,99 € im Angebot", "Stammmarkt", "zuletzt hier gewählt". */
        fun reasonLabel(pick: MarketPick): String? {
            val price = pick.offer?.let { o -> OfferList.price(o.priceCents)?.let { "$it im Angebot" } ?: "im Angebot" }
            return price ?: when (pick.reason) {
                MarketReason.CHOSEN -> "hier gewählt"
                MarketReason.REMEMBERED -> "zuletzt hier gewählt"
                MarketReason.HOME -> "Stammmarkt"
                MarketReason.OFFER -> null
            }
        }

        /** Today's line on Heute: "8 Dinge auf der Liste · 3 bei Lidl · 2 bei Aldi Süd". */
        fun summary(board: ShoppingBoard): String? {
            if (board.open == 0) return null
            val total = if (board.open == 1) "1 Ding auf der Liste" else "${board.open} Dinge auf der Liste"
            val parts = board.groups.mapNotNull { g -> g.chain?.let { "${g.lines.size} bei ${it.label}" } }
            return (listOf(total) + parts).joinToString(" · ")
        }
    }
}
