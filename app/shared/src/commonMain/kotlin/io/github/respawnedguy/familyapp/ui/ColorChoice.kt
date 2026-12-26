package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.respawnedguy.familyapp.domain.Member
import io.github.respawnedguy.familyapp.domain.PERSON_COLOR_COUNT

private const val PER_ROW = 4

/** The person's dot in every colour to pick from, 48 dp each, in rows of four. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColorChoice(member: Member, selected: Int, onPick: (Int) -> Unit) {
    val c = LocalFamilyColors.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = PER_ROW,
    ) {
        repeat(PERSON_COLOR_COUNT) { i ->
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(if (i == selected) c.text else c.card)
                    .clickable { onPick(i) }
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) { PersonDot(member.copy(colorIndex = i), 40.dp) }
        }
    }
}
