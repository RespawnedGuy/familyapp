package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.InMemoryTextStore
import io.github.respawnedguy.familyapp.data.offers.MarketResult
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.domain.offers.Chain
import io.github.respawnedguy.familyapp.domain.offers.MarketReason
import io.github.respawnedguy.familyapp.domain.offers.Offer
import io.github.respawnedguy.familyapp.domain.offers.ShoppingPlace
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class ShoppingPlatform : PlatformServices {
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

/** Klickwege Küche stage 1: Erfassen → list (K1), market per line (K2), list by market (K3). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingModelTest {
    private val saturday = LocalDate(2026, 12, 5)
    private var ids = 0

    private fun TestScope.model(): AppModel {
        val repo = FamilyRepository(
            InMemoryTextStore(), backgroundScope, UnconfinedTestDispatcher(testScheduler),
            { testScheduler.currentTime }, { saturday }, { "id${ids++}" },
        )
        return AppModel(repo, ShoppingPlatform(), backgroundScope, { saturday }, UnconfinedTestDispatcher(testScheduler))
            .apply { createFamily("Nils") }
    }

    /** Place 10115 (Aldi Nord, Kaufland, Lidl, Penny ticked) with made-up offers on this phone. */
    private fun AppModel.withOffers() {
        offers.place.setAddress("10115 Berlin")
        offers.record(MarketResult.Ok(Chain.LIDL, listOf(Offer(Chain.LIDL, "Frische Vollmilch 1 l", priceCents = 99))))
        offers.record(
            MarketResult.Ok(
                Chain.ALDI_NORD,
                listOf(
                    Offer(Chain.ALDI_NORD, "Eier aus Bodenhaltung 10 Stück", priceCents = 179),
                    Offer(Chain.ALDI_NORD, "Milch 3,5 %", priceCents = 119),
                    Offer(Chain.ALDI_NORD, "Butter", priceCents = 159, validUntil = LocalDate(2026, 12, 4)),
                ),
            ),
        )
    }

    @Test
    fun spokenGroceriesGoOnTheListWithTheirMarketWithoutATap() = runTest {
        val m = model()
        m.withOffers()
        m.saveText("Milch, Eier und Backpapier")
        val names = m.repo.current.shopping.map { it.name }
        assertEquals(listOf("Milch", "Eier", "Backpapier"), names)
        assertTrue(m.repo.current.items.isEmpty(), "no inbox card")
        val feedback = assertNotNull(m.feedback.value)
        assertEquals(
            "Auf der Einkaufsliste: Milch (Lidl 0,99 €), Eier (Aldi Nord 1,79 €), Backpapier (Aldi Nord).",
            feedback.message,
        )
        assertEquals(AppModel.IS_A_TASK, feedback.action?.label)
        assertEquals(Tab.TODAY, m.tab.value)
    }

    @Test
    fun everyOpenLineHasAMarketOfferFirstElseTheStammmarkt() = runTest {
        val m = model()
        m.withOffers()
        m.saveText("Milch, Eier, Butter und Backpapier")
        m.kitchen.shopping.markets.setHome(Chain.KAUFLAND)
        val board = m.kitchen.shopping.markets.board()
        assertEquals(listOf(Chain.KAUFLAND, Chain.ALDI_NORD, Chain.LIDL), board.groups.map { it.chain })
        val placed = board.groups.flatMap { it.lines }.associate { it.line.name to it.pick }
        assertEquals(MarketReason.OFFER, placed["Milch"]?.reason)
        // The butter offer ran out yesterday: back to the Stammmarkt.
        assertEquals(Chain.KAUFLAND, placed["Butter"]?.chain)
        assertEquals(MarketReason.HOME, placed["Butter"]?.reason)
        assertTrue(placed.values.all { it != null })
        assertEquals("4 Dinge auf der Liste · 2 bei Kaufland · 1 bei Aldi Nord · 1 bei Lidl", MarketActions.summary(board))
    }

    @Test
    fun isATaskTakesTheLinesBackAndFilesTheTextInTheInbox() = runTest {
        val m = model()
        m.saveText("Milch und Brot")
        assertEquals(2, m.repo.current.shopping.count { !it.deleted })
        m.runAction(m.feedback.value!!)
        assertEquals(0, m.repo.current.shopping.count { !it.deleted })
        val item = m.repo.current.items.single()
        assertEquals("Milch und Brot", item.title)
        assertEquals(ItemStatus.INBOX, item.status)
        assertEquals("Gespeichert. Liegt oben im Eingang.", m.feedback.value?.message)
    }

    @Test
    fun undoTakesTheCapturedLinesBack() = runTest {
        val m = model()
        m.saveText("Milch kaufen")
        m.undo(m.feedback.value!!)
        assertTrue(m.repo.current.shopping.all { it.deleted })
        assertTrue(m.repo.current.items.isEmpty())
    }

    @Test
    fun unsureCapturesStayTasksAsBefore() = runTest {
        val m = model()
        m.saveText("Milch kaufen bis Freitag")
        m.saveText("Zahnarzt anrufen")
        assertEquals(2, m.repo.current.items.size)
        assertTrue(m.repo.current.shopping.isEmpty())
    }

    @Test
    fun aChosenMarketWinsAndIsRememberedForTheThingWithOneUndo() = runTest {
        val m = model()
        m.withOffers()
        m.saveText("Milch und Backpapier")
        val markets = m.kitchen.shopping.markets
        val milk = markets.board().groups.flatMap { it.lines }.first { it.line.name == "Milch" }.line
        assertEquals(listOf(Chain.LIDL, Chain.ALDI_NORD, Chain.KAUFLAND, Chain.PENNY), markets.choices(milk).map { it.chain })
        markets.choose(milk, Chain.PENNY)
        assertEquals("Milch bei Penny.", m.feedback.value?.message)
        val after = markets.board().groups.flatMap { it.lines }.first { it.line.name == "Milch" }
        assertEquals(Chain.PENNY, after.pick?.chain)
        assertEquals(MarketReason.CHOSEN, after.pick?.reason)
        assertEquals(Chain.PENNY.name, m.repo.current.place?.marketFor?.get(milk.key))
        m.undo(m.feedback.value!!)
        assertNull(m.repo.current.place?.marketFor?.get(milk.key))
        assertEquals(Chain.LIDL, markets.board().groups.flatMap { it.lines }.first { it.line.name == "Milch" }.pick?.chain)
    }

    @Test
    fun atMarketShowsOnlyThatMarketsLines() = runTest {
        val m = model()
        m.withOffers()
        m.saveText("Milch, Eier und Backpapier")
        val markets = m.kitchen.shopping.markets
        markets.setAtMarket(Chain.LIDL)
        val board = markets.board()
        assertEquals(listOf(Chain.LIDL), board.groups.map { it.chain })
        assertEquals(1, board.open)
        markets.setAtMarket(null)
        assertEquals(3, markets.board().open)
    }

    @Test
    fun anOfferTappedKeepsItsMarket() = runTest {
        val m = model()
        m.withOffers()
        m.kitchen.shopping.addOffer(Offer(Chain.ALDI_NORD, "Milch 3,5 %", priceCents = 119))
        assertEquals(Chain.ALDI_NORD.name, m.repo.current.shopping.single().market)
        val pick = m.kitchen.shopping.markets.board().groups.single().lines.single().pick
        assertEquals(MarketReason.CHOSEN, pick?.reason)
        assertEquals(119, pick?.offer?.priceCents)
    }

    /** Threat model AN-11: the remembered market per thing stays bounded, the oldest choice goes first. */
    @Test
    fun an11_rememberedMarketsStayBounded() = runTest {
        val m = model()
        m.offers.place.setAddress("10115")
        repeat(ShoppingPlace.MAX_REMEMBERED + 5) { m.repo.placeStore.rememberMarket("ding$it", Chain.LIDL) }
        val memory = m.repo.current.place!!.marketFor
        assertEquals(ShoppingPlace.MAX_REMEMBERED, memory.size)
        assertNull(memory["ding0"])
        assertEquals(Chain.LIDL.name, memory["ding${ShoppingPlace.MAX_REMEMBERED + 4}"])
    }

    @Test
    fun anUnsureInboxCardGoesOnTheListWithOneTapAndOneUndo() = runTest {
        val m = model()
        m.saveText("Milch und Eier kaufen bis Freitag")
        val card = m.repo.current.items.single()
        val toList = m.kitchen.shopping.captures
        assertTrue(toList.canMove(card))
        toList.move(card)
        assertTrue(m.repo.current.items.none { it.id == card.id && it.status == ItemStatus.INBOX } ||
            m.repo.current.items.isEmpty())
        assertEquals(listOf("Milch", "Eier"), m.repo.current.shopping.filterNot { it.deleted }.map { it.name })
        assertEquals("Auf der Einkaufsliste: Milch, Eier.", m.feedback.value?.message)
        m.undo(m.feedback.value!!)
        assertEquals(card.title, m.repo.current.items.single().title)
        assertTrue(m.repo.current.shopping.all { it.deleted })
    }

    @Test
    fun ordinaryTasksDoNotOfferTheShoppingList() = runTest {
        val m = model()
        m.saveText("Zahnarzt anrufen")
        assertEquals(false, m.kitchen.shopping.captures.canMove(m.repo.current.items.single()))
    }

    @Test
    fun todayLineSummarisesTheListByMarket() = runTest {
        val m = model()
        assertNull(MarketActions.summary(m.kitchen.shopping.markets.board()))
        m.withOffers()
        m.saveText("Milch")
        assertEquals("1 Ding auf der Liste · 1 bei Lidl", MarketActions.summary(m.kitchen.shopping.markets.board()))
    }
}
