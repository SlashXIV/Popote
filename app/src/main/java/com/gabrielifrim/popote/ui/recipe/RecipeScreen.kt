package com.gabrielifrim.popote.ui.recipe

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.data.CookedEntity
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.QuantityFormat
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.RecipeTextFormat
import com.gabrielifrim.popote.domain.scale
import com.gabrielifrim.popote.ui.component.ActionRow
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.RecipePicture
import com.gabrielifrim.popote.ui.component.Sheet
import com.gabrielifrim.popote.ui.component.StatusBarIcons
import com.gabrielifrim.popote.ui.component.StatusBarVeil
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.drawing.Hem
import com.gabrielifrim.popote.ui.drawing.SELVEDGE
import com.gabrielifrim.popote.ui.drawing.cloth
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.durationLabel
import com.gabrielifrim.popote.ui.journal.dayLabel
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.motion.RollingDigits
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.motion.settleIn
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.sharedCover
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecipeViewModel(private val app: PopoteApp, private val id: Long) : ViewModel() {
    val recipe = app.recipes.recipe(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val inShopping = app.shopping.dishes.map { dishes -> dishes.any { it.recipeId == id && it.mealId == null } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val journal = app.journal.of(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun shop(servings: Int) = viewModelScope.launch { app.shopping.setDish(id, servings) }

    /** Lancé dans la portée de l'app : l'écran se ferme pendant la suppression, et « Annuler » doit lui survivre. */
    fun delete(recipe: Recipe, done: (undo: () -> Unit) -> Unit) = app.scope.launch {
        val deleted = app.recipes.delete(recipe)
        done { app.scope.launch { app.recipes.restore(deleted) } }
    }

    fun toggleFavorite() { recipe.value?.let { viewModelScope.launch { app.recipes.setFavorite(id, !it.favorite) } } }
}

@Composable
fun RecipeScreen(app: PopoteApp, id: Long, onBack: () -> Unit, onEdit: () -> Unit, onCook: (Int) -> Unit, onTable: (Int) -> Unit, onJournal: () -> Unit) {
    val model = viewModel { RecipeViewModel(app, id) }
    val recipe = model.recipe.collectAsStateWithLifecycle().value ?: return
    val context = LocalContext.current
    val messages = LocalMessages.current
    val haptics = rememberHaptics()
    val journal by model.journal.collectAsStateWithLifecycle()
    val inShopping by model.inShopping.collectAsStateWithLifecycle()
    var more by remember { mutableStateOf(false) }
    var servings by rememberSaveable(recipe.servings) { mutableIntStateOf(recipe.servings) }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().background(PopoteTheme.colors.background)) {
        Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(scroll)) {
            RecipePicture(recipe, Modifier.fillMaxWidth().height(260.dp).sharedCover(id))
            Hem(rememberStripes(recipe.ingredients), 24.dp)
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Heading(recipe)
                if (journal.isNotEmpty()) LastTime(journal, onJournal)
                ServingsStepper(servings, { servings = it })
                if (recipe.ingredients.isNotEmpty()) MiseEnPlace(recipe.ingredients, recipe.servings, servings)
                if (recipe.steps.isNotEmpty()) Section(stringResource(R.string.recipe_steps)) { recipe.steps.forEachIndexed { i, step -> Step(i + 1, step) } }
                recipe.notes?.let { Section(stringResource(R.string.recipe_notes)) { PopoteText(it) } }
            }
        }
        if (recipe.steps.isNotEmpty()) Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PopoteButton(stringResource(R.string.recipe_table), { onTable(servings) }, Modifier.weight(1f), ButtonKind.SOFT)
                PopoteButton(stringResource(R.string.action_cook), { onCook(servings) }, Modifier.weight(1.2f))
            }
        }
        }
        val pictureEnd = with(LocalDensity.current) { 200.dp.toPx() }
        StatusBarVeil { (scroll.value / pictureEnd * 4 - 3).coerceIn(0f, 1f) }
        val onPicture by remember { derivedStateOf { scroll.value < pictureEnd * .9f } }
        StatusBarIcons(light = onPicture || PopoteTheme.colors.night)
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.SpaceBetween) {
            IconAction(Glyph.BACK, stringResource(R.string.action_back), onBack, onPhoto = true)
            Row {
            IconAction(
                Glyph.STAR, stringResource(if (recipe.favorite) R.string.action_unfavorite else R.string.action_favorite), model::toggleFavorite,
                tint = PopoteTheme.colors.accent, filled = recipe.favorite, onPhoto = true,
            )
            val shopped = stringResource(R.string.recipe_shopped, servingsLabel(servings))
            IconAction(Glyph.BASKET, stringResource(if (inShopping) R.string.recipe_shop_update else R.string.recipe_shop), { haptics.confirm(); model.shop(servings); messages.show(shopped) }, onPhoto = true)
            IconAction(Glyph.MORE, stringResource(R.string.action_more), { more = true }, onPhoto = true)
            }
        }
    }
    if (more) Sheet(recipe.title, { more = false }) { close ->
        val removed = stringResource(R.string.recipe_deleted, recipe.title)
        val undo = stringResource(R.string.action_undo)
        ActionRow(stringResource(R.string.recipe_edit), { more = false; onEdit() })
        ActionRow(stringResource(R.string.recipe_share), { share(context, recipe, servings); close() }, help = stringResource(R.string.recipe_share_help))
        PopoteButton(stringResource(R.string.recipe_delete), { more = false; model.delete(recipe) { restore -> messages.show(removed, undo, restore) }; onBack() }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
    }
}

