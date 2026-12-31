package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.Item
import io.github.respawnedguy.familyapp.domain.Load
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.family_load_done
import io.github.respawnedguy.familyapp.resources.family_open_count
import io.github.respawnedguy.familyapp.resources.family_open_count_event
import io.github.respawnedguy.familyapp.resources.family_open_count_events
import io.github.respawnedguy.familyapp.resources.today_tile_open
import io.github.respawnedguy.familyapp.resources.today_tile_overdue
import org.jetbrains.compose.resources.stringResource

/**
 * One person in the load card: name and bar, the number of open tasks large at the end, like on the
 * tiles of "Heute". Overdue is written out in red below the bar; inside the bar red hardly stood out
 * from the person's colour (contrast 1.0 to 1.4).
 */
@Composable
internal fun LoadRow(load: Load, maxOpen: Int, selected: Boolean, onClick: (() -> Unit)?) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.Chip))
            .background(if (selected) c.background else c.card)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PersonDot(load.member, 28.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(load.member.name, color = c.text, fontSize = 15.sp)
            LoadBar(load, maxOpen)
            if (load.overdue > 0) {
                Text(
                    stringResource(Res.string.today_tile_overdue, load.overdue),
                    color = c.overdue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            if (load.doneThisWeek > 0) {
                Text(
                    stringResource(Res.string.family_load_done, load.doneThisWeek),
                    color = c.textSecondary, fontSize = 13.sp,
                )
            }
        }
        Column(Modifier.widthIn(min = 40.dp), horizontalAlignment = Alignment.End) {
            Text(load.open.toString(), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(Res.string.today_tile_open), color = c.textSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LoadBar(load: Load, maxOpen: Int) {
    val c = LocalFamilyColors.current
    val shape = RoundedCornerShape(7.dp)
    Box(Modifier.fillMaxWidth().height(14.dp).clip(shape).background(c.chip)) {
        val share = load.open.toFloat() / maxOpen
        Box(Modifier.fillMaxHeight().fillMaxWidth(share).clip(shape).background(c.person(load.member.colorIndex)))
    }
}

/** "3 offen · 2 Termine": the list below also holds the appointments, "offen" never counts them. */
@Composable
internal fun openCounts(listed: List<Item>): String {
    val events = listed.count { it.isEvent }
    val open = listed.size - events
    return when (events) {
        0 -> stringResource(Res.string.family_open_count, open)
        1 -> stringResource(Res.string.family_open_count_event, open)
        else -> stringResource(Res.string.family_open_count_events, open, events)
    }
}
