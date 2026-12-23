package com.gabrielifrim.popote.ui.shopping

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.IntOffset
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
import com.gabrielifrim.popote.domain.ShoppingList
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
import com.gabrielifrim.popote.ui.drawing.Band
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.drawing.Looks
import com.gabrielifrim.popote.ui.drawing.PlainHem
import com.gabrielifrim.popote.ui.drawing.Thread
import com.gabrielifrim.popote.ui.drawing.Threads
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.drawing.stripeOf
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Un plat qui demande un article : son nom court, et sa recette si elle existe encore sous ce nom. */
typealias Dish = Pair<String, Recipe?>

data class ShoppingState(
    /** Tous les articles, dans l'ordre du magasin : chacun a son fil, à la même place qu'il soit pris ou non. */
    val items: List<ShoppingItemEntity>,
    /** Par origines écrites : beaucoup d'articles ont les mêmes. */
    val origins: Map<String, List<Dish>>,
    /** Les plats choisis un à un, hors repas de la semaine. */
    val picked: Set<Long>,
    val recipes: List<Recipe>,
) {
    val toTake = items.filter { !it.checked }.groupBy { it.aisle }
    val taken = items.filter { it.checked }.sortedWith(byName)
}

private val byName = compareBy<ShoppingItemEntity, String>(frenchOrder) { it.name }

class ShoppingViewModel(private val app: PopoteApp) : ViewModel() {
    val state = combine(app.shopping.items, app.shopping.dishes, app.recipes.recipes, app.settings.settings) { items, dishes, recipes, settings ->
        val rank = settings.aisles.withIndex().associate { it.value to it.index }
        val listed = dishes.mapTo(HashSet()) { it.recipeId }.let { ids -> recipes.filter { it.id in ids } }
        val short = listed.groupingBy { ShoppingList.shortTitle(it.title) }.eachCount()
        ShoppingState(
            items = items.sortedWith(compareBy<ShoppingItemEntity> { rank[it.aisle] ?: Int.MAX_VALUE }.thenBy(frenchOrder) { it.aisle }.then(byName)),
            // Deux tartes dans la liste : « Tarte » ne dirait pas laquelle.
            origins = items.map { it.origins }.distinct().associateWith { written ->
                ShoppingList.dishes(written, listed).map { (title, recipe) -> (ShoppingList.shortTitle(title).takeIf { recipe != null && short[it] == 1 } ?: title) to recipe }
            },
            picked = dishes.filter { it.mealId == null }.mapTo(HashSet()) { it.recipeId },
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
    var taking by remember { mutableStateOf<Long?>(null) }
    val list = rememberLazyListState()
    // Une liste se cale sur son premier article visible : s'il part vers « Pris », elle le suivrait tout en bas. Elle reste où elle est.
    DisposableEffect(state.items) {
        val first = list.layoutInfo.visibleItemsInfo.find { it.index == list.firstVisibleItemIndex }?.key
        if (taking != null && first == taking) list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        onDispose { }
    }
    val cleared = stringResource(R.string.shopping_cleared)
    val undo = stringResource(R.string.action_undo)
    // Une ligne prise part doucement, le temps de voir son bol se remplir. En Sobre, elle réapparaît à sa nouvelle place.
    val glide: FiniteAnimationSpec<IntOffset>? = if (LocalMotionLevel.current.decorative) tween(Motion.TRANSITION_MS, easing = Motion.Transition) else null

    val take = { item: ShoppingItemEntity, taken: Boolean -> haptics.tick(); taking = item.id; model.take(item, taken) }

    Column(Modifier.fillMaxSize()) {
        val empty = state.items.isEmpty()
        val left = state.items.size - state.taken.size
        ZoneHeader(
            stringResource(R.string.shopping_title),
            detail = if (empty) null else if (left == 0) stringResource(R.string.shopping_all_taken) else pluralStringResource(R.plurals.shopping_left, left, left),
            actions = {
                IconAction(Glyph.RECIPES, stringResource(R.string.shopping_from_recipes), { picking = true })
                if (!empty) IconAction(Glyph.TRASH, stringResource(R.string.shopping_clear), { model.clear { before -> messages.show(cleared, undo) { model.restore(before) } } })
            },
        ) {
            if (!empty) Threads(remember(state.items) { state.items.map { Thread(it.id, listOf(stripeOf(Looks.of(it.name, it.aisle))), it.checked) } }, Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp))
        }
        if (empty) PlainHem()
        LazyColumn(
            Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 20.dp),
            list,
            contentPadding = PaddingValues(top = 2.dp, bottom = 32.dp),
        ) {
            item("ajout") {
                val submit = { if (typed.isNotBlank()) { haptics.tick(); model.add(typed); typed = "" } }
                Row(Modifier.padding(vertical = 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Field(typed, { typed = it }, null, Modifier.weight(1f), stringResource(R.string.shopping_add_hint), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { submit() })
                    if (typed.isNotBlank()) IconAction(Glyph.PLUS, stringResource(R.string.shopping_add), submit)
                }
            }
            if (empty) item("vide") {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    EmptyBowl()
                    PopoteText(stringResource(R.string.shopping_empty_title), style = PopoteTheme.type.title, align = TextAlign.Center)
                    PopoteText(stringResource(R.string.shopping_empty_text), color = PopoteTheme.colors.mute, align = TextAlign.Center)
                }
            }
            for ((aisle, items) in state.toTake) {
                item("rayon-$aisle") { AisleTitle(aisle, PopoteTheme.colors.aisle(aisle), Modifier.animateItem(placementSpec = glide)) }
                items(items, key = { it.id }) { item -> ItemRow(item, state.origins[item.origins].orEmpty(), Modifier.animateItem(placementSpec = glide)) { take(item, it) } }
            }
            if (state.taken.isNotEmpty()) {
                item("pris") { AisleTitle(stringResource(R.string.shopping_taken), PopoteTheme.colors.edge, Modifier.animateItem(placementSpec = glide)) }
                items(state.taken, key = { it.id }) { item -> ItemRow(item, emptyList(), Modifier.animateItem(placementSpec = glide)) { take(item, it) } }
            }
        }
    }

