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
import io.github.respawnedguy.familyapp.domain.Calendar
import io.github.respawnedguy.familyapp.domain.CalendarDay
import io.github.respawnedguy.familyapp.domain.CalendarFormat
import io.github.respawnedguy.familyapp.domain.DateFormat
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.Reminder
import io.github.respawnedguy.familyapp.domain.ReminderKind
import io.github.respawnedguy.familyapp.domain.ReminderPlanner
import io.github.respawnedguy.familyapp.domain.Views
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.Tab
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.today_next
import io.github.respawnedguy.familyapp.resources.upcoming_add
import io.github.respawnedguy.familyapp.resources.upcoming_close
import io.github.respawnedguy.familyapp.resources.upcoming_day_empty
import io.github.respawnedguy.familyapp.resources.upcoming_empty
import io.github.respawnedguy.familyapp.resources.upcoming_list
import io.github.respawnedguy.familyapp.resources.upcoming_more
import io.github.respawnedguy.familyapp.resources.upcoming_new_hint
import io.github.respawnedguy.familyapp.resources.upcoming_open_day
import io.github.respawnedguy.familyapp.resources.upcoming_overdue
import io.github.respawnedguy.familyapp.resources.upcoming_tiles
import io.github.respawnedguy.familyapp.resources.upcoming_today
import io.github.respawnedguy.familyapp.resources.upcoming_until_end
import org.jetbrains.compose.resources.stringResource
import kotlinx.datetime.LocalDate

/**
 * "Demnächst", the only calendar (Nils, 28.11.2026): no flags, no tapping to see what is coming.
 * A switch on top chooses the list (all entries by day and time) or the tiles (7 days large with up
 * to 5 entries, then the rest of the month small with 3, otherwise "+x weitere"); the app remembers
 * it. A tile opens its day as a list, where a new appointment for that day is entered.
 */
@Composable
fun UpcomingScreen(data: FamilyData, model: AppModel, photos: PhotoLoader? = null) {
    val today = model.today()
    val tiles = data.settings.upcomingTiles
    var opened by remember { mutableStateOf<String?>(null) }
    var dayOpen by remember { mutableStateOf<LocalDate?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        item(key = 1) { ViewSwitch(tiles) { model.setUpcomingTiles(it) } }
        item(key = 2) { UpcomingMeals(data, model) }
        if (tiles) tileItems(TileContext(data, today) { dayOpen = it }) else listItems(data, today) { opened = it }
    }
    dayOpen?.let { day ->
        DayDialog(day, data, model, onOpen = { opened = it; dayOpen = null }, onClose = { dayOpen = null })
    }
    OpenedDialog(opened, data, model, photos) { opened = null }
}

/** The entry dialog for the entry with [id], if it still exists. */
@Composable
internal fun OpenedDialog(id: String?, data: FamilyData, model: AppModel, photos: PhotoLoader?, onClose: () -> Unit) {
    id?.let { data.items.firstOrNull { it.id == id } }?.let { ItemDialog(it, data, model, photos, onClose) }
}

private fun LazyListScope.listItems(data: FamilyData, today: LocalDate, onOpen: (String) -> Unit) {
    val overdue = Calendar.overdue(data, today)
    val days = Calendar.list(data, today)
    if (overdue.isNotEmpty()) {
        item(key = 3) { SectionHeader(stringResource(Res.string.upcoming_overdue), overdue.size) }
        items(overdue, key = { "o-${it.id}" }) { item ->
            CalendarRow(item, data, own = false, note = overdueNote(item, today)) { onOpen(item.id) }
        }
    }
    if (days.isEmpty()) item(key = 4) { EmptyNote(stringResource(Res.string.upcoming_empty)) }
    days.forEach { day ->
        item(key = "d-${day.date}") { DayHeading(day.date, today) }
        items(day.entries, key = { "l-${it.id}" }) { item ->
            val note = Calendar.note(item)?.let { RowNote(it) }
            CalendarRow(item, data, own = data.selfId in item.people, note = note) { onOpen(item.id) }
        }
    }
}

private fun overdueNote(item: Item, today: LocalDate): RowNote? =
    item.due?.let { DateFormat.overdue(it, today) }?.let { RowNote(it, overdue = true) }

/** What every tile needs: the data, today for the "Heute" frame, and what a tap opens. */
private class TileContext(val data: FamilyData, val today: LocalDate, val onDay: (LocalDate) -> Unit)

