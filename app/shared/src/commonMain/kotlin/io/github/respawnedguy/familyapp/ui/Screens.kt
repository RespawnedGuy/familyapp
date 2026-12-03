package io.github.respawnedguy.familyapp.ui

import io.github.respawnedguy.familyapp.resources.urgent_title
import io.github.respawnedguy.familyapp.resources.item_open
import io.github.respawnedguy.familyapp.resources.family_people_hint
import io.github.respawnedguy.familyapp.resources.search_contacts
import io.github.respawnedguy.familyapp.domain.contacts.ContactViews
import io.github.respawnedguy.familyapp.resources.local_only_later
import io.github.respawnedguy.familyapp.resources.local_only_setup
import io.github.respawnedguy.familyapp.resources.local_only_text
import io.github.respawnedguy.familyapp.resources.local_only_title
import org.jetbrains.compose.resources.stringResource
import io.github.respawnedguy.familyapp.resources.Res
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.respawnedguy.familyapp.domain.ReminderPlanner
import io.github.respawnedguy.familyapp.domain.ReminderKind
import io.github.respawnedguy.familyapp.domain.Reminder
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.DateFormat
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.ItemStatus
import io.github.respawnedguy.familyapp.domain.Member
import io.github.respawnedguy.familyapp.domain.MemberKind
import io.github.respawnedguy.familyapp.domain.PERSON_COLOR_COUNT
import io.github.respawnedguy.familyapp.domain.Views
import io.github.respawnedguy.familyapp.domain.Load
import io.github.respawnedguy.familyapp.presentation.AppModel

private val ListPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)

/** Start screen: inbox on top, then "Meins" (design: idea taken over from variant B). */
@Composable
fun TodayScreen(data: FamilyData, model: AppModel, photos: PhotoLoader?, reducedMotion: Boolean) {
    val c = LocalFamilyColors.current
    val inbox = Views.inbox(data)
    val mine = Views.mine(data)
    val planner = remember { ReminderPlanner() }
    val paired = LocalSync.current?.controller?.status?.collectAsState()?.value?.paired ?: false
    val urgent = planner.urgent(data, model.today())
    // Held here, not in the card: the dialog stays open when a new date takes the entry off the list.
    var opened by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        // What matters today waits here instead of in many notifications (Nils, 26.11.2026).
        if (urgent.isNotEmpty()) {
            item(key = "urgent") { UrgentCard(urgent, data, planner) { opened = it } }
        }
        if (Views.showLocalOnlyHint(data, paired)) {
            item(key = "local-only") { LocalOnlyCard(model) }
        }
        // Today's dish and a pointer to the meal suggestions wait here at app start, never as a
        // notification; the suggestions themselves live above the shopping list (Familie › Einkauf).
        item { TodayMealsCard(data, model) }
        item(key = "h-inbox") { SectionHeader("Eingang", inbox.size) }
        if (inbox.isEmpty()) {
            item(key = "e-inbox") { EmptyNote("Alles sortiert. Darüber musst du gerade nicht nachdenken.") }
        }
        items(inbox, key = { it.id }) { item ->
            Box(if (reducedMotion) Modifier else Modifier.animateItem()) {
                InboxCard(item, data, model, photos, reducedMotion)
            }
        }
        item(key = "h-mine") { SectionHeader("Meins", mine.size) }
        if (mine.isEmpty()) {
            item(key = "e-mine") { EmptyNote("Nichts offen für dich.") }
        }
        items(mine, key = { it.id }) { item ->
            Box(if (reducedMotion) Modifier else Modifier.animateItem()) {
                TaskRow(item, data, model, photos, reducedMotion, showAssignee = false, takeOver = false)
            }
        }
        item(key = "done") {
            Text(
                "Diese Woche erledigt: ${Views.doneThisWeek(data, model.today())}",
                Modifier.fillMaxWidth().padding(top = 16.dp),
                color = c.textSecondary, fontSize = 14.sp,
            )
        }
    }
    opened?.let { id ->
        data.items.firstOrNull { it.id == id }?.let { ItemDialog(it, data, model, photos) { opened = null } }
    }
}

