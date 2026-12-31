package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.DateFormat
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.recipe.WeekDay
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.DayOption
import io.github.respawnedguy.familyapp.presentation.DayOptions
import io.github.respawnedguy.familyapp.presentation.DaySheet
import io.github.respawnedguy.familyapp.presentation.PlannedNow
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.feedback_undo
import io.github.respawnedguy.familyapp.resources.offers_meals_title
import io.github.respawnedguy.familyapp.resources.week_day_free_label
import io.github.respawnedguy.familyapp.resources.week_day_planned_label
import io.github.respawnedguy.familyapp.resources.week_free
import io.github.respawnedguy.familyapp.resources.week_planned
import io.github.respawnedguy.familyapp.resources.week_sheet_done
import io.github.respawnedguy.familyapp.resources.week_sheet_empty
import io.github.respawnedguy.familyapp.resources.week_sheet_no_hits
import io.github.respawnedguy.familyapp.resources.week_sheet_planned
import io.github.respawnedguy.familyapp.resources.week_sheet_recent
import io.github.respawnedguy.familyapp.resources.week_sheet_search
import io.github.respawnedguy.familyapp.resources.week_sheet_skip
import io.github.respawnedguy.familyapp.resources.week_sheet_suggested
import io.github.respawnedguy.familyapp.resources.week_sheet_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Guided planning (docs/gestaltung/klickwege K4): the week strip under Heute and in Familie › Einkauf,
 * and the sheet "Was gibt's?" that a free day opens. One tap on a dish plans it and moves on to the
 * next free day. Buttons only, no swiping; the strip wraps instead of scrolling sideways.
 */

/** Familie › Einkauf, under the list: the week to plan for (K3 order: list, week, suggestions, offers). */
@Composable
internal fun WeekCard(data: FamilyData, model: AppModel) {
    // Without a recipe no day can be planned, so the week shows only what is planned already.
    if (data.recipes.all { it.deleted } && model.offers.week.week(data).all { it.free }) return
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(Radius.Card)).background(c.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(Res.string.offers_meals_title), Modifier.semantics { heading() },
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.text,
        )
        WeekStrip(data, model)
    }
}

/** Seven days; a free day is outlined and says "frei", a planned one is filled and names its dish. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeekStrip(data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    val week = model.offers.week.week(data)
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.week_planned, week.count { !it.free }, week.size),
            fontSize = 14.sp, color = c.textSecondary,
        )
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            week.forEach { day -> DayCell(day, data, model) }
        }
    }
}

@Composable
private fun DayCell(day: WeekDay, data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    val name = DateFormat.chip(day.day, model.today())
    val dish = day.meals.firstOrNull()?.let { m -> data.recipes.firstOrNull { it.id == m.recipeId }?.title }
    val label = if (dish == null) {
        stringResource(Res.string.week_day_free_label, DateFormat.short(day.day))
    } else {
        stringResource(Res.string.week_day_planned_label, DateFormat.short(day.day), dish)
    }
    val shape = RoundedCornerShape(Radius.Chip)
    val look = if (dish == null) Modifier.border(1.5.dp, c.outline, shape) else Modifier.background(c.chip)
    Column(
        Modifier.widthIn(min = 56.dp, max = 120.dp).heightIn(min = 56.dp).clip(shape).then(look)
            .clickable(role = Role.Button) { model.offers.week.open(day) }
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (name.length > SHORT_NAME) DateFormat.weekdayShort(day.day) else name,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.text,
        )
        Text(
            dish ?: stringResource(Res.string.week_free),
            fontSize = 13.sp, color = if (dish == null) c.textTertiary else c.text,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Heute"/"Morgen" fit a cell; other days show "Mo", the full date is read out. */
private const val SHORT_NAME = 6

/**
 * "Heute: Was gibt's?": servings once for the run, suggestions, recently cooked and a search. A dish
 * is a single tap; "Überspringen" leaves the day free, "Fertig" ends the run.
 */
@Composable
internal fun DaySheetDialog(sheet: DaySheet, data: FamilyData, model: AppModel) {
    val cache by model.offers.cache.collectAsState()
    val options = model.offers.week.options(data, cache)
    AlertDialog(
        onDismissRequest = { model.offers.week.close() },
        title = { Text(stringResource(Res.string.week_sheet_title, DateFormat.chip(sheet.day, model.today()))) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sheet.last?.let { JustPlanned(it, model) }
                ServingsChooser(sheet.servings, hasServings = true) { model.offers.week.setServings(it) }
                OptionSection(Res.string.week_sheet_suggested, options.suggested, model)
                OptionSection(Res.string.week_sheet_recent, options.recent, model)
                OutlinedTextField(
                    value = sheet.query,
                    onValueChange = { model.offers.week.setQuery(it) },
                    label = { Text(stringResource(Res.string.week_sheet_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                options.found.forEach { OptionRow(it, model) }
                SheetHint(sheet, options)
            }
        },
        confirmButton = {
            TextButton(onClick = { model.offers.week.close() }) { Text(stringResource(Res.string.week_sheet_done)) }
        },
        dismissButton = {
            if (model.offers.week.canSkip) {
                TextButton(onClick = { model.offers.week.skip() }) { Text(stringResource(Res.string.week_sheet_skip)) }
            }
        },
    )
}

/** "Grünkohl-Pfanne: Fr 04.12." with "Rückgängig": the feedback bar is hidden behind the sheet. */
@Composable
private fun JustPlanned(last: PlannedNow, model: AppModel) {
    val c = LocalFamilyColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.week_sheet_planned, last.title, DateFormat.chip(last.day, model.today())),
            Modifier.weight(1f), fontSize = 14.sp, color = c.textSecondary,
        )
        TextButton(onClick = { model.offers.week.undoLast() }) { Text(stringResource(Res.string.feedback_undo)) }
    }
}

@Composable
private fun SheetHint(sheet: DaySheet, options: DayOptions) {
    val c = LocalFamilyColors.current
    val hint = when {
        sheet.query.isNotBlank() && options.found.isEmpty() -> Res.string.week_sheet_no_hits
        options.isEmpty -> Res.string.week_sheet_empty
        else -> null
    }
    hint?.let { Text(stringResource(it), fontSize = 13.sp, color = c.textSecondary) }
}

@Composable
private fun OptionSection(
    title: StringResource,
    options: List<DayOption>,
    model: AppModel,
) {
    if (options.isEmpty()) return
    Question(stringResource(title))
    options.forEach { OptionRow(it, model) }
}

/** One dish: a single tap plans it for the sheet's day. */
@Composable
private fun OptionRow(option: DayOption, model: AppModel) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.Chip)).background(c.card)
            .clickable(role = Role.Button) { model.offers.week.choose(option) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(option.recipe.title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.text)
        option.why?.let { Text(it, fontSize = 13.sp, color = c.textSecondary) }
    }
}
