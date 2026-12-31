package io.github.respawnedguy.familyapp.ui

import io.github.respawnedguy.familyapp.domain.Choices
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.CalendarFormat
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.MemberKind
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.cal_all_day
import io.github.respawnedguy.familyapp.resources.cal_all_day_event
import io.github.respawnedguy.familyapp.resources.cal_apply
import io.github.respawnedguy.familyapp.resources.cal_done
import io.github.respawnedguy.familyapp.resources.cal_no_event
import io.github.respawnedguy.familyapp.resources.cal_open
import io.github.respawnedguy.familyapp.resources.cal_time_at
import io.github.respawnedguy.familyapp.resources.cal_time_pick
import io.github.respawnedguy.familyapp.resources.cal_time_question
import io.github.respawnedguy.familyapp.resources.cal_time_title
import io.github.respawnedguy.familyapp.resources.cal_who_question
import io.github.respawnedguy.familyapp.resources.cal_who_set
import io.github.respawnedguy.familyapp.resources.common_cancel
import io.github.respawnedguy.familyapp.resources.family_member_self
import org.jetbrains.compose.resources.stringResource
import kotlinx.datetime.LocalTime

private const val DOT_OVERLAP = 0.3f
private const val DEFAULT_HOUR = 9
private const val LINE_HEIGHT = 1.2f
private const val TIME_SCALE = 1.1f

/**
 * Everyone an entry involves: colour and initial per person, overlapping like in the concept
 * (docs/gestaltung/termine-aufgaben). Screen readers hear the names once, not every dot.
 */
@Composable
fun PeopleDots(data: FamilyData, ids: List<String>, size: Dp = 21.dp, modifier: Modifier = Modifier) {
    val c = LocalFamilyColors.current
    val members = ids.mapNotNull { data.member(it) }
    // Nobody yet: the dashed circle with "?" says the responsibility is still open.
    if (members.isEmpty()) {
        PersonDot(null, size, modifier)
        return
    }
    val step = size * (1 - DOT_OVERLAP)
    Box(
        modifier.width(size + step * (members.size - 1)).clearAndSetSemantics {
            contentDescription = members.joinToString { it.name }
        },
    ) {
        members.forEachIndexed { i, m ->
            // A ring in the background colour keeps overlapping dots apart.
            PersonDot(m, size, Modifier.offset(x = step * i).border(2.dp, c.background, CircleShape))
        }
    }
}

/** Background of an entry: the first person's light lane colour, text keeps full contrast on it. */
@Composable
fun personTint(data: FamilyData, item: Item): Color {
    val c = LocalFamilyColors.current
    val first = item.people.firstNotNullOfOrNull { data.member(it) } ?: return c.card
    return c.lane(first.colorIndex)
}

/** Second line of a calendar row; only [overdue] ones are red. */
class RowNote(val text: String, val overdue: Boolean = false)

/** Wide enough for "18:30" in 17 sp and "ganztags" in 13 sp. */
private val LeadWidth = 55.dp + 8.dp

/**
 * One calendar line: start time (or "ganztags", "Frist"), the full title and everyone involved.
 * The whole line opens the entry (Nils, 03.12.2026: no list just to look at).
 */
