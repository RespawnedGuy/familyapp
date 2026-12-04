package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.recipe.MealPlan
import io.github.respawnedguy.familyapp.domain.recipe.PlannedMeal
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.FamilySection
import io.github.respawnedguy.familyapp.presentation.MarketActions
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.offers_meals_title
import io.github.respawnedguy.familyapp.resources.today_done_week
import io.github.respawnedguy.familyapp.resources.today_empty_title
import io.github.respawnedguy.familyapp.resources.today_meals_more
import io.github.respawnedguy.familyapp.resources.today_plan_meal
import org.jetbrains.compose.resources.stringResource

/**
 * The kitchen card on "Heute": today's dish, the week, the shopping list. [shown] decides whether
 * the card appears at all (Nils, 04.12.2026: what is not needed stays hidden). Suggestions and
 * recipes to plan from do not count as content on their own, they only add a line to a card that
 * is there anyway.
 */
internal class TodayMeals(
    val planned: List<PlannedMeal>,
    /** "8 Dinge auf der Liste · 3 bei Lidl", or null for an empty list. */
    val list: String?,
    /** At least one dish planned this week: the week strip shows. */
    val weekPlanned: Boolean,
    /** Recipes to plan from, so an empty week offers "Essen planen" instead of seven empty cells. */
    val canPlan: Boolean,
    val suggestions: Int,
) {
    val shown: Boolean get() = planned.isNotEmpty() || list != null || weekPlanned
}

@Composable
internal fun rememberTodayMeals(data: FamilyData, model: AppModel): TodayMeals {
    // Offers change the list and the suggestions, so they are read here and Heute recomposes when they arrive.
    val cache by model.offers.cache.collectAsState()
    val offers = cache.offers(data.place?.markets.orEmpty())
    return TodayMeals(
        planned = MealPlan.today(data.meals, model.today()),
        list = MarketActions.summary(model.kitchen.shopping.markets.board(data, offers, at = null)),
        weekPlanned = model.offers.week.week(data).any { !it.free },
        canPlan = data.recipes.any { !it.deleted },
        suggestions = model.offers.suggestions.recipes(data, cache).size,
    )
}

/**
 * Under Heute: today's planned dishes, the week strip (Klickwege Küche K4) and one tap to the list
 * in the shop. It never notifies (premise of 26.11.2026); the caller shows it only when [TodayMeals.shown].
 */
@Composable
internal fun TodayMealsCard(meals: TodayMeals, data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(c.card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(Res.string.offers_meals_title), Modifier.semantics { heading() },
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.text,
        )
        meals.planned.forEach { meal -> TodayMealRow(meal, data, model) }
        if (meals.weekPlanned) {
            WeekStrip(data, model)
        } else if (meals.canPlan) {
            // Two taps from Heute to a planned dish stay (K4): this one, then the dish in the sheet.
            CardLink(stringResource(Res.string.today_plan_meal)) {
                model.offers.week.week(data).firstOrNull { it.free }?.let { model.offers.week.open(it) }
            }
        }
        meals.list?.let { CardLink(it) { model.openSection(FamilySection.SHOPPING) } }
        if (meals.suggestions > 0) {
            CardLink(stringResource(Res.string.today_meals_more, meals.suggestions)) {
                model.openSection(FamilySection.SHOPPING)
            }
        }
    }
}

@Composable
private fun CardLink(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(text) }
}

/**
 * Heute with nothing in it: one calm line, no illustration, no explanation, no call to action
 * (Erfassen sits in the bar below anyway). Done work of the week still shows, so an empty day
 * does not read as if nothing happened.
 */
@Composable
internal fun EmptyToday(doneThisWeek: Int) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 64.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(Res.string.today_empty_title), Modifier.fillMaxWidth().semantics { heading() },
            color = c.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        )
        if (doneThisWeek > 0) {
            Text(
                stringResource(Res.string.today_done_week, doneThisWeek), Modifier.fillMaxWidth().padding(top = 16.dp),
                color = c.textSecondary, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
        }
    }
}
