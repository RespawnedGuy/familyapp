package io.github.respawnedguy.familyapp.domain.offers

import io.github.respawnedguy.familyapp.domain.Stamp
import io.github.respawnedguy.familyapp.domain.recipe.IngredientKey
import io.github.respawnedguy.familyapp.domain.recipe.ShoppingLine
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Market per shopping line (docs/gestaltung/klickwege K2, acceptance criterion 3). */
class MarketAssignmentTest {
    private val today = LocalDate(2026, 12, 5)
    private val place = ShoppingPlace(
        label = "10115",
        postcode = "10115",
        chains = listOf(Chain.ALDI_NORD.name, Chain.LIDL.name, Chain.KAUFLAND.name),
        stamp = Stamp(0, 0, "d"),
    )

    private fun line(name: String, market: String? = null) =
        ShoppingLine(IngredientKey.of(name), name, null, listOf("e-$name"), emptySet(), false, false, market = market)

    private val milkLidl = Offer(Chain.LIDL, "Frische Vollmilch 1 l", priceCents = 99, validUntil = today)
    private val milkAldi = Offer(Chain.ALDI_NORD, "Milch 3,5 %", priceCents = 109, savingPercent = 20)
    private val offers = listOf(milkLidl, milkAldi)

    @Test fun cheapestOfferOfTheChosenMarketsWins() {
        val pick = MarketAssignment.pick(line("Milch"), place, offers)
        assertEquals(MarketPick(Chain.LIDL, MarketReason.OFFER, milkLidl), pick)
    }

    @Test fun offersOfMarketsNotTickedAndRejectedOffersDoNotCount() {
        val penny = Offer(Chain.PENNY, "Milch", priceCents = 50)
        assertEquals(Chain.LIDL, MarketAssignment.pick(line("Milch"), place, offers + penny)?.chain)
        val rejected = place.copy(rejected = listOf(OfferMatch.rejectionKey(milkLidl.title, "milch")))
        assertEquals(Chain.ALDI_NORD, MarketAssignment.pick(line("Milch"), rejected, offers)?.chain)
    }

    @Test fun thePersonsChoiceWinsOverTheOffer() {
        val pick = MarketAssignment.pick(line("Milch", market = Chain.ALDI_NORD.name), place, offers)
        assertEquals(MarketPick(Chain.ALDI_NORD, MarketReason.CHOSEN, milkAldi), pick)
        // A market the family no longer ticks is no choice any more.
        val gone = MarketAssignment.pick(line("Milch", market = Chain.NORMA.name), place, offers)
        assertEquals(MarketReason.OFFER, gone?.reason)
    }

    @Test fun anOfferRunningOutMovesTheLineBackToTheRememberedMarketThenTheStammmarkt() {
        val nextWeek = MarketAssignment.validToday(offers, LocalDate(2026, 12, 7))
        assertEquals(listOf(milkAldi), nextWeek)
        val paper = line("Backpapier")
        val withMemory = place.copy(marketFor = mapOf(paper.key to Chain.KAUFLAND.name))
        assertEquals(MarketPick(Chain.KAUFLAND, MarketReason.REMEMBERED), MarketAssignment.pick(paper, withMemory, offers))
        assertEquals(MarketPick(Chain.ALDI_NORD, MarketReason.HOME), MarketAssignment.pick(paper, place, offers))
        val home = place.copy(homeChain = Chain.LIDL.name)
        assertEquals(MarketPick(Chain.LIDL, MarketReason.HOME), MarketAssignment.pick(paper, home, offers))
        // A Stammmarkt that is no longer ticked falls back to the first market.
        assertEquals(Chain.ALDI_NORD, place.copy(homeChain = Chain.NORMA.name).home)
    }

    @Test fun withoutPlaceOrMarketsThereIsNoMarket() {
        assertNull(MarketAssignment.pick(line("Milch"), null, offers))
        assertNull(MarketAssignment.pick(line("Milch"), place.copy(chains = emptyList()), offers))
        assertEquals(emptyList(), MarketAssignment.choices(line("Milch"), null, offers))
    }

    @Test fun anEntryFromAnOfferFindsItsOfferByName() {
        val pick = MarketAssignment.pick(line(milkLidl.title, market = Chain.LIDL.name), place, offers)
        assertEquals(milkLidl, pick?.offer)
    }

    @Test fun groupsFollowTheStammmarktThenTheTickedOrderWithRoughTotals() {
        val home = place.copy(homeChain = Chain.KAUFLAND.name)
        val butter = Offer(Chain.LIDL, "Deutsche Markenbutter 250 g", priceCents = 179)
        val groups = MarketAssignment.group(
            listOf(line("Milch"), line("Backpapier"), line("Butter")), home, offers + butter,
        )
        assertEquals(listOf(Chain.KAUFLAND, Chain.LIDL), groups.map { it.chain })
        assertEquals(99 + 179, groups[1].totalCents)
        assertEquals(2, groups[1].priced)
        assertEquals(0, groups[0].priced)
        assertEquals(listOf(MarketGroup(null, listOf(PlacedLine(line("Milch"), null)))),
            MarketAssignment.group(listOf(line("Milch")), null, offers))
    }

    @Test fun choicesListOffersCheapestFirstThenTheOtherMarkets() {
        val choices = MarketAssignment.choices(line("Milch"), place, offers)
        assertEquals(listOf(Chain.LIDL, Chain.ALDI_NORD, Chain.KAUFLAND), choices.map { it.chain })
        assertEquals(listOf(milkLidl, milkAldi, null), choices.map { it.offer })
    }
}
