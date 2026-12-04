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
    /** Every member in the order of the family list. Empty for a family of one: nothing to compare. */
    fun of(data: FamilyData, today: LocalDate): List<PersonTile> {
        if (data.members.size < 2) return emptyList()
        val open = data.items.filter { it.status == ItemStatus.OPEN && !it.isEvent }
        return data.members.map { m ->
            val child = m.kind == MemberKind.CHILD
            val mine = open.filter { if (child) m.id in it.people else it.assignee == m.id }
            PersonTile(m, mine.size, mine.count { Views.isOverdue(it, today) }, concerns = child)
        }
    }
}
