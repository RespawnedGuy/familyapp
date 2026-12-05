package io.github.respawnedguy.familyapp.data

import io.github.respawnedguy.familyapp.domain.contacts.ContactLink

/**
 * Links between tasks and contacts ([ContactLink] with an item id). Same state, clock and storage
 * as [FamilyRepository]; the id comes from task and contact, so linking twice (or on two phones)
 * keeps one record, and unlinking marks it deleted for sync.
 */
class TaskContactStore internal constructor(private val repo: FamilyRepository) {

    /** Links the task to the contact; an earlier, removed link comes back. Null: nothing changed. */
    fun link(itemId: String, contactId: String): Undo? {
        val id = ContactLink.taskLinkId(itemId, contactId)
        val before = repo.current.contactLinks.firstOrNull { it.id == id }
        val missing = repo.current.items.none { it.id == itemId } || repo.contactStore.contact(contactId) == null
        if (missing || before?.deleted == false) return null
        val link = ContactLink(
            id, contactId, memberId = "", changedBy = repo.current.selfId, stamp = repo.tick(), itemId = itemId,
        )
        repo.edit { d -> d.copy(contactLinks = d.contactLinks.filterNot { it.id == id } + link) }
        return Undo(emptyMap(), people = PeopleBefore(links = mapOf(id to before)))
    }

    /** Removes the link; null when there was none. */
    fun unlink(itemId: String, contactId: String): Undo? {
        val id = ContactLink.taskLinkId(itemId, contactId)
        val before = repo.current.contactLinks.firstOrNull { it.id == id && !it.deleted } ?: return null
        repo.edit { d ->
            d.copy(contactLinks = d.contactLinks.map {
                if (it.id == id) it.copy(deleted = true, changedBy = d.selfId, stamp = repo.tick()) else it
            })
        }
        return Undo(emptyMap(), people = PeopleBefore(links = mapOf(id to before)))
    }
}
