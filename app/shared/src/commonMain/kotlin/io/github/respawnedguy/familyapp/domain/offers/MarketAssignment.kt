package io.github.respawnedguy.familyapp.domain.offers

import io.github.respawnedguy.familyapp.domain.recipe.ShoppingLine
import kotlinx.datetime.LocalDate

/** Why a line sits at its market, strongest first (docs/gestaltung/klickwege K2). */
enum class MarketReason {
    /** A person chose the market for this entry, or it came from an offer of that market. */
    CHOSEN,

    /** The cheapest offer of the chosen markets that is valid today. */
    OFFER,

    /** No offer: the market the family last chose for this thing. */
    REMEMBERED,

    /** No offer, nothing remembered: the Stammmarkt (Einstellungen › Einkauf), else the first market. */
    HOME,
}

/** Where a line is bought; [offer] is the matching offer at that market, if there is one today. */
data class MarketPick(val chain: Chain, val reason: MarketReason, val offer: Offer? = null)

/** One market with an offer for a line, for the choice "Wo kaufen?" (cheapest first). */
data class MarketChoice(val chain: Chain, val offer: Offer?)

/** A line of the list with its market. */
data class PlacedLine(val line: ShoppingLine, val pick: MarketPick?)

/**
 * The open lines of one market, as the tab Einkauf groups them. [chain] null: no market chosen yet
 * (no place set up). [totalCents] adds one pack per priced offer, so the screen says "≈".
 */
data class MarketGroup(val chain: Chain?, val lines: List<PlacedLine>) {
    val totalCents: Int get() = lines.sumOf { it.pick?.offer?.priceCents ?: 0 }
    val priced: Int get() = lines.count { it.pick?.offer?.priceCents != null }
}

/**
 * Market per shopping line (K2). Pure function of the line, the family's place and the offers on this
 * phone, so it is computed whenever the list is shown: an offer that runs out moves the line back to
 * the remembered market or the Stammmarkt by itself, nothing has to be cleaned up.
 * Order: the person's choice, then the cheapest offer valid today, then the market last chosen for
 * this thing, then the Stammmarkt. Only markets the family ticked count (no new data source).
 */
object MarketAssignment {

    /** The offers that count for the list: valid today (an offer from Monday does not help on Saturday). */
    fun validToday(offers: List<Offer>, today: LocalDate): List<Offer> = offers.filter { it.validBetween(today, today) }

    /** [offers] as [validToday] gives them. */
    fun pick(line: ShoppingLine, place: ShoppingPlace?, offers: List<Offer>): MarketPick? {
        val markets = place?.markets.orEmpty()
        if (place == null || markets.isEmpty()) return null
        val matching = matching(line, offers.filter { it.chain in markets }, place)
        val mine = markets.firstOrNull { it.name == line.market }
        val cheapest = matching.firstOrNull()
        val remembered = markets.firstOrNull { it.name == place.marketFor[line.key] }
        return when {
            mine != null -> MarketPick(mine, MarketReason.CHOSEN, matching.firstOrNull { it.chain == mine })
            cheapest != null -> MarketPick(cheapest.chain, MarketReason.OFFER, cheapest)
            remembered != null -> MarketPick(remembered, MarketReason.REMEMBERED)
            else -> place.home?.let { MarketPick(it, MarketReason.HOME) }
        }
    }

    /**
     * Every ticked market with its cheapest matching offer, cheapest first, markets without offer after
     * them in the order of [Chain]: what "Wo kaufen?" lists.
     */
    fun choices(line: ShoppingLine, place: ShoppingPlace?, offers: List<Offer>): List<MarketChoice> {
        val markets = place?.markets.orEmpty()
        if (place == null) return emptyList()
        val matching = matching(line, offers.filter { it.chain in markets }, place)
        return markets.map { c -> MarketChoice(c, matching.firstOrNull { it.chain == c }) }
            .sortedWith(compareBy<MarketChoice> { it.offer == null }.thenBy { it.offer?.priceCents ?: Int.MAX_VALUE })
    }

    /**
     * Offers for the line, cheapest first (no price last, then the bigger saving). An offer counts when
     * it is this thing ([OfferMatch], "Passt nicht" respected) or carries exactly the line's name (an
     * entry put on the list from that offer). [offers] must be the ones valid today.
     */
    internal fun matching(line: ShoppingLine, offers: List<Offer>, place: ShoppingPlace): List<Offer> {
        val rejected = place.rejected.toSet()
        val name = line.name.trim().lowercase()
        return offers.filter { it.title.trim().lowercase() == name || OfferMatch.matches(it, line.key, rejected) }
            .sortedWith(
                compareBy<Offer> { it.priceCents ?: Int.MAX_VALUE }
                    .thenByDescending { it.savingPercent ?: -1 }
                    .thenBy { it.chain.ordinal },
            )
    }

    /**
     * The open lines grouped by market: in the order the family ticked its markets, the Stammmarkt
     * first; lines without a market last. [offers] as [validToday] gives them.
     */
    fun group(lines: List<ShoppingLine>, place: ShoppingPlace?, offers: List<Offer>): List<MarketGroup> {
        val placed = lines.map { PlacedLine(it, pick(it, place, offers)) }
        val order = listOfNotNull(place?.home) + place?.markets.orEmpty()
        return placed.groupBy { it.pick?.chain }
            .map { (chain, list) -> MarketGroup(chain, list) }
            .sortedBy { g -> g.chain?.let { order.indexOf(it) } ?: Int.MAX_VALUE }
    }
}
