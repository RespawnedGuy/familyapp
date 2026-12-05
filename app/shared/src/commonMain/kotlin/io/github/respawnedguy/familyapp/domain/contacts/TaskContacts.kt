package io.github.respawnedguy.familyapp.domain.contacts

import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.ItemStatus

/**
 * Tasks linked to contacts (05.12.2026, Nils: "Aufgaben zu Kontakten hinzufügen"): stored as
 * [ContactLink] with an item id. Read-only views; deleted contacts, links and tasks never show.
 */
object TaskContacts {

    /** "Offene Aufgaben dazu" on a contact page: tasks linked to it first, then those that name it. */
    fun openItems(data: FamilyData, contact: Contact): List<Item> {
        val byId = data.items.associateBy { it.id }
        val linked = links(data).filter { it.contactId == contact.id }.mapNotNull { byId[it.itemId] }.filter(::isActive)
        return (linked + ContactViews.mentioningItems(data, contact)).distinctBy { it.id }
    }

    /** Contacts linked to a task, by name. */
    fun contactsOf(data: FamilyData, itemId: String): List<Contact> {
        val ids = links(data).filter { it.itemId == itemId }.map { it.contactId }.toSet()
        return ContactViews.contacts(data).filter { it.id in ids }
    }

    /** Contacts to link to a task: those its title names first (rule suggestion), then the rest by name. */
    fun choicesFor(data: FamilyData, item: Item): List<Contact> {
        val linked = contactsOf(data, item.id).map { it.id }.toSet()
        val (named, rest) = ContactViews.contacts(data).filter { it.id !in linked }
            .partition { ContactRules.mentions(item.title, it) }
        return named + rest
    }

    private fun links(data: FamilyData): List<ContactLink> =
        data.contactLinks.filter { !it.deleted && it.itemId != null }

    private fun isActive(item: Item) = item.status == ItemStatus.OPEN || item.status == ItemStatus.INBOX
}
