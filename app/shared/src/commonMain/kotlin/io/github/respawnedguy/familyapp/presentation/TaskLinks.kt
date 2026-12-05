package io.github.respawnedguy.familyapp.presentation

import io.github.respawnedguy.familyapp.data.FamilyRepository
import io.github.respawnedguy.familyapp.data.TaskContactStore
import io.github.respawnedguy.familyapp.data.Undo
import io.github.respawnedguy.familyapp.domain.ExtraKind
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.domain.contacts.Contact
import io.github.respawnedguy.familyapp.domain.contacts.TaskContacts
import io.github.respawnedguy.familyapp.domain.recipe.RecipeImport
import io.github.respawnedguy.familyapp.domain.recipe.RecipeSites

/**
 * A task and the rest of the family's things (05.12.2026, Nils: "eine Möglichkeit, Aufgaben zu
 * Kontakten oder Rezepten hinzuzufügen"): a task becomes a recipe with one tap ("Ist ein Rezept"),
 * or gets linked to contacts, who then list it under "Offene Aufgaben dazu". Buttons only, with undo.
 */
class TaskLinks internal constructor(
    private val repo: FamilyRepository,
    private val recipes: RecipeActions,
    private val show: (String, Undo?) -> Unit,
    private val openRecipe: (String) -> Unit,
) {
    private val contacts = TaskContactStore(repo)

    /** Any task can become a recipe in the details; an appointment cannot. */
    fun canBeRecipe(item: Item): Boolean =
        !item.isEvent && (item.status == ItemStatus.INBOX || item.status == ItemStatus.OPEN)

    /**
     * The inbox card offers "Ist ein Rezept" itself only when the rules see a recipe page link in
     * the task (a shared Chefkoch page that came in before pages were recognised).
     */
    fun looksLikeRecipe(item: Item): Boolean =
        item.status == ItemStatus.INBOX && !item.isEvent &&
            RecipeImport.firstUrl(recipeText(item))?.let(RecipeSites::isRecipePage) == true

    /**
     * "Ist ein Rezept": the task goes, a recipe suggestion with its title, links and note comes (and
     * its photo as the recipe's picture); one undo for both. A recipe page is read like a shared one.
     */
    fun toRecipe(item: Item) {
        if (!canBeRecipe(item)) return
        val text = recipeText(item)
        val photo = item.photoPath
        val shared = recipes.importShared(text, before = repo.delete(item.id))
        photo?.let { repo.recipeStore.attachPhoto(shared.recipe.id, it) }
        openRecipe(shared.recipe.id)
    }

    /** Title, then the task's links and note: where a shared recipe page or a pasted recipe hides. */
    private fun recipeText(item: Item): String {
        val extras = repo.current.extras.filter { it.itemId == item.id && !it.deleted }
        val links = extras.filter { it.kind == ExtraKind.LINK }.map { it.text }
        val note = extras.filter { it.kind == ExtraKind.NOTE }.map { it.text }
        return (listOf(item.title) + links + note).filter { it.isNotBlank() }.joinToString("\n")
    }

    fun contactsOf(item: Item, data: FamilyData = repo.current): List<Contact> = TaskContacts.contactsOf(data, item.id)

    fun choices(item: Item, data: FamilyData = repo.current): List<Contact> = TaskContacts.choicesFor(data, item)

    fun link(item: Item, contact: Contact) {
        contacts.link(item.id, contact.id)?.let { show("Mit ${contact.name} verknüpft.", it) }
    }

    fun unlink(item: Item, contact: Contact) {
        contacts.unlink(item.id, contact.id)?.let { show("Nicht mehr mit ${contact.name} verknüpft.", it) }
    }
}
