package io.github.respawnedguy.familyapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.offers.Chain
import io.github.respawnedguy.familyapp.domain.offers.MarketChoice
import io.github.respawnedguy.familyapp.domain.offers.MarketGroup
import io.github.respawnedguy.familyapp.domain.offers.MarketPick
import io.github.respawnedguy.familyapp.domain.offers.OfferList
import io.github.respawnedguy.familyapp.domain.recipe.ShoppingLine
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.MarketActions
import io.github.respawnedguy.familyapp.presentation.ShoppingBoard
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_add
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_add_placeholder
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_all_markets
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_ask_line
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_ask_title
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_at_market
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_change_market
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_checked
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_clear
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_empty
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_for
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_group_total
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_market_price
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_need
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_no_market
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_remove
import io.github.respawnedguy.familyapp.resources.kitchen_shopping_title
import org.jetbrains.compose.resources.stringResource

/**
 * The family's shared shopping list (docs/kochbibliothek.md "Einkaufsliste"): typed, spoken or from
 * recipes, same ingredients added up, basics as "Hast du noch …?", ticked lines move down. Open lines
 * are grouped by market (docs/gestaltung/klickwege K2/K3): offer first, else the remembered market,
 * else the Stammmarkt; "Ich bin bei …" shows one market only. [full] is the whole board, matched once by the tab.
 */
internal fun LazyListScope.shoppingListItems(data: FamilyData, model: AppModel, full: ShoppingBoard, at: Chain?) {
    val markets = model.kitchen.shopping.markets
    val board = full.only(at)
    val titles = data.recipes.associate { it.id to it.title }
    val shopping = model.kitchen.shopping
    item {
        SectionHeader(stringResource(Res.string.kitchen_shopping_title), board.open)
    }
    item { AddEntryField { shopping.addTyped(it) } }
    val present = full.groups.mapNotNull { it.chain }
    if (present.size > 1 || at != null) item { AtMarketRow(present, at, markets::setAtMarket) }
    if (board.isEmpty) item { EmptyNote(stringResource(Res.string.kitchen_shopping_empty)) }
    board.groups.forEach { group ->
        item(key = "m-${group.chain?.name}") { MarketHeader(group) }
        items(group.lines, key = { "o-${it.line.key}" }) { placed ->
            val chooser: (@Composable () -> Unit)? = if ((data.place?.markets?.size ?: 0) > 1) {
                { MarketChooser({ markets.choices(placed.line, data) }) { markets.choose(placed.line, it) } }
            } else {
                null
            }
            EntryRow(placed.line, titles, placed.pick, chooser) {
                shopping.toggle(placed.line)
            }
        }
    }
    askAndCheckedItems(board.ask, board.checked, titles, model)
}

private fun LazyListScope.askAndCheckedItems(
    ask: List<ShoppingLine>,
    checked: List<ShoppingLine>,
    titles: Map<String, String>,
    model: AppModel,
) {
    val shopping = model.kitchen.shopping
    if (ask.isNotEmpty()) {
        item { SectionHeader(stringResource(Res.string.kitchen_shopping_ask_title), ask.size) }
    }
    items(ask, key = { "a-${it.key}" }) { line ->
        AskRow(line, onNeed = { shopping.needIt(line) }, onRemove = { shopping.remove(line) })
    }
    if (checked.isNotEmpty()) {
        item {
            SectionHeader(stringResource(Res.string.kitchen_shopping_checked), checked.size)
        }
    }
    items(checked, key = { "c-${it.key}" }) { line ->
        EntryRow(line, titles, pick = null, chooser = null) { shopping.toggle(line) }
    }
    if (checked.isNotEmpty()) {
        item {
            OutlinedButton(
                onClick = { shopping.clearChecked() },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                Text(stringResource(Res.string.kitchen_shopping_clear))
            }
        }
    }
}

