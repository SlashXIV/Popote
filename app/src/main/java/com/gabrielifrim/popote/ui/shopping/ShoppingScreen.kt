package com.gabrielifrim.popote.ui.shopping

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.data.ShoppingItemEntity
import com.gabrielifrim.popote.data.ShoppingSnapshot
import com.gabrielifrim.popote.domain.QuantityFormat
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.frenchOrder
import com.gabrielifrim.popote.ui.component.EmptyBowl
import com.gabrielifrim.popote.ui.component.Field
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.RecipePicker
import com.gabrielifrim.popote.ui.component.Tab
import com.gabrielifrim.popote.ui.component.TabScreen
import com.gabrielifrim.popote.ui.component.ZoneHeader
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShoppingState(val toTake: List<Pair<String, List<ShoppingItemEntity>>>, val taken: List<ShoppingItemEntity>, val dishes: Set<Long>, val recipes: List<Recipe>) {
    val left get() = toTake.sumOf { it.second.size }
    val isEmpty get() = toTake.isEmpty() && taken.isEmpty()
}

class ShoppingViewModel(private val app: PopoteApp) : ViewModel() {
    val state = combine(app.shopping.items, app.shopping.dishes, app.recipes.recipes, app.settings.settings) { items, dishes, recipes, settings ->
        val byName = compareBy<ShoppingItemEntity, String>(frenchOrder) { it.name }
        val rank = settings.aisles.withIndex().associate { it.value to it.index }
        ShoppingState(
            toTake = items.filter { !it.checked }.groupBy { it.aisle }.toList().sortedBy { rank[it.first] ?: Int.MAX_VALUE }.map { (aisle, list) -> aisle to list.sortedWith(byName) },
            taken = items.filter { it.checked }.sortedWith(byName),
            dishes = dishes.filter { it.mealId == null }.mapTo(HashSet()) { it.recipeId },
            recipes = recipes,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun take(item: ShoppingItemEntity, taken: Boolean) = viewModelScope.launch { app.shopping.setChecked(item.id, taken) }
    fun add(name: String) = viewModelScope.launch { app.shopping.addManual(name) }
    fun toggleDish(recipe: Recipe, on: Boolean) = viewModelScope.launch { if (on) app.shopping.setDish(recipe.id, recipe.servings) else app.shopping.removeDish(recipe.id) }
    fun clear(done: (ShoppingSnapshot) -> Unit) = viewModelScope.launch { done(app.shopping.clear()) }
    fun restore(snapshot: ShoppingSnapshot) = viewModelScope.launch { app.shopping.restore(snapshot) }
}

@Composable
fun ShoppingScreen(app: PopoteApp, onTab: (Tab) -> Unit) = TabScreen(Tab.SHOPPING, onTab) {
    val model = viewModel { ShoppingViewModel(app) }
    val state = model.state.collectAsStateWithLifecycle().value ?: return@TabScreen
    val messages = LocalMessages.current
    val haptics = rememberHaptics()
    var picking by remember { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    val cleared = stringResource(R.string.shopping_cleared)
    val undo = stringResource(R.string.action_undo)

    Column(Modifier.fillMaxSize()) {
        val left = if (state.isEmpty) null else if (state.left == 0) stringResource(R.string.shopping_all_taken) else pluralStringResource(R.plurals.shopping_left, state.left, state.left)
        ZoneHeader(stringResource(R.string.shopping_title), detail = left, actions = {
            IconAction(Glyph.RECIPES, stringResource(R.string.shopping_from_recipes), { picking = true })
            if (!state.isEmpty) IconAction(Glyph.TRASH, stringResource(R.string.shopping_clear), { model.clear { before -> messages.show(cleared, undo) { model.restore(before) } } })
        })
        LazyColumn(
            Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 20.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 4.dp, bottom = 32.dp),
        ) {
            item("ajout") {
                val submit = { if (typed.isNotBlank()) { haptics.tick(); model.add(typed); typed = "" } }
                Row(Modifier.padding(vertical = 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Field(typed, { typed = it }, null, Modifier.weight(1f), stringResource(R.string.shopping_add_hint), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { submit() })
                    IconAction(Glyph.PLUS, stringResource(R.string.shopping_add), submit)
                }
            }
            if (state.isEmpty) item("vide") {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    EmptyBowl()
                    PopoteText(stringResource(R.string.shopping_empty_title), style = PopoteTheme.type.title, align = TextAlign.Center)
                    PopoteText(stringResource(R.string.shopping_empty_text), color = PopoteTheme.colors.mute, align = TextAlign.Center)
                }
            }
            for ((aisle, items) in state.toTake) {
                item("rayon-$aisle") { AisleTitle(aisle, Modifier.animateItem()) }
                items(items, key = { it.id }) { item -> ItemRow(item, Modifier.animateItem()) { haptics.tick(); model.take(item, it) } }
            }
            if (state.taken.isNotEmpty()) {
                item("pris") { AisleTitle(stringResource(R.string.shopping_taken), Modifier.animateItem()) }
                items(state.taken, key = { it.id }) { item -> ItemRow(item, Modifier.animateItem()) { haptics.tick(); model.take(item, it) } }
            }
        }
    }

    if (picking) RecipePicker(stringResource(R.string.shopping_from_recipes), state.recipes, { picking = false }, detail = { servingsLabel(it.servings) }, selected = { it.id in state.dishes }) { recipe, _ ->
        haptics.tick(); model.toggleDish(recipe, recipe.id !in state.dishes)
    }
}

@Composable
private fun AisleTitle(text: String, modifier: Modifier) = PopoteText(text, modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp).semantics { heading() }, PopoteTheme.type.name)

/** Toucher la ligne remplit le bol : l'article est pris, et il glisse vers « Pris ». */
@Composable
private fun ItemRow(item: ShoppingItemEntity, modifier: Modifier, onTake: (Boolean) -> Unit) {
    val colors = PopoteTheme.colors
    val fill = animateFloatAsState(if (item.checked) 1f else 0f, if (LocalMotionLevel.current.decorative) tween(Motion.ENTER_MS, easing = Motion.Release) else snap(), label = "pris")
    val spoken = listOf(QuantityFormat.spokenLabel(item.quantity, item.unit), item.name, item.origins).filter { it.isNotEmpty() }.joinToString(", ")
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(item.checked, role = Role.Checkbox, onValueChange = onTake).semantics(mergeDescendants = true) { contentDescription = spoken },
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Bowl(item.name, item.aisle, size = 52.dp) { fill.value }
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            PopoteText(item.name, style = PopoteTheme.type.strong.copy(textDecoration = if (item.checked) TextDecoration.LineThrough else null), color = if (item.checked) colors.mute else colors.ink)
            if (item.origins.isNotEmpty() && !item.checked) PopoteText(item.origins, style = PopoteTheme.type.small, color = colors.mute, maxLines = 2)
        }
        PopoteText(QuantityFormat.label(item.quantity, item.unit), Modifier.clearAndSetSemantics { }, PopoteTheme.type.figure, if (item.checked) colors.mute else colors.ink)
    }
}
