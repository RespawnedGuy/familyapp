package io.github.respawnedguy.familyapp.domain

import kotlinx.datetime.LocalDate

/**
 * What "Heute" has to show (Nils, 04.12.2026: "was nicht gebraucht wird ausblenden"). A section
 * without content is left out entirely, heading included; when nothing is left ([isEmpty]) the
 * screen stays empty, without an "all done" line: information that says nothing is not useful.
 * Pure function of the data, so the rule is tested without UI.
 *
 * [urgent] are the reminders due now, [mine] the user's other open tasks, [tiles] only the people
 * who carry something (an empty tile says nothing the load chart under Familie does not say).
 */
data class TodayContent(
    val tiles: List<PersonTile>,
    val everyone: List<Item>,
    val inbox: List<Item>,
    val urgent: List<Reminder>,
    val mine: List<Item>,
    val nextDays: List<CalendarDay>,
    val localOnlyHint: Boolean,
    val doneThisWeek: Int,
) {
    /** True when no section has anything; the count of done work alone does not fill the screen either. */
    val isEmpty: Boolean
        get() = !localOnlyHint && listOf(tiles, everyone, inbox, urgent, mine, nextDays).all { it.isEmpty() }

    companion object {
        fun of(data: FamilyData, today: LocalDate, planner: ReminderPlanner, paired: Boolean): TodayContent {
            val overview = Calendar.today(data, today)
            val urgent = planner.urgent(data, today)
            val urgentIds = urgent.map { it.itemId }.toSet()
            return TodayContent(
                tiles = PersonTiles.of(data, today).filter { it.open > 0 },
                everyone = overview.everyone,
                inbox = Views.inbox(data),
                urgent = urgent,
                mine = Calendar.myTasks(data).filter { it.id !in urgentIds },
                nextDays = overview.nextDays,
                localOnlyHint = Views.showLocalOnlyHint(data, paired),
                doneThisWeek = Views.doneThisWeek(data, today),
            )
        }
    }
}