/** "Ich bin bei …": all markets, or only the one the person stands in. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AtMarketRow(markets: List<Chain>, at: Chain?, onChoose: (Chain?) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = at == null,
            onClick = { onChoose(null) },
            label = { Text(stringResource(Res.string.kitchen_shopping_all_markets)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        markets.forEach { chain ->
            FilterChip(
                selected = at == chain,
                onClick = { onChoose(if (at == chain) null else chain) },
                label = { Text(stringResource(Res.string.kitchen_shopping_at_market, chain.label)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

/** Market name with the rough sum of the offers on the list ("Lidl  ≈ 4,07 €"). */
@Composable
private fun MarketHeader(group: MarketGroup) {
    val c = LocalFamilyColors.current
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            group.chain?.label ?: stringResource(Res.string.kitchen_shopping_no_market),
            Modifier.weight(1f).semantics { heading() },
            color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
        )
        OfferList.price(group.totalCents.takeIf { group.priced > 0 })?.let {
            Text(
                stringResource(Res.string.kitchen_shopping_group_total, it),
                color = c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** "Woanders kaufen": every chosen market, cheapest offer first; a choice is remembered for this thing. */
@Composable
private fun MarketChooser(choices: () -> List<MarketChoice>, onChoose: (Chain) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.kitchen_shopping_change_market), fontSize = 13.sp)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices().forEach { choice ->
                val price = choice.offer?.let { OfferList.price(it.priceCents) }
                val label = price
                    ?.let { stringResource(Res.string.kitchen_shopping_market_price, choice.chain.label, it) }
                    ?: choice.chain.label
                DropdownMenuItem(text = { Text(label) }, onClick = {
                    open = false
                    onChoose(choice.chain)
                })
            }
        }
    }
}

@Composable
private fun AddEntryField(onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val add = {
        onAdd(text)
        text = ""
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(stringResource(Res.string.kitchen_shopping_add_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) add() }),
            modifier = Modifier.weight(1f),
        )
        if (text.isNotBlank()) {
            TextButton(onClick = add, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.kitchen_shopping_add))
            }
        }
    }
}

/** Whole row is the tap target (≥ 48 dp), read out as one checkbox. */
@Composable
private fun EntryRow(
    line: ShoppingLine,
    recipeTitles: Map<String, String>,
    pick: MarketPick?,
    chooser: (@Composable () -> Unit)?,
    onToggle: () -> Unit,
) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.padding(top = 6.dp).fillMaxWidth().heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp)).background(c.card)
            .toggleable(value = line.checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = line.checked, onCheckedChange = null)
        Column(Modifier.padding(start = 8.dp).weight(1f)) {
            val text = listOfNotNull(line.amounts, line.name).joinToString(" ")
            Text(
                text,
                color = if (line.checked) c.textTertiary else c.text,
                fontSize = 16.sp,
                textDecoration = if (line.checked) TextDecoration.LineThrough else null,
            )
            val from = line.recipeIds.mapNotNull { recipeTitles[it] }
            if (from.isNotEmpty()) {
                Text(
                    stringResource(Res.string.kitchen_shopping_for, from.joinToString(", ")),
                    color = c.textTertiary, fontSize = 12.sp,
                )
            }
            // Why it sits at this market (K2): price of today's offer, Stammmarkt, chosen before.
            val why = pick?.let(MarketActions::reasonLabel) ?: line.offer.takeIf { pick == null && !line.checked }
            why?.let { Text(it, color = c.textSecondary, fontSize = 12.sp) }
            // Under the text, not beside it: at 200 % font on a narrow phone the name keeps its width.
            chooser?.invoke()
        }
    }
}

/** Basics from a recipe, greyed: tapping "Brauchen wir" puts them on the list. */
@Composable
private fun AskRow(line: ShoppingLine, onNeed: () -> Unit, onRemove: () -> Unit) {
    val c = LocalFamilyColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.kitchen_shopping_ask_line, line.name),
            Modifier.weight(1f),
            color = c.textTertiary, fontSize = 15.sp,
        )
        TextButton(onClick = onNeed) { Text(stringResource(Res.string.kitchen_shopping_need)) }
        TextButton(onClick = onRemove) {
            Text(stringResource(Res.string.kitchen_shopping_remove), color = c.textSecondary)
        }
    }
}
