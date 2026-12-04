package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.CalendarDay
import io.github.respawnedguy.familyapp.domain.CalendarFormat
import io.github.respawnedguy.familyapp.domain.DateFormat
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.Reminder
import io.github.respawnedguy.familyapp.domain.ReminderKind
import io.github.respawnedguy.familyapp.domain.ReminderPlanner
import io.github.respawnedguy.familyapp.domain.TodayContent
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.Tab
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.cal_apply
import io.github.respawnedguy.familyapp.resources.cal_open
import io.github.respawnedguy.familyapp.resources.today_done_week
import io.github.respawnedguy.familyapp.resources.today_everyone
import io.github.respawnedguy.familyapp.resources.today_inbox
import io.github.respawnedguy.familyapp.resources.today_next
import io.github.respawnedguy.familyapp.resources.today_to_upcoming
import io.github.respawnedguy.familyapp.resources.today_todo
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlinx.datetime.LocalDate

/**
 * "Heute" as one view (Nils, 30.11.2026, docs/gestaltung/termine-aufgaben): the same at any hour,
 * because someone back from a night shift sleeps in the afternoon. In this order:
 * 1. Heute bei allen: every appointment of the family today, so anyone can step in,
 * 2. Eingang: what still needs a decision (HITL, "komplett später"),
 * 3. Zu tun für dich: what the reminder rules call urgent (with "Übernehmen" where someone else's
 *    deadline passed), then the person's other tasks,
 * 4. Nächste 7 Tage: the appointments of the following days.
 * Every line opens the entry (Nils, 03.12.2026: no list just to look at). A section without
 * content is not shown at all; with nothing at all the screen stays empty (Nils, 04.12.2026, [TodayContent]).
 */
@Composable
fun TodayScreen(data: FamilyData, model: AppModel, photos: PhotoLoader?, reducedMotion: Boolean) {
    val today = model.today()
    val planner = remember { ReminderPlanner() }
    val paired = LocalSync.current?.controller?.status?.collectAsState()?.value?.paired ?: false
    val content = TodayContent.of(data, today, planner, paired)
    val meals = rememberTodayMeals(data, model)
    // Held here, not in a row: the dialog stays open when a new date takes the entry off the list.
    var opened by remember { mutableStateOf<String?>(null) }
    val open: (String) -> Unit = { opened = it }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        // Nothing to show means nothing is shown: no "all done" line either (Nils, 04.12.2026).
        if (content.isEmpty && !meals.shown) return@LazyColumn
        // Weekday, date and week stand in the top bar; here the family at one glance (A organisch).
        if (content.tiles.isNotEmpty()) {
            item(key = 1) { PersonTilesRow(content.tiles) { model.people.openPortfolio(it) } }
        }
        calendarSection(Res.string.today_everyone, content.everyone, data, key = 2, open)
        // New captures right below today's appointments: deciding them is the one step a fresh
        // entry needs, so it must not hide under the meals and the to-do list.
        inboxSection(Res.string.today_inbox, content.inbox) { item ->
            Box(if (reducedMotion) Modifier else Modifier.animateItem()) { InboxCard(item, data, model, photos) }
        }
        if (content.localOnlyHint) item(key = 4) { LocalOnlyCard(model) }
        // Today's dish waits here at app start, never as a notification (Nils, 26.11.2026).
        if (meals.shown) item(key = 5) { TodayMealsCard(meals, data, model) }
        todoSection(Res.string.today_todo, content, data, planner, model, open) { item ->
            Box(if (reducedMotion) Modifier else Modifier.animateItem()) {
                TaskRow(item, data, model, photos, showAssignee = false, takeOver = false)
            }
        }
        nextDaysSection(Res.string.today_next, content.nextDays, data, today, model, open)
        if (content.doneThisWeek > 0) item(key = 13) { DoneThisWeek(content.doneThisWeek) }
    }
    OpenedDialog(opened, data, model, photos) { opened = null }
}

