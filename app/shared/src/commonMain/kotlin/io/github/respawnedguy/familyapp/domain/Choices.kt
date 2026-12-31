package io.github.respawnedguy.familyapp.domain

/**
 * Which choices an entry offers right now. Premise of 31.12.2026: a function and its button only
 * where they are needed and can be used; a choice that would change nothing is left out. Pure
 * functions, so the rules are tested without UI.
 */
object Choices {
    /**
     * "Wer kümmert sich?" and "Betrifft wen?" need somebody to choose from: alone in the family
     * "Mach ich" already says it all. A person set earlier can still be taken off with [allowNone].
     */
    fun person(data: FamilyData, selectedId: String?, allowNone: Boolean): Boolean =
        data.members.size > 1 || (allowNone && data.member(selectedId) != null)

    /** "Kein Datum" answers the open question or removes a date, but not twice. */
    fun noDate(item: Item): Boolean = item.due != null || !item.dueDecided

    /** "Ganztägig" for a task or an appointment with a time, not for one that is all day already. */
    fun allDay(item: Item): Boolean = !item.isEvent || item.time != null

    /** Saving a member needs a name and, for an existing one, a change. */
    fun saveMember(before: Member?, name: String, colorIndex: Int, kind: MemberKind): Boolean =
        name.isNotBlank() && before?.copy(name = name.trim(), colorIndex = colorIndex, kind = kind).let {
            it == null || it != before
        }
}