private fun LazyListScope.tileItems(ctx: TileContext) {
    val tiles = Calendar.tiles(ctx.data, ctx.today)
    item(key = 5) { SectionHeader(stringResource(Res.string.today_next)) }
    tiles.big.chunked(BIG_COLUMNS).forEachIndexed { i, row ->
        item(key = "b-$i") { TileRow(row, BIG_COLUMNS, small = false, ctx) }
    }
    if (tiles.small.isNotEmpty()) {
        item(key = 6) {
            SectionHeader(stringResource(Res.string.upcoming_until_end, CalendarFormat.month(tiles.small.last().date)))
        }
        tiles.small.chunked(SMALL_COLUMNS).forEachIndexed { i, row ->
            item(key = "s-$i") { TileRow(row, SMALL_COLUMNS, small = true, ctx) }
        }
    }
}

/** Liste | Kacheln as one selectable group; the choice is stored per phone. */
@Composable
private fun ViewSwitch(tiles: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(c.card)
            .padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val list = stringResource(Res.string.upcoming_list)
        val options = listOf(false to list, true to stringResource(Res.string.upcoming_tiles))
        options.forEach { (value, label) ->
            val on = value == tiles
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) c.background else c.card)
                    .selectable(selected = on, role = Role.Tab, onClick = { onChange(value) }),
                contentAlignment = Alignment.Center,
            ) {
                val color = if (on) c.text else c.textSecondary
                Text(label, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * One row of tiles with equal heights. With large fonts (over 130 %) every tile gets the full width,
 * since two or three columns would cut words apart (P1-4).
 */
@Composable
private fun TileRow(days: List<CalendarDay>, columns: Int, small: Boolean, ctx: TileContext) {
    if (largeFont()) {
        val full = Modifier.fillMaxWidth().padding(vertical = 3.dp)
        Column { days.forEach { DayTile(it, small, full, ctx) } }
        return
    }
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        days.forEach { DayTile(it, small, Modifier.weight(1f).fillMaxHeight(), ctx) }
        repeat(columns - days.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** A day: heading, then up to 5 (large) or 3 (small) entries sorted by time, then "+x weitere". */
@Composable
private fun DayTile(day: CalendarDay, small: Boolean, modifier: Modifier, ctx: TileContext) {
    val c = LocalFamilyColors.current
    val shown = if (small) Calendar.SMALL_SHOWN else Calendar.BIG_SHOWN
    val isToday = day.date == ctx.today
    val openDay = stringResource(Res.string.upcoming_open_day)
    val shape = RoundedCornerShape(if (small) 12.dp else 14.dp)
    Column(
        modifier.heightIn(min = if (small) SMALL_TILE.dp else BIG_TILE.dp).clip(shape)
            .background(if (isToday) c.background else c.card)
            .then(if (isToday) Modifier.border(2.dp, c.text, shape) else Modifier)
            .clickable(onClickLabel = openDay, role = Role.Button) { ctx.onDay(day.date) }
            .padding(horizontal = if (small) 6.dp else 8.dp, vertical = 6.dp),
    ) {
        val heading = if (isToday) {
            stringResource(Res.string.upcoming_today)
        } else {
            "${DateFormat.weekdayShort(day.date)} ${day.date.day}."
        }
        Text(
            heading, Modifier.padding(bottom = 3.dp),
            color = c.text, fontSize = if (small) 12.sp else 13.sp, fontWeight = FontWeight.Bold,
        )
        day.entries.take(shown).forEach { TileEntry(it, ctx.data, small) }
        val hidden = Calendar.hidden(day, shown)
        if (hidden > 0) {
            val size = if (small) 11.sp else 12.sp
            val more = stringResource(Res.string.upcoming_more, hidden)
            Text(more, color = c.textSecondary, fontSize = size, fontWeight = FontWeight.Bold)
        }
    }
}

/** A day from the tiles as a list, with every entry, and a field for a new appointment that day. */
@Composable
private fun DayDialog(
    day: LocalDate,
    data: FamilyData,
    model: AppModel,
    onOpen: (String) -> Unit,
    onClose: () -> Unit,
) {
    val entries = Calendar.on(data, day)
    var text by remember(day) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${CalendarFormat.weekdayLong(day)}, ${DateFormat.dayMonth(day)}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (entries.isEmpty()) EmptyNote(stringResource(Res.string.upcoming_day_empty))
                entries.forEach { item ->
                    CalendarRow(item, data, own = data.selfId in item.people) { onOpen(item.id) }
                }
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text(stringResource(Res.string.upcoming_new_hint)) },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            val add = { model.addAppointment(text, day)?.let { onOpen(it.id) } }
            TextButton(enabled = text.isNotBlank(), onClick = { add() }) {
                Text(stringResource(Res.string.upcoming_add))
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.upcoming_close)) } },
    )
}

private const val BIG_COLUMNS = 2
private const val SMALL_COLUMNS = 3
private const val BIG_TILE = 96
private const val SMALL_TILE = 72