private fun LazyListScope.calendarSection(
    title: StringResource,
    entries: List<Item>,
    data: FamilyData,
    key: Int,
    open: (String) -> Unit,
) {
    if (entries.isEmpty()) return
    item(key = key) { SectionHeader(stringResource(title), entries.size) }
    items(entries, key = { "t-${it.id}" }) { item ->
        CalendarRow(item, data, own = data.selfId in item.people) { open(item.id) }
    }
}

private fun LazyListScope.inboxSection(
    title: StringResource,
    inbox: List<Item>,
    card: @Composable LazyItemScope.(Item) -> Unit,
) {
    if (inbox.isEmpty()) return
    item(key = 8) { SectionHeader(stringResource(title), inbox.size) }
    items(inbox, key = { it.id }) { card(it) }
}

@Suppress("LongParameterList") // one section of the list, its callbacks come from the screen
private fun LazyListScope.todoSection(
    title: StringResource,
    content: TodayContent,
    data: FamilyData,
    planner: ReminderPlanner,
    model: AppModel,
    open: (String) -> Unit,
    row: @Composable LazyItemScope.(Item) -> Unit,
) {
    if (content.urgent.isEmpty() && content.mine.isEmpty()) return
    item(key = 6) { SectionHeader(stringResource(title), content.urgent.size + content.mine.size) }
    items(content.urgent, key = { "u-${it.itemId}" }) { r -> UrgentRow(r, data, planner, model) { open(r.itemId) } }
    items(content.mine, key = { it.id }) { row(it) }
}

@Suppress("LongParameterList") // one section of the list, its callbacks come from the screen
private fun LazyListScope.nextDaysSection(
    title: StringResource,
    days: List<CalendarDay>,
    data: FamilyData,
    today: LocalDate,
    model: AppModel,
    open: (String) -> Unit,
) {
    if (days.isEmpty()) return
    item(key = 10) { SectionHeader(stringResource(title)) }
    days.forEach { day ->
        item(key = "d${day.date}") { DayHeading(day.date, today) }
        items(day.entries, key = { "n-${it.id}" }) { item ->
            CalendarRow(item, data, own = data.selfId in item.people) { open(item.id) }
        }
    }
    item(key = 12) {
        OutlinedButton(
            onClick = { model.select(Tab.UPCOMING) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
        ) { Text(stringResource(Res.string.today_to_upcoming)) }
    }
}

@Composable
private fun DoneThisWeek(count: Int) {
    val c = LocalFamilyColors.current
    Text(
        stringResource(Res.string.today_done_week, count),
        Modifier.fillMaxWidth().padding(top = 16.dp),
        color = c.textSecondary, fontSize = 14.sp,
    )
}

/**
 * One urgent entry under "Zu tun für dich". Someone else's passed deadline gets the only loud
 * button, "Übernehmen"; the line itself opens the entry for anything else.
 */
@Composable
private fun UrgentRow(r: Reminder, data: FamilyData, planner: ReminderPlanner, model: AppModel, onOpen: () -> Unit) {
    val c = LocalFamilyColors.current
    val item = data.items.firstOrNull { it.id == r.itemId } ?: return
    val othersOverdue = r.kind == ReminderKind.ESCALATED && item.assignee != data.selfId
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (r.kind == ReminderKind.DUE_TODAY) c.card else c.overdueSoft)
            .clickable(onClickLabel = stringResource(Res.string.cal_open), role = Role.Button, onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(r.title, fontSize = 15.sp, color = c.text, fontWeight = FontWeight.Medium)
            val color = if (r.kind == ReminderKind.DUE_TODAY) c.textSecondary else c.overdue
            Text(planner.reason(r, data), fontSize = 13.sp, color = color)
        }
        if (othersOverdue) Button(onClick = { model.takeOver(item) }) { Text(stringResource(Res.string.cal_apply)) }
        else PeopleDots(data, item.people)
    }
}

/** "Heute", "Morgen" or the weekday, with the date: the heading of one day in a list. */
@Composable
internal fun DayHeading(date: LocalDate, today: LocalDate) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(CalendarFormat.dayHeading(date, today), color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(DateFormat.short(date), color = c.textSecondary, fontSize = 13.sp)
    }
}

