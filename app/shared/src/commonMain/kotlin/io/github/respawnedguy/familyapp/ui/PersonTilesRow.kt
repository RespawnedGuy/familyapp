package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.PersonTile
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.today_tile_concerns
import io.github.respawnedguy.familyapp.resources.today_tile_open
import io.github.respawnedguy.familyapp.resources.today_tile_open_person
import io.github.respawnedguy.familyapp.resources.today_tile_overdue
import org.jetbrains.compose.resources.stringResource

private const val TILES_PER_ROW = 4
private const val TILES_PER_ROW_LARGE = 2

/**
 * The family at one glance on "Heute" (direction "A, organisch"): one soft tile per person in
 * their lane colour, the number of open things large, overdue written out in red. At 200 % font
 * size the tiles wrap into two columns. A tap opens the person's page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonTilesRow(tiles: List<PersonTile>, onOpen: (String) -> Unit) {
    val perRow = if (largeFont()) TILES_PER_ROW_LARGE else TILES_PER_ROW
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = perRow,
    ) {
        tiles.forEach { tile -> PersonTileBox(tile, Modifier.weight(1f)) { onOpen(tile.member.id) } }
        // Keep the tiles the same width when the last row is not full.
        repeat((perRow - tiles.size % perRow) % perRow) { Column(Modifier.weight(1f)) {} }
    }
}

@Composable
private fun PersonTileBox(tile: PersonTile, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalFamilyColors.current
    val label = stringResource(Res.string.today_tile_open_person, tile.member.name)
    Column(
        modifier.heightIn(min = 48.dp)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 14.dp, bottomStart = 14.dp))
            .background(c.lane(tile.member.colorIndex))
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 8.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonDot(tile.member, 16.dp)
            Text(
                tile.member.name, Modifier.padding(start = 5.dp),
                color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(tile.open.toString(), color = c.text, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        val (text, color) = when {
            tile.overdue > 0 -> stringResource(Res.string.today_tile_overdue, tile.overdue) to c.overdue
            tile.concerns -> stringResource(Res.string.today_tile_concerns) to c.textSecondary
            else -> stringResource(Res.string.today_tile_open) to c.textSecondary
        }
        Text(
            text, color = color, fontSize = 11.sp,
            fontWeight = if (tile.overdue > 0) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