/** P1-11: one quiet card, no notification; "Später" puts it aside for 30 more entries. */
@Composable
private fun LocalOnlyCard(model: AppModel) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(c.card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(Res.string.local_only_title), Modifier.semantics { heading() },
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.text,
        )
        Text(
            stringResource(Res.string.local_only_text),
            fontSize = 14.sp, color = c.textSecondary,
        )
        val setup: @Composable () -> Unit = {
            OutlinedButton(onClick = { model.openSettings(); model.chooseBackupFolder() }) {
                Text(stringResource(Res.string.local_only_setup))
            }
        }
        val later: @Composable () -> Unit = {
            TextButton(onClick = { model.dismissLocalOnlyHint() }) { Text(stringResource(Res.string.local_only_later)) }
        }
        // At large font sizes the two buttons do not fit side by side on narrow phones.
        if (largeFont()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { setup(); later() }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { setup(); later() }
        }
    }
}

/**
 * "Heute wichtig". Every line opens the entry, so you can act right away (done, new date, take
 * over) instead of hunting for it in the lists below (Nils, 03.12.2026: no list just to look at).
 */
@Composable
private fun UrgentCard(
    urgent: List<Reminder>,
    data: FamilyData,
    planner: ReminderPlanner,
    onOpen: (String) -> Unit,
) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(c.card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(Res.string.urgent_title), Modifier.semantics { heading() },
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.text,
        )
        val openLabel = stringResource(Res.string.item_open)
        urgent.forEach { r ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = openLabel, role = Role.Button) { onOpen(r.itemId) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, fontSize = 15.sp, color = c.text, fontWeight = FontWeight.Medium)
                    val color = if (r.kind == ReminderKind.DUE_TODAY) c.textSecondary else c.overdue
                    Text(planner.reason(r, data), fontSize = 13.sp, color = color)
                }
                // Visual hint that the line opens; the click label already says so to screen readers.
                Text(
                    "›", Modifier.padding(start = 8.dp).clearAndSetSemantics {},
                    fontSize = 22.sp, color = c.textTertiary,
                )
            }
        }
    }
}

/**
 * Tab "Personen" under Familie: everybody in the family, adding and changing people, and the way
 * into each portfolio (what to know to step in, docs/kontakte-und-portfolio.md).
 */
@Composable
internal fun FamilyPeople(data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Member?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(Res.string.family_people_hint),
                    fontSize = 13.sp, color = c.textSecondary,
                )
                OutlinedButton(onClick = { adding = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Person hinzufügen")
                }
            }
        }
        items(data.members, key = { "p-${it.id}" }) { member ->
            val open = Views.openFor(data, member.id)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(c.card)
                    .clickable { model.people.openPortfolio(member.id) }.padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PersonDot(member, 36.dp)
                Column(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp).weight(1f)) {
                    Text(memberName(member, data), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    val kind = if (member.kind == MemberKind.CHILD) "Kind" else "Erwachsen"
                    val device = if (member.hasDevice) "eigenes Handy" else "ohne eigenes Handy"
                    Text("$kind · $device · ${open.size} offen", color = c.textTertiary, fontSize = 12.sp)
                }
                Text(
                    "Ändern",
                    Modifier.heightIn(min = 48.dp).clickable { editing = member }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    color = c.accent, fontSize = 13.sp,
                )
            }
        }
    }

    if (adding) MemberDialog(null, data, onDismiss = { adding = false }) { name, _, kind ->
        model.addMember(name, kind)
        adding = false
    }
    editing?.let { m ->
        MemberDialog(m, data, onDismiss = { editing = null }, onRemove = if (m.id != data.selfId) ({ model.removeMember(m.id); editing = null }) else null) { name, color, kind ->
            model.updateMember(m.id, name, color, kind)
            editing = null
        }
    }
}