/** Partage au format texte de Popote, aux portions affichées : lisible par tous, et réimportable. */
private fun share(context: Context, recipe: Recipe, servings: Int) {
    val scaled = recipe.copy(servings = servings, ingredients = recipe.ingredients.map { it.copy(quantity = scale(it.quantity, recipe.servings, servings)) })
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, recipe.title).putExtra(Intent.EXTRA_TEXT, RecipeTextFormat.write(scaled))
    context.startActivity(Intent.createChooser(send, recipe.title))
}

@Composable
private fun Heading(recipe: Recipe) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    PopoteText(recipe.title, Modifier.semantics { heading() }, PopoteTheme.type.poster)
    val times = listOfNotNull(
        recipe.prepMinutes?.let { stringResource(R.string.recipe_prep, durationLabel(it)) },
        recipe.cookMinutes?.let { stringResource(R.string.recipe_cook, durationLabel(it)) },
    )
    val details = (times + recipe.tags).joinToString(", ")
    if (details.isNotEmpty()) PopoteText(details, style = PopoteTheme.type.data, color = PopoteTheme.colors.mute)
}

/** Ce qu'on s'était dit la dernière fois, avant de recommencer. */
@Composable
private fun LastTime(journal: List<CookedEntity>, onOpen: () -> Unit) {
    val last = journal.firstOrNull { it.note != null }
    val title = pluralStringResource(R.plurals.journal_cooked, journal.size, journal.size)
    ActionRow(title, onOpen, help = if (last != null) stringResource(R.string.journal_last_note, dayLabel(last.at), last.note!!) else stringResource(R.string.journal_last, dayLabel(journal.first().at)))
}

/** Portions : les chiffres roulent, TalkBack lit « 4 portions ». */
@Composable
fun ServingsStepper(servings: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val haptics = rememberHaptics()
    fun step(delta: Int) { val next = (servings + delta).coerceIn(1, MAX_SERVINGS); if (next != servings) { haptics.tick(); onChange(next) } }
    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconAction(Glyph.MINUS, stringResource(R.string.recipe_less), { step(-1) })
        val spoken = servingsLabel(servings)
        Column(Modifier.clearAndSetSemantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
            RollingDigits(servings.toString(), PopoteTheme.type.counter, color = colors.ink)
            PopoteText(pluralStringResource(R.plurals.servings_word, servings), style = PopoteTheme.type.data, color = colors.mute)
        }
        IconAction(Glyph.PLUS, stringResource(R.string.recipe_more), { step(1) })
    }
}

const val MAX_SERVINGS = 50

/** La mise en place : un bol par ingrédient sur le plan de travail. En grande police, les bols passent en liste. */
@Composable
private fun MiseEnPlace(ingredients: List<IngredientLine>, base: Int, servings: Int) {
    val asList = LocalDensity.current.fontScale > 1.4f
    // Le contenu des bols suit le geste, pas la mesure : plein à ras bord au double des portions.
    val fill = animateFloatAsState(((servings.toFloat() / base).coerceIn(.2f, 2f) / 2f + .4f).coerceAtMost(1.08f), if (LocalMotionLevel.current.decorative) tween(Motion.ENTER_MS, easing = Motion.Release) else snap(), label = "portions")
    Column(Modifier.fillMaxWidth().cloth(rememberStripes(ingredients)).padding(vertical = 16.dp, horizontal = SELVEDGE), Arrangement.spacedBy(16.dp)) {
        if (asList) {
            for (line in ingredients) {
                val quantity = scale(line.quantity, base, servings)
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Bowl(line.name, line.aisle, size = 64.dp)
                    Column(Modifier.weight(1f)) { PopoteText(line.name, style = PopoteTheme.type.strong); Quantity(quantity, line.unit) }
                }
            }
        } else {
            ingredients.chunked(COLUMNS).forEachIndexed { row, lines ->
                Row(Modifier.fillMaxWidth()) {
                    lines.forEachIndexed { column, line ->
                        val quantity = scale(line.quantity, base, servings)
                        val spoken = listOf(QuantityFormat.spokenLabel(quantity, line.unit), line.name).filter { it.isNotEmpty() }.joinToString(", ")
                        Column(Modifier.weight(1f).padding(horizontal = 4.dp).clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                            Bowl(line.name, line.aisle, Modifier.settleIn(row * COLUMNS + column, 220), 84.dp) { fill.value }
                            PopoteText(line.name, style = PopoteTheme.type.strong, align = TextAlign.Center)
                            Quantity(quantity, line.unit)
                        }
                    }
                    repeat(COLUMNS - lines.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val COLUMNS = 3

@Composable
private fun Quantity(quantity: Double, unit: String?) {
    val text = QuantityFormat.label(quantity, unit)
    if (text.isNotEmpty()) RollingDigits(text, PopoteTheme.type.figure, color = PopoteTheme.colors.ink)
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.padding(top = 4.dp), Arrangement.spacedBy(14.dp)) {
    PopoteText(title, Modifier.semantics { heading() }, PopoteTheme.type.title)
    content()
}

@Composable
private fun Step(number: Int, text: String) {
    val spoken = stringResource(R.string.recipe_step_spoken, number, text)
    Row(Modifier.clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(14.dp)) {
        PopoteText(number.toString(), Modifier.widthIn(min = 26.dp), PopoteTheme.type.title, PopoteTheme.colors.accent)
        PopoteText(text, Modifier.weight(1f))
    }
}
