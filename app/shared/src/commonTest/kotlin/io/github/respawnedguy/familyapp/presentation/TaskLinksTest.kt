package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyJson
import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.InMemoryTextStore
import io.github.respawnedguy.familyapp.data.offers.HttpAnswer
import io.github.respawnedguy.familyapp.data.offers.MarketHttp
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.domain.Source
import io.github.respawnedguy.familyapp.domain.contacts.ContactDraft
import io.github.respawnedguy.familyapp.domain.contacts.ContactSource
import io.github.respawnedguy.familyapp.domain.contacts.ContactViews
import io.github.respawnedguy.familyapp.domain.contacts.TaskContacts
import io.github.respawnedguy.familyapp.domain.recipe.RecipeStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class PagesPlatform(override val recipePages: MarketHttp? = null) : PlatformServices {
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

/** Shared recipe pages, "Ist ein Rezept" and tasks linked to contacts (05.12.2026). */
@OptIn(ExperimentalCoroutinesApi::class)
class TaskLinksTest {
    private val day = LocalDate(2026, 12, 5)
    private var ids = 0

    private fun TestScope.model(platform: PlatformServices = PagesPlatform()): AppModel {
        val repo = FamilyRepository(
            InMemoryTextStore(), backgroundScope, UnconfinedTestDispatcher(testScheduler),
            { testScheduler.currentTime }, { day }, { "id${ids++}" },
        )
        return AppModel(repo, platform, backgroundScope, { day }, UnconfinedTestDispatcher(testScheduler))
            .apply { createFamily("Nils") }
    }

    private val chefkoch = "Spaghetti Carbonara von koch123 | Chefkoch – " +
        "https://www.chefkoch.de/rezepte/1234567/Spaghetti-Carbonara.html"
    private val blog = "https://blog.example.org/rezept/linsensuppe/"
    private val page = "<script type=\"application/ld+json\">{\"@type\":\"Recipe\",\"name\":\"Linsensuppe\"," +
        "\"recipeIngredient\":[\"250 g Linsen\",\"1 Zwiebel\"],\"recipeInstructions\":\"Kochen.\"}</script>"

    @Test
    fun sharedChefkochPageBecomesARecipeWithLinkAndTitleOnly() = runTest {
        val asked = mutableListOf<String>()
        val m = model(PagesPlatform { url, _ -> asked += url; HttpAnswer.Ok(page) })
        m.captureShared(chefkoch, null)
        assertTrue(m.repo.current.items.isEmpty(), "no task any more (Nils, 05.12.2026)")
        val recipe = m.repo.current.recipes.single()
        assertEquals("Spaghetti Carbonara", recipe.title)
        assertEquals(RecipeStatus.SUGGESTED, recipe.status)
        assertTrue(asked.isEmpty(), "chefkoch.de is not read until its terms are checked")
        assertTrue(m.feedback.value!!.message.contains("chefkoch.de wird nicht automatisch ausgelesen"))
    }

    @Test
    fun sharedBlogRecipeIsReadFromItsSchemaOrgBlock() = runTest {
        val asked = mutableListOf<String>()
        val m = model(PagesPlatform { url, _ -> asked += url; if (url.endsWith("robots.txt")) HttpAnswer.Failed("HTTP 404") else HttpAnswer.Ok(page) })
        m.captureShared("Linsensuppe | Blog – $blog", null)
        assertEquals(RecipePageFill.FETCHING_PAGE, m.feedback.value?.message)
        runCurrent()
        assertEquals(listOf("https://blog.example.org/robots.txt", blog), asked)
        val recipe = m.repo.current.recipes.single()
        assertEquals(2, recipe.ingredients.size)
        assertEquals(RecipeStatus.SUGGESTED, recipe.status, "a person still confirms (HITL)")
        assertEquals(RecipePageFill.PAGE_FILLED, m.feedback.value?.message)
    }

    @Test
    fun refusedPageKeepsLinkAndSaysSo() = runTest {
        val m = model(PagesPlatform { _, _ -> HttpAnswer.Refused(403) })
        m.captureShared(blog, null)
        runCurrent()
        assertTrue(m.repo.current.recipes.single().ingredients.isEmpty())
        assertEquals(RecipePageFill.PAGE_REFUSED, m.feedback.value?.message)
    }

    @Test
    fun withoutPageClientTheLinkWaitsForText() = runTest {
        val m = model()
        m.captureShared(blog, null)
        assertEquals(RecipeActions.SHARED_LINK_ONLY, m.feedback.value?.message)
    }

    @Test
    fun wrongGuessIsATaskWithOneTap() = runTest {
        val m = model()
        m.captureShared(chefkoch, null)
        val feedback = m.feedback.value!!
        assertEquals(AppModel.IS_A_TASK, feedback.action?.label)
        m.runAction(feedback)
        assertTrue(m.repo.current.recipes.single().deleted)
        val item = m.repo.current.items.single()
        assertEquals(Source.SHARE, item.source)
        assertEquals(ItemStatus.INBOX, item.status)
    }

    @Test
    fun oldChefkochTaskBecomesARecipe() = runTest {
        val m = model()
        val item = m.repo.capture(chefkoch, Source.SHARE)
        assertTrue(m.taskLinks.looksLikeRecipe(item))
        m.taskLinks.toRecipe(item)
        assertTrue(m.repo.current.items.isEmpty())
        val recipe = m.repo.current.recipes.single()
        assertEquals("Spaghetti Carbonara", recipe.title)
        assertNotNull(m.kitchen.route.value, "the new recipe opens")
        assertEquals(FamilySection.RECIPES, m.section.value)
        // One undo brings the task back and takes the recipe away.
        m.undo(m.feedback.value!!)
        assertEquals(item.id, m.repo.current.items.single().id)
        assertTrue(m.repo.current.recipes.single().deleted)
    }

    @Test
    fun anyTaskCanBecomeARecipeWithItsLinkExtra() = runTest {
        val m = model()
        val item = m.repo.capture("Lasagne ausprobieren", Source.TEXT)
        assertFalse(m.taskLinks.looksLikeRecipe(item), "no recipe link: only in the details")
        assertTrue(m.taskLinks.canBeRecipe(item))
        m.extras.addLink(item.id, blog)
        m.taskLinks.toRecipe(m.repo.current.items.single())
        val recipe = m.repo.current.recipes.single()
        assertEquals(blog, recipe.sourceUrl)
        assertEquals("Lasagne ausprobieren", recipe.title)
    }

    @Test
    fun eventsAndDoneTasksAreNoRecipes() = runTest {
        val m = model()
        val item = m.repo.capture("Kuchen backen", Source.TEXT)
        m.complete(item)
        assertFalse(m.taskLinks.canBeRecipe(m.repo.current.items.single()))
    }

    @Test
    fun taskLinkedToContactShowsThereAndUnlinks() = runTest {
        val m = model()
        val practice = m.repo.contactStore.add(listOf(ContactDraft("Praxis Beispiel", listOf("0228 123"))), ContactSource.MANUAL).added.single()
        val other = m.repo.contactStore.add(listOf(ContactDraft("Sportverein", listOf("0228 999"))), ContactSource.MANUAL).added.single()
        val item = m.repo.capture("Termin vereinbaren", Source.TEXT)
        assertEquals(listOf("Praxis Beispiel", "Sportverein"), m.taskLinks.choices(item).map { it.name })
        m.taskLinks.link(item, practice)
        m.taskLinks.link(item, practice) // twice: still one link
        assertEquals(listOf(practice.id), m.taskLinks.contactsOf(item).map { it.id })
        assertEquals(listOf(other.id), m.taskLinks.choices(item).map { it.id })
        assertEquals(listOf(item.id), TaskContacts.openItems(m.repo.current, practice).map { it.id })
        assertEquals(1, m.repo.current.contactLinks.size)
        // Older apps only show links to people: the task link stays invisible there.
        assertTrue(ContactViews.linksOf(m.repo.current, practice.id).isEmpty())
        assertEquals(listOf(other.id, practice.id).sorted(), ContactViews.general(m.repo.current).map { it.id }.sorted())
        m.taskLinks.unlink(item, practice)
        assertTrue(m.taskLinks.contactsOf(item).isEmpty())
        m.undo(m.feedback.value!!)
        assertEquals(listOf(practice.id), m.taskLinks.contactsOf(item).map { it.id })
    }

    @Test
    fun suggestedContactsComeFirst() = runTest {
        val m = model()
        m.repo.contactStore.add(listOf(ContactDraft("Anna Beispiel", listOf("01"))), ContactSource.MANUAL)
        m.repo.contactStore.add(listOf(ContactDraft("Zahnarzt Muster", listOf("02"))), ContactSource.MANUAL)
        val item = m.repo.capture("Zahnarzt Muster anrufen", Source.TEXT)
        assertEquals("Zahnarzt Muster", m.taskLinks.choices(item).first().name)
    }

    @Test
    fun deletedTaskOrContactDropsOut() = runTest {
        val m = model()
        val c = m.repo.contactStore.add(listOf(ContactDraft("Hausarzt", listOf("03"))), ContactSource.MANUAL).added.single()
        val item = m.repo.capture("Rezept abholen", Source.TEXT)
        m.taskLinks.link(item, c)
        m.delete(item)
        assertTrue(TaskContacts.openItems(m.repo.current, c).isEmpty())
        val again = m.repo.capture("Überweisung holen", Source.TEXT)
        m.taskLinks.link(again, c)
        m.repo.contactStore.delete(c.id)
        assertTrue(m.taskLinks.contactsOf(again).isEmpty())
        assertNull(m.taskLinks.choices(again).firstOrNull())
    }

    @Test
    fun taskLinkSurvivesSaveAndLoad() = runTest {
        val m = model()
        val c = m.repo.contactStore.add(listOf(ContactDraft("Kita Sonne", listOf("04"))), ContactSource.MANUAL).added.single()
        val item = m.repo.capture("Formular abgeben", Source.TEXT)
        m.taskLinks.link(item, c)
        val back = FamilyJson.decode(FamilyJson.encode(m.repo.current))
        assertEquals(item.id, back.contactLinks.single().itemId)
    }
}