@Composable
private fun MemberDialog(
    member: Member?,
    data: FamilyData,
    onDismiss: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onSave: (String, Int, MemberKind) -> Unit,
) {
    val c = LocalFamilyColors.current
    var name by remember { mutableStateOf(member?.name ?: "") }
    var kind by remember { mutableStateOf(member?.kind ?: MemberKind.ADULT) }
    var color by remember { mutableStateOf(member?.colorIndex ?: 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (member == null) "Person hinzufügen" else "Person ändern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                // One radio group with whole-option targets of at least 48 dp (P1-6).
                Row(Modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                    listOf(MemberKind.ADULT to "Erwachsen", MemberKind.CHILD to "Kind").forEach { (k, label) ->
                        Row(
                            Modifier.heightIn(min = 48.dp)
                                .selectable(selected = kind == k, role = Role.RadioButton) { kind = k }
                                .padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = kind == k, onClick = null)
                            Text(label, Modifier.padding(start = 8.dp))
                        }
                    }
                }
                if (member != null) {
                    Text("Farbe", fontSize = 13.sp, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0 until PERSON_COLOR_COUNT).forEach { i ->
                            Box(
                                Modifier.size(48.dp).clip(RoundedCornerShape(24.dp))
                                    .background(if (i == color) c.text else c.card)
                                    .clickable { color = i }
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center,
                            ) { PersonDot(member.copy(colorIndex = i, name = name.ifBlank { member.name }), 40.dp) }
                        }
                    }
                }
                if (member == null) {
                    Text(
                        "Ohne eigenes Handy (Kind, Oma) genügt der Name.",
                        fontSize = 12.sp, color = c.textTertiary,
                    )
                    InviteWithPhoneButton(onDismiss)
                }
                if (onRemove != null) TextButton(onClick = onRemove) { Text("Aus der Familie entfernen", color = c.overdue) }
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name, color, kind) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Six weeks by calendar week; open responsibility is a dashed circle with a question mark. */
@Composable
fun UpcomingScreen(data: FamilyData, model: AppModel, photos: PhotoLoader? = null) {
    val c = LocalFamilyColors.current
    val today = model.today()
    val weeks = Views.upcoming(data, today)
    var opened by remember { mutableStateOf<String?>(null) }
    val openLabel = stringResource(Res.string.item_open)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        item { UpcomingMeals(data, model) }
        weeks.forEach { week ->
            item(key = "w-${week.monday}") { SectionHeader(DateFormat.weekLabel(week.monday)) }
            if (week.items.isEmpty()) {
                item(key = "we-${week.monday}") { Text("Nichts mit Datum.", color = c.textTertiary, fontSize = 14.sp) }
            }
            items(week.items, key = { "u-${it.id}" }) { item ->
                val overdue = DateFormat.overdue(item.due!!, today)
                val large = largeFont()
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(c.card)
                        .clickable(onClickLabel = openLabel, role = Role.Button) { opened = item.id }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val overdueOpen = overdue != null && item.status == ItemStatus.OPEN
                    val dateColor = if (overdueOpen) c.overdue else c.textSecondary
                    val date: @Composable (Modifier) -> Unit = { m ->
                        Text(
                            DateFormat.short(item.due),
                            m,
                            color = dateColor,
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        )
                    }
                    // With large fonts the date goes above the title; beside it the title column
                    // would be too narrow for words like "Tabletten" (P1-4).
                    if (!large) date(Modifier.width(84.dp))
                    Column(Modifier.weight(1f)) {
                        if (large) date(Modifier)
                        // No line limit: the whole title is readable without opening the entry.
                        Text(item.title, color = c.text, fontSize = 15.sp)
                        val note = buildList {
                            if (item.status == ItemStatus.INBOX) add("noch nicht bestätigt")
                            if (overdue != null && item.status == ItemStatus.OPEN) add(overdue)
                        }
                        if (note.isNotEmpty()) Text(note.joinToString(" · "), color = c.textTertiary, fontSize = 12.sp)
                    }
                    PersonDot(data.member(item.assignee), 28.dp)
                }
            }
        }
    }
    opened?.let { id ->
        data.items.firstOrNull { it.id == id }?.let { ItemDialog(it, data, model, photos) { opened = null } }
    }
}

