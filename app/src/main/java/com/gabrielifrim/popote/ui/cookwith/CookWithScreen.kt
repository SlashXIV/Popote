package com.gabrielifrim.popote.ui.cookwith

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.data.IngredientEntity
import com.gabrielifrim.popote.domain.Match
import com.gabrielifrim.popote.domain.cookWith
import com.gabrielifrim.popote.domain.fold
import com.gabrielifrim.popote.domain.matches
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.PushedScreen
import com.gabrielifrim.popote.ui.component.RecipeRow
import com.gabrielifrim.popote.ui.component.SearchField
import com.gabrielifrim.popote.ui.component.bleed
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.drawing.Looks
import com.gabrielifrim.popote.ui.drawing.SELVEDGE
import com.gabrielifrim.popote.ui.drawing.cloth
import com.gabrielifrim.popote.ui.drawing.stripeOf
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class CookWithState(val search: String, val chosen: Set<String>, val ingredients: List<IngredientEntity>, val matches: List<Match>)

class CookWithViewModel(app: PopoteApp) : ViewModel() {
    val search = MutableStateFlow("")
    private val chosen = MutableStateFlow(emptySet<String>())

    val state = combine(app.recipes.ingredients, app.recipes.recipes, search, chosen) { catalog, recipes, search, chosen ->
        val uses = recipes.flatMap { r -> r.ingredients.map { fold(it.name) } }.groupingBy { it }.eachCount()
        // Choisis d'abord, puis les plus utilisés : les basiques sont là sans chercher.
        val shown = catalog.filter { uses.containsKey(fold(it.name)) && (matches(it.name, search) || it.name in chosen) }
            .sortedWith(compareByDescending<IngredientEntity> { it.name in chosen }.thenByDescending { uses[fold(it.name)] }).take(if (search.isBlank()) maxOf(SHOWN, (chosen.size + 7) / 4 * 4) else 60) // par rangs de quatre : choisir ne repousse pas les recettes
        CookWithState(search, chosen, shown, cookWith(recipes, chosen))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggle(name: String) = chosen.update { if (name in it) it - name else it + name }

    private companion object {
        const val SHOWN = 12
    }
}

@Composable
fun CookWithScreen(app: PopoteApp, onBack: () -> Unit, openRecipe: (Long) -> Unit) {
    val model = viewModel { CookWithViewModel(app) }
    val state = model.state.collectAsStateWithLifecycle().value ?: return
    val haptics = rememberHaptics()
    PushedScreen(stringResource(R.string.cookwith_title), onBack) {
        SearchField(state.search, { model.search.value = it }, stringResource(R.string.cookwith_hint))
        if (state.ingredients.isNotEmpty()) {
            // Chaque ingrédient choisi tisse sa rayure dans les lisières du torchon, dans l'ordre où on l'a pris.
            val stripes = remember(state.chosen, state.ingredients) { state.chosen.mapNotNull { name -> state.ingredients.find { it.name == name } }.map { stripeOf(Looks.of(it.name, it.aisle)) } }
            val columns = if (LocalDensity.current.fontScale > 1.4f) 2 else 4
            Column(Modifier.bleed().cloth(stripes).padding(vertical = 16.dp, horizontal = SELVEDGE), Arrangement.spacedBy(14.dp)) {
                for (row in state.ingredients.chunked(columns)) Row(Modifier.fillMaxWidth()) {
                    for (item in row) IngredientBowl(item, item.name in state.chosen, Modifier.weight(1f)) { haptics.tick(); model.toggle(item.name) }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        } else PopoteText(stringResource(R.string.cookwith_unknown), color = PopoteTheme.colors.mute)

        if (state.chosen.isEmpty()) {
            PopoteText(stringResource(R.string.cookwith_help), color = PopoteTheme.colors.mute)
        } else {
            PopoteText(pluralStringResource(R.plurals.cookwith_found, state.matches.size, state.matches.size), Modifier.padding(top = 6.dp).semantics { heading() }, PopoteTheme.type.title)
            for (match in state.matches) {
                val detail = if (match.missing.isEmpty()) stringResource(R.string.cookwith_complete)
                else if (match.missing.size <= 3) stringResource(R.string.cookwith_missing_names, match.missing.joinToString(", ") { it.lowercase() })
                else pluralStringResource(R.plurals.cookwith_missing, match.missing.size, match.missing.size)
                RecipeRow(match.recipe, detail, onClick = { openRecipe(match.recipe.id) })
            }
        }
    }
}

@Composable
private fun IngredientBowl(item: IngredientEntity, chosen: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val fill = animateFloatAsState(if (chosen) 1f else 0f, if (LocalMotionLevel.current.decorative) tween(Motion.ENTER_MS, easing = Motion.Release) else snap(), label = "choisi")
    Column(modifier.toggleable(chosen, remember { MutableInteractionSource() }, null, role = Role.Checkbox) { onToggle() }.padding(horizontal = 2.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
        Bowl(item.name, item.aisle, size = 64.dp) { fill.value }
        PopoteText(item.name, style = PopoteTheme.type.label, color = if (chosen) PopoteTheme.colors.accent else PopoteTheme.colors.ink, align = TextAlign.Center)
    }
}