    if (picking) RecipePicker(stringResource(R.string.shopping_from_recipes), state.recipes, { picking = false }, detail = { servingsLabel(it.servings) }, selected = { it.id in state.picked }) { recipe, _ ->
        haptics.tick(); model.toggleDish(recipe, recipe.id !in state.picked)
    }
}

/** Un rayon, et son émail : celui du bord de ses bols. */
@Composable
private fun AisleTitle(text: String, color: Color, modifier: Modifier) = Row(modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    PopoteText(text, Modifier.semantics { heading() }, PopoteTheme.type.name)
    Spacer(Modifier.weight(1f).height(7.dp).background(color))
}

/** Toucher la ligne remplit le bol : l'article est pris, son fil se tisse en haut, et il glisse vers « Pris ». */
@Composable
private fun ItemRow(item: ShoppingItemEntity, dishes: List<Dish>, modifier: Modifier, onTake: (Boolean) -> Unit) {
    val colors = PopoteTheme.colors
    val fill = animateFloatAsState(if (item.checked) 1f else 0f, if (LocalMotionLevel.current.decorative) tween(Motion.ENTER_MS, easing = Motion.Release) else snap(), label = "pris")
    val large = LocalDensity.current.fontScale > 1.4f // en grande police, toute la place va au nom du plat
    val spoken = listOf(QuantityFormat.spokenLabel(item.quantity, item.unit), item.name, item.origins).filter { it.isNotEmpty() }.joinToString(", ")
    Row(
        modifier.fillMaxWidth().background(colors.background).heightIn(min = 58.dp).toggleable(item.checked, role = Role.Checkbox, onValueChange = onTake).semantics(mergeDescendants = true) { contentDescription = spoken }.padding(vertical = 4.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Bowl(item.name, item.aisle, size = 50.dp) { fill.value }
        Column(Modifier.weight(1f).clearAndSetSemantics { }, Arrangement.spacedBy(2.dp)) {
            PopoteText(item.name, style = PopoteTheme.type.strong.copy(textDecoration = if (item.checked) TextDecoration.LineThrough else null), color = if (item.checked) colors.mute else colors.ink)
            if (dishes.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((name, recipe) in dishes) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (recipe != null && !large) Band(rememberStripes(recipe.ingredients), Modifier.size(34.dp, 9.dp), mirror = false)
                    PopoteText(name, style = PopoteTheme.type.small, color = colors.mute)
                }
            }
        }
        PopoteText(QuantityFormat.label(item.quantity, item.unit), Modifier.clearAndSetSemantics { }, PopoteTheme.type.figure, if (item.checked) colors.mute else colors.ink)
    }
}
