package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.CalendarFormat
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.label
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.KitchenRoute
import io.github.respawnedguy.familyapp.presentation.PeopleRoute
import io.github.respawnedguy.familyapp.presentation.Tab
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.common_settings
import org.jetbrains.compose.resources.stringResource

/** "Heute" is titled with the weekday, date and calendar week beside it (design principle 5). */
@Composable
internal fun MainTopBar(
    settingsOpen: Boolean,
    people: PeopleRoute?,
    kitchen: KitchenRoute?,
    data: FamilyData,
    model: AppModel,
) {
    val tab by model.tab.collectAsState()
    val settingsPage by model.settingsPage.collectAsState()
    val todayOnTop = tab == Tab.TODAY && !settingsOpen && people == null && kitchen == null
    val page = settingsPage?.takeIf { settingsOpen }
    TopBar(
        title = when {
            todayOnTop -> CalendarFormat.weekdayLong(model.today())
            page != null -> stringResource(page.title)
            else -> mainTitle(settingsOpen, people, kitchen, stringResource(tab.label), data)
        },
        meta = if (todayOnTop) CalendarFormat.dateAndWeek(model.today()) else null,
        data = data,
        // Inside the settings the avatar would lead nowhere new, "Zurück" is on the page itself.
        onAvatar = if (settingsOpen) null else ({ model.openSettings() }),
    )
}

@Composable
private fun TopBar(title: String, meta: String?, data: FamilyData, onAvatar: (() -> Unit)?) {
    val c = LocalFamilyColors.current
    val settings = stringResource(Res.string.common_settings)
    // Beside the title at normal size; at large font sizes it would squeeze the title, so it moves below.
    val large = largeFont()
    val metaLines = meta?.lines().orEmpty()
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            ScreenTitle(title)
            if (large && metaLines.isNotEmpty()) {
                Text(metaLines.joinToString(" · "), color = c.textSecondary, fontSize = 13.sp)
            }
        }
        if (!large && metaLines.isNotEmpty()) {
            Column(Modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.End) {
                metaLines.forEach { Text(it, color = c.textSecondary, fontSize = 13.sp, softWrap = false) }
            }
        }
        if (onAvatar == null) {
            Spacer(Modifier.height(48.dp))
        } else Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = settings, onClick = onAvatar)
                .semantics { contentDescription = settings },
            contentAlignment = Alignment.Center,
        ) { PersonDot(data.self, 36.dp) }
    }
}

/**
 * One line that shrinks to fit. Names of contacts and recipes are free text: where even the
 * smallest size does not fit, the title wraps between words instead of being cut off.
 */
@Composable
private fun ScreenTitle(title: String) {
    val style = LocalTextStyle.current.merge(
        TextStyle(
            color = LocalFamilyColors.current.text, fontSize = 30.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Start,
        ),
    )
    val smallest = (TITLE_MIN / LocalDensity.current.fontScale).sp
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth().semantics { heading() }) {
        val width = measurer.measure(title, style.copy(fontSize = smallest), softWrap = false, maxLines = 1).size.width
        if (width <= constraints.maxWidth) {
            FitLabel(title, style, Modifier.fillMaxWidth(), minPhysical = TITLE_MIN)
        } else {
            val wrapped = style.copy(fontSize = smallest * WRAPPED_SCALE, lineHeight = smallest * WRAPPED_LINE)
            Text(title, style = wrapped, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

private const val TITLE_MIN = 18f
private const val WRAPPED_SCALE = 1.1f
private const val WRAPPED_LINE = 1.35f
