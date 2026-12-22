package com.gabrielifrim.popote.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.browse
import com.gabrielifrim.popote.ui.theme.PopoteTheme

enum class Tab(val route: String, val label: Int, val glyph: Glyph) {
    RECIPES("home", R.string.home_title, Glyph.RECIPES),
    WEEK("week", R.string.week_title, Glyph.WEEK),
    SHOPPING("shopping", R.string.shopping_title, Glyph.BASKET),
}

/** Un écran principal : son contenu, et les trois onglets dessous. */
@Composable
fun TabScreen(tab: Tab, onTab: (Tab) -> Unit, content: @Composable () -> Unit) {
    val colors = PopoteTheme.colors
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Box(Modifier.weight(1f)) { content() }
        Row(
            Modifier.fillMaxWidth().background(colors.surface).drawBehind { drawRect(colors.line, size = size.copy(height = 1.dp.toPx())) }
                .windowInsetsPadding(WindowInsets.navigationBars).selectableGroup(),
        ) {
            for (item in Tab.entries) {
                val on = item == tab
                Column(
                    Modifier.weight(1f).heightIn(min = 64.dp).selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { if (!on) onTab(item) }.padding(vertical = 8.dp),
                    Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
                ) {
                    Icon(item.glyph, tint = if (on) colors.accent else colors.mute)
                    PopoteText(stringResource(item.label), style = PopoteTheme.type.label, color = if (on) colors.accent else colors.mute, align = TextAlign.Center)
                }
            }
        }
    }
}

/** Le fond, sous l'heure et la batterie : le texte qui défile ne s'y mêle pas. */
@Composable
fun StatusBarVeil(alpha: () -> Float = { 1f }) {
    val background = PopoteTheme.colors.background
    Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).drawBehind { drawRect(background, alpha = alpha()) })
}

/** Un écran poussé : retour, titre, contenu qui défile, et l'action principale épinglée en bas. */
@Composable
fun PushedScreen(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, bottom: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = PopoteTheme.colors
    Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
        Row(Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Glyph.BACK, stringResource(R.string.action_back), onBack)
            PageHeader(title, Modifier.weight(1f), actions = actions)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 24.dp), Arrangement.spacedBy(16.dp), content = content)
        Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
            if (bottom != null) Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { bottom() }
        }
    }
}

/** Une recette en ligne : image, titre, précision. */
@Composable
fun RecipeRow(recipe: Recipe, detail: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(vertical = 6.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        RecipePicture(recipe, Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)))
        Column(Modifier.weight(1f)) {
            PopoteText(recipe.title, style = PopoteTheme.type.section)
            if (detail.isNotEmpty()) PopoteText(detail, style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
        }
        trailing()
    }
}

/** Choisir une recette dans une feuille, avec une recherche dès qu'il y en a beaucoup. */
@Composable
fun RecipePicker(title: String, recipes: List<Recipe>, onDismiss: () -> Unit, detail: @Composable (Recipe) -> String, selected: (Recipe) -> Boolean = { false }, onPick: (Recipe, close: () -> Unit) -> Unit) {
    var search by remember { mutableStateOf("") }
    Sheet(title, onDismiss) { close ->
        if (recipes.size > 6) SearchField(search, { search = it }, stringResource(R.string.home_search_hint))
        val shown = browse(recipes, search)
        if (shown.isEmpty()) PopoteText(stringResource(if (recipes.isEmpty()) R.string.picker_empty else R.string.home_no_match_title), color = PopoteTheme.colors.mute)
        // La feuille défile déjà : une liste paresseuse y demande une hauteur bornée.
        LazyColumn(Modifier.heightIn(max = 460.dp)) {
            items(shown, key = { it.id }) { recipe ->
                RecipeRow(recipe, detail(recipe), onClick = { onPick(recipe, close) }) {
                    if (selected(recipe)) Icon(Glyph.CHECK, Modifier.padding(end = 8.dp), PopoteTheme.colors.accent)
                }
            }
        }
    }
}
