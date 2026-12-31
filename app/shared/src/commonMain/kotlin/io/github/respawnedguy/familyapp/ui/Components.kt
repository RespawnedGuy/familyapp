package io.github.respawnedguy.familyapp.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.Member
import io.github.respawnedguy.familyapp.domain.Source
import kotlin.math.max
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.presentation.KitchenRoute
import io.github.respawnedguy.familyapp.presentation.PeopleRoute
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.common_settings
import org.jetbrains.compose.resources.stringResource

private const val DASH = 8f
private const val DASH_GAP = 5f
private const val DOT_INITIAL_SCALE = 0.45f
private const val DOT_QUESTION_SCALE = 0.5f

/** Person dot: fixed colour plus initial, so colour is never the only signal (design D6). */
@Composable
fun PersonDot(member: Member?, size: Dp = 21.dp, modifier: Modifier = Modifier) {
    val c = LocalFamilyColors.current
    if (member == null) {
        // Open responsibility: dashed circle with a question mark (design "Demnächst").
        Box(
            modifier.size(size).dashedBorder(c.textSecondary, size / 2),
            contentAlignment = Alignment.Center,
        ) {
            val questionSize = with(LocalDensity.current) { (size * DOT_QUESTION_SCALE).toSp() }
            Text(
                "?",
                color = c.textSecondary,
                fontSize = questionSize,
                lineHeight = questionSize,
                fontWeight = FontWeight.Bold,
            )
        }
        return
    }
    Box(
        modifier.size(size).clip(CircleShape).background(c.person(member.colorIndex))
            .clearAndSetSemantics { contentDescription = member.name },
        contentAlignment = Alignment.Center,
    ) {
        val initialSize = with(LocalDensity.current) { (size * DOT_INITIAL_SCALE).toSp() }
        Text(
            member.initial,
            color = if (c.dark) c.background else Color.White,
            // The dot has a fixed size, so its initial must not grow with the system font size
            // (it would be cut off at 200 %, P1-4). The name is read out via contentDescription.
            fontSize = initialSize,
            lineHeight = initialSize,
            fontWeight = FontWeight.Bold,
        )
    }
}

fun Modifier.dashedBorder(color: Color, radius: Dp, width: Dp = 2.dp): Modifier = drawBehind {
    val stroke = Stroke(width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH, DASH_GAP)))
    drawRoundRect(color = color, style = stroke, cornerRadius = CornerRadius(radius.toPx()))
}

/**
 * Quiet section label with its count at the end ("Gehört noch niemandem   3"): hierarchy comes from
 * the screen title and the entries, not from a loud badge (direction "A, organisch").
 */
@Composable
fun SectionHeader(title: String, count: Int? = null, modifier: Modifier = Modifier) {
    val c = LocalFamilyColors.current
    Row(
        modifier.fillMaxWidth().padding(top = 21.dp, bottom = 8.dp, start = 5.dp, end = 5.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
        if (count != null && count > 0) {
            Text(count.toString(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.textSecondary)
        }
    }
}

@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    val c = LocalFamilyColors.current
    Text(
        text,
        modifier.fillMaxWidth().padding(vertical = 13.dp, horizontal = 8.dp),
        color = c.textSecondary,
        fontSize = 15.sp,
        textAlign = TextAlign.Center,
    )
}

/**
 * Chip on a card. Missing values are dashed questions ("Wer kümmert sich?"), rule suggestions are
 * dashed with the value, decisions by a person are solid.
 */
@Composable
fun DecisionChip(
    label: String,
    missing: Boolean,
    suggested: Boolean,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val c = LocalFamilyColors.current
    val shape = RoundedCornerShape(Radius.Chip)
    // 48 dp: minimum touch target (Material, WCAG 2.5.8 with margin; quality plan P1-6).
    val base = Modifier.heightIn(min = 55.dp).clip(shape)
    val bordered = if (missing || suggested) base.dashedBorder(if (missing) c.textSecondary else c.accent, Radius.Chip)
    else base.background(c.chip)
    Row(
        bordered.clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        leading?.invoke()
        // What is known (date, person) reads larger than what is still a question.
        Text(label, color = if (missing) c.textSecondary else c.text, fontSize = if (missing) 14.sp else 16.sp)
    }
}

fun sourceLabel(source: Source): String = when (source) {
    Source.VOICE -> "Gesprochen"
    Source.PHOTO -> "Foto"
    Source.TEXT -> "Getippt"
    Source.SHARE -> "Geteilt"
}

/** "gerade eben", "vor 5 Min.", "vor 3 Std.", "vor 2 Tagen". */
fun ago(thenMs: Long, nowMs: Long): String {
    val min = max(0L, nowMs - thenMs) / 60_000
    return when {
        min < 1 -> "gerade eben"
        min < 60 -> "vor $min Min."
        min < 24 * 60 -> "vor ${min / 60} Std."
        min < 48 * 60 -> "gestern"
        else -> "vor ${min / (24 * 60)} Tagen"
    }
}

@Composable
fun SettingsGroup(title: String?, content: @Composable () -> Unit) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(Radius.Card))
            .background(c.card).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Without a title on settings pages: the top bar already names the page.
        if (title != null) {
            Text(
                title, Modifier.semantics { heading() },
                fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.text,
            )
        }
        content()
    }
}

/** Settings, contacts and the kitchen lie over the tabs, in this order. */
@Composable
internal fun mainTitle(
    settingsOpen: Boolean,
    people: PeopleRoute?,
    kitchen: KitchenRoute?,
    tabTitle: String,
    data: FamilyData,
): String = when {
    settingsOpen -> stringResource(Res.string.common_settings)
    people != null -> peopleTitle(people, data)
    kitchen != null -> kitchenTitle(kitchen, data)
    else -> tabTitle
}
