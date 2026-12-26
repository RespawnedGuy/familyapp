package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate

/**
 * One tile in the row of people on "Heute" (direction "A, organisch", docs/gestaltung/richtungen):
 * who carries how much, at one glance. [open] counts open tasks; for an adult those they look
 * after, for a child those that concern the child ([concerns]). [overdue] is the part of [open]
 * whose deadline has passed.
 */
data class PersonTile(val member: Member, val open: Int, val overdue: Int, val concerns: Boolean)

object PersonTiles {
    /**
     * The one meaning of "offen": open tasks without appointments. An adult's are those they look
     * after, a child's those that concern the child.
     */
    fun openTasks(data: FamilyData, member: Member): List<Item> = data.items.filter {
        val theirs = if (member.kind == MemberKind.CHILD) member.id in it.people else it.assignee == member.id
        it.status == ItemStatus.OPEN && !it.isEvent && theirs
    }

    /** Every member in the order of the family list. Empty for a family of one: nothing to compare. */
    fun of(data: FamilyData, today: LocalDate): List<PersonTile> {
        if (data.members.size < 2) return emptyList()
        return data.members.map { m ->
            val open = openTasks(data, m)
            PersonTile(m, open.size, open.count { Views.isOverdue(it, today) }, concerns = m.kind == MemberKind.CHILD)
        }
    }
}