@Composable
fun CalendarRow(item: Item, data: FamilyData, own: Boolean, note: RowNote? = null, onOpen: () -> Unit) {
    val c = LocalFamilyColors.current
    val large = largeFont()
    val openLabel = stringResource(Res.string.cal_open)
    val lead: @Composable (Modifier) -> Unit = { m ->
        Text(
            CalendarFormat.lead(item), m,
            color = c.text,
            // The time is what people look for; the words "Frist" and "ganztags" stay small.
            fontSize = if (item.hasClockTime) 17.sp else 13.sp, fontWeight = FontWeight.Bold,
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 55.dp)
            .clip(RoundedCornerShape(Radius.Card)).background(personTint(data, item))
            .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Own appointments carry a dark stroke on the left, like in the concept.
        if (own) Box(Modifier.width(3.dp).heightIn(min = 34.dp).clip(RoundedCornerShape(2.dp)).background(c.text))
        if (!large) lead(Modifier.width(LeadWidth))
        Column(Modifier.weight(1f)) {
            if (large) lead(Modifier)
            Text(item.title, color = c.text, fontSize = 15.sp)
            note?.let {
                Text(
                    it.text,
                    color = if (it.overdue) c.overdue else c.textSecondary,
                    fontSize = if (it.overdue) 15.sp else 13.sp,
                    fontWeight = if (it.overdue) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
        PeopleDots(data, item.people)
    }
}

/**
 * Chips for appointments in the entry dialog: start time (or all day, or back to a task) and,
 * for an appointment, who takes part. Kept apart from the dialog so it stays short.
 */
@Composable
fun EventChips(item: Item, data: FamilyData, model: AppModel) {
    TimeChip(item) { time, allDay -> model.setTime(item, time, allDay) }
    if (item.isEvent && data.members.size > 1) ParticipantsChip(item, data) { model.setParticipants(item, it) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeChip(item: Item, onPick: (LocalTime?, Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val label = when {
        item.time != null -> stringResource(Res.string.cal_time_at, CalendarFormat.time(item.time))
        item.isEvent -> stringResource(Res.string.cal_all_day)
        else -> stringResource(Res.string.cal_time_question)
    }
    Box {
        DecisionChip(label = label, missing = !item.isEvent, suggested = false, onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(Res.string.cal_time_pick)) }, onClick = {
                open = false
                picker = true
            })
            if (Choices.allDay(item)) {
                DropdownMenuItem(text = { Text(stringResource(Res.string.cal_all_day_event)) }, onClick = {
                    open = false
                    onPick(null, true)
                })
            }
            if (item.isEvent) {
                DropdownMenuItem(text = { Text(stringResource(Res.string.cal_no_event)) }, onClick = {
                    open = false
                    onPick(null, false)
                })
            }
        }
    }
    if (picker) {
        val state = rememberTimePickerState(
            initialHour = item.time?.hour ?: DEFAULT_HOUR,
            initialMinute = item.time?.minute ?: 0,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { picker = false },
            title = { Text(stringResource(Res.string.cal_time_title)) },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = { picker = false; onPick(LocalTime(state.hour, state.minute), false) }) {
                    Text(stringResource(Res.string.cal_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { picker = false }) { Text(stringResource(Res.string.common_cancel)) }
            },
        )
    }
}

/** "Wer ist dabei?": several people per appointment, each one a 48 dp checkbox row. */
@Composable
private fun ParticipantsChip(item: Item, data: FamilyData, onPick: (List<String>) -> Unit) {
    val c = LocalFamilyColors.current
    var open by remember { mutableStateOf(false) }
    val people = item.people
    DecisionChip(
        label = stringResource(if (people.isEmpty()) Res.string.cal_who_question else Res.string.cal_who_set),
        missing = people.isEmpty(),
        suggested = false,
        onClick = { open = true },
        leading = if (people.isEmpty()) null else { { PeopleDots(data, people, 21.dp) } },
    )
    if (open) {
        val chosen = remember(item.id) { mutableStateListOf<String>().apply { addAll(people) } }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(Res.string.cal_who_question)) },
            text = {
                Column {
                    data.members.sortedBy { it.kind != MemberKind.ADULT }.forEach { m ->
                        val on = m.id in chosen
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 55.dp)
                                .toggleable(value = on, role = Role.Checkbox) {
                                    if (on) chosen.remove(m.id) else chosen.add(m.id)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(13.dp),
                        ) {
                            Checkbox(checked = on, onCheckedChange = null)
                            PersonDot(m, 21.dp)
                            val self = stringResource(Res.string.family_member_self, m.name)
                            val name = if (m.id == data.selfId) self else m.name
                            Text(name, color = c.text, fontSize = 16.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false; onPick(chosen.toList()) }) {
                    Text(stringResource(Res.string.cal_done))
                }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(Res.string.common_cancel)) }
            },
        )
    }
}

/** Starts at a clock time, so its lead is "14:00" and not a word. */
private val Item.hasClockTime: Boolean get() = isEvent && time != null

/** One entry inside a day tile: time line with the people, title below, never cut to "Sch…". */
@Composable
fun TileEntry(item: Item, data: FamilyData, small: Boolean) {
    val c = LocalFamilyColors.current
    val size = if (small) 11.sp else 12.sp
    Column(Modifier.padding(bottom = 5.dp).semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                CalendarFormat.lead(item), Modifier.weight(1f),
                color = c.text,
                fontSize = if (item.hasClockTime) size * TIME_SCALE else size,
                fontWeight = FontWeight.Bold, maxLines = 1,
            )
            PeopleDots(data, item.people, if (small) 13.dp else 13.dp)
        }
        Text(
            item.title, color = c.text, fontSize = size, lineHeight = size * LINE_HEIGHT,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
