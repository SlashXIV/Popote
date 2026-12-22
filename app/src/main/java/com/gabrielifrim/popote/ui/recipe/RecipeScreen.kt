package com.gabrielifrim.popote.ui.recipe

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.QuantityFormat
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.scale
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.RecipePicture
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.durationLabel
import com.gabrielifrim.popote.ui.motion.RollingDigits
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.motion.settleIn
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.sharedCover
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecipeViewModel(private val app: PopoteApp, private val id: Long) : ViewModel() {
    val recipe = app.recipes.recipe(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun toggleFavorite() { recipe.value?.let { viewModelScope.launch { app.recipes.setFavorite(id, !it.favorite) } } }
}

@Composable
fun RecipeScreen(app: PopoteApp, id: Long, onBack: () -> Unit) {
    val model = viewModel { RecipeViewModel(app, id) }
    val recipe = model.recipe.collectAsStateWithLifecycle().value ?: return
    var servings by rememberSaveable(recipe.servings) { mutableIntStateOf(recipe.servings) }
    Box(Modifier.fillMaxSize().background(PopoteTheme.colors.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            RecipePicture(recipe, Modifier.fillMaxWidth().height(260.dp).sharedCover(id))
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 40.dp).windowInsetsPadding(WindowInsets.navigationBars),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Heading(recipe)
                ServingsStepper(servings, { servings = it })
                if (recipe.ingredients.isNotEmpty()) MiseEnPlace(recipe.ingredients, recipe.servings, servings)
                if (recipe.steps.isNotEmpty()) Section(stringResource(R.string.recipe_steps)) { recipe.steps.forEachIndexed { i, step -> Step(i + 1, step) } }
                recipe.notes?.let { Section(stringResource(R.string.recipe_notes)) { PopoteText(it) } }
            }
        }
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 6.dp), Arrangement.SpaceBetween) {
            IconAction(Glyph.BACK, stringResource(R.string.action_back), onBack, onPhoto = true)
            IconAction(
                Glyph.STAR, stringResource(if (recipe.favorite) R.string.action_unfavorite else R.string.action_favorite), model::toggleFavorite,
                tint = PopoteTheme.colors.favorite, filled = recipe.favorite, onPhoto = true,
            )
        }
    }
}

@Composable
private fun Heading(recipe: Recipe) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    PopoteText(recipe.title, Modifier.semantics { heading() }, PopoteTheme.type.poster)
    val times = listOfNotNull(
        recipe.prepMinutes?.let { stringResource(R.string.recipe_prep, durationLabel(it)) },
        recipe.cookMinutes?.let { stringResource(R.string.recipe_cook, durationLabel(it)) },
    )
    val details = (times + recipe.tags).joinToString(", ")
    if (details.isNotEmpty()) PopoteText(details, style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
}

/** Portions : les chiffres roulent, TalkBack lit « 4 portions ». */
@Composable
fun ServingsStepper(servings: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val haptics = rememberHaptics()
    fun step(delta: Int) { val next = (servings + delta).coerceIn(1, MAX_SERVINGS); if (next != servings) { haptics.tick(); onChange(next) } }
    Row(modifier.fillMaxWidth().background(colors.surface, RoundedCornerShape(20.dp)).padding(6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconAction(Glyph.MINUS, stringResource(R.string.recipe_less), { step(-1) })
        val spoken = servingsLabel(servings)
        Column(Modifier.clearAndSetSemantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
            RollingDigits(servings.toString(), PopoteTheme.type.counter, color = colors.ink)
            PopoteText(pluralStringResource(R.plurals.servings_word, servings), style = PopoteTheme.type.small, color = colors.mute)
        }
        IconAction(Glyph.PLUS, stringResource(R.string.recipe_more), { step(1) })
    }
}

const val MAX_SERVINGS = 50

/** La mise en place : un bol par ingrédient sur le plan de travail. En grande police, les bols passent en liste. */
@Composable
private fun MiseEnPlace(ingredients: List<IngredientLine>, base: Int, servings: Int) {
    val shape = RoundedCornerShape(24.dp)
    val asList = LocalDensity.current.fontScale > 1.4f
    Column(Modifier.fillMaxWidth().background(PopoteTheme.colors.worktop, shape).padding(vertical = 16.dp, horizontal = 10.dp), Arrangement.spacedBy(16.dp)) {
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
                        // Le bol montre le mouvement, pas la mesure : de la moitié au plein selon les portions.
                        val fill = remember(servings) { (servings.toFloat() / base).coerceIn(.25f, 2f) / 2f + .25f }.coerceAtMost(1.08f)
                        val spoken = listOf(QuantityFormat.spokenLabel(quantity, line.unit), line.name).filter { it.isNotEmpty() }.joinToString(", ")
                        Column(Modifier.weight(1f).padding(horizontal = 4.dp).clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                            Bowl(line.name, line.aisle, Modifier.settleIn(row * COLUMNS + column, 220), 84.dp, fill)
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
    if (text.isNotEmpty()) RollingDigits(text, PopoteTheme.type.quantity, color = PopoteTheme.colors.mute)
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