/**
 * One person in the load card. With large fonts (P1-4) name, bar and counts are stacked; side by
 * side they would push the counts off a narrow screen.
 */
@Composable
internal fun LoadRow(load: Load, maxOpen: Int, selected: Boolean, onClick: () -> Unit) {
    val c = LocalFamilyColors.current
    val open = if (load.overdue > 0) "${load.open} · ${load.overdue} überfällig" else "${load.open} offen"
    val counts = if (load.doneThisWeek > 0) "$open · ${load.doneThisWeek} erledigt" else open
    val countsColor = if (load.overdue > 0) c.overdue else c.textSecondary
    val rowModifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(if (selected) c.background else c.card)
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp, horizontal = 4.dp)
    if (largeFont()) {
        Column(rowModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonDot(load.member, 28.dp)
                Text(load.member.name, Modifier.weight(1f).padding(start = 8.dp), color = c.text, fontSize = 14.sp)
            }
            LoadBar(load, maxOpen, Modifier.fillMaxWidth())
            Text(counts, color = countsColor, fontSize = 13.sp)
        }
    } else {
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
            PersonDot(load.member, 28.dp)
            Text(load.member.name, Modifier.width(80.dp).padding(start = 8.dp), color = c.text, fontSize = 14.sp)
            LoadBar(load, maxOpen, Modifier.weight(1f))
            Text(counts, Modifier.padding(start = 8.dp), color = countsColor, fontSize = 13.sp)
        }
    }
}

@Composable
private fun LoadBar(load: Load, maxOpen: Int, modifier: Modifier) {
    val c = LocalFamilyColors.current
    Box(modifier.height(14.dp).clip(RoundedCornerShape(7.dp)).background(c.background)) {
        Row(Modifier.fillMaxHeight().fillMaxWidth(load.open.toFloat() / maxOpen)) {
            val calm = load.open - load.overdue
            if (calm > 0) Box(Modifier.weight(calm.toFloat()).fillMaxHeight().background(c.person(load.member.colorIndex)))
            if (load.overdue > 0) Box(Modifier.weight(load.overdue.toFloat()).fillMaxHeight().background(c.overdue))
        }
    }
}

/** Family knowledge: everything ever captured, including done and dismissed things. */
@Composable
fun SearchScreen(data: FamilyData, model: AppModel, photos: PhotoLoader?) {
    val c = LocalFamilyColors.current
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    val results = Views.search(data, query)
    val contacts = ContactViews.searchContacts(data, query)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Suchen in allem, auch Erledigtem") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            if (contacts.isNotEmpty()) {
                item { SectionHeader(stringResource(Res.string.search_contacts), contacts.size) }
                items(contacts, key = { it.id }) { contact -> ContactRow(contact, data, model) }
            }
            if (query.isNotBlank() && results.isEmpty() && contacts.isEmpty()) item { EmptyNote("Nichts gefunden.") }
            if (query.isBlank()) item { EmptyNote("${data.items.size} Einträge durchsuchbar.") }
            items(results, key = { it.id }) { item ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(c.card)
                        .clickable { open = item.id }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = c.text, fontSize = 15.sp, maxLines = 2)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusLabel(item, data)
                            item.due?.let { Text(DateFormat.short(it), color = c.textTertiary, fontSize = 12.sp) }
                            Text(ago(item.createdMs, model.repo.now()), color = c.textTertiary, fontSize = 12.sp)
                        }
                    }
                    PersonDot(data.member(item.assignee), 28.dp)
                }
            }
        }
    }
    open?.let { id ->
        data.items.firstOrNull { it.id == id }?.let { ItemDialog(it, data, model, photos) { open = null } }
    }
}
