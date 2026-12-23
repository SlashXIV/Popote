package com.gabrielifrim.popote.ui.component

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.browse
import com.gabrielifrim.popote.ui.drawing.Band
import com.gabrielifrim.popote.ui.drawing.Hem
import com.gabrielifrim.popote.ui.drawing.PlainHem
import com.gabrielifrim.popote.ui.drawing.Stripe
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.theme.PopoteTheme

enum class Tab(val route: String, val label: Int, val glyph: Glyph) {
    RECIPES("home", R.string.home_title, Glyph.RECIPES),
    WEEK("week", R.string.week_title, Glyph.WEEK),
    SHOPPING("shopping", R.string.shopping_title, Glyph.BASKET),
}

/** Un écran principal : son contenu, son action s'il en a une, et les trois onglets dessous. */
@Composable
fun TabScreen(tab: Tab, onTab: (Tab) -> Unit, bottom: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = PopoteTheme.colors
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Box(Modifier.weight(1f)) { content() }
        Column(Modifier.messageFloor()) {
            if (bottom != null) Box(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) { bottom() }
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
                        Box(Modifier.background(if (on) colors.zone else colors.surface, CircleShape).padding(horizontal = 20.dp, vertical = 4.dp)) { Icon(item.glyph, tint = if (on) colors.onZone else colors.mute) }
                        PopoteText(stringResource(item.label), style = PopoteTheme.type.label, color = if (on) colors.ink else colors.mute, align = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Un fond sous l'heure et la batterie : ce qui défile ne s'y mêle pas. */
@Composable
fun StatusBarVeil(color: Color) = Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(color))

/** Hauteur d'une couverture en tête d'écran : [upright] debout, un tiers de l'écran au plus quand le téléphone est couché. */
@Composable
fun coverHeight(upright: Dp): Dp = with(LocalDensity.current) { minOf(upright, (LocalWindowInfo.current.containerSize.height * .33f).toDp()) }

/** Une ombre en haut d'une image : l'heure et la batterie, en clair, s'y lisent quelle que soit la photo. */
@Composable
fun PictureScrim() = Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xB01E0818), Color(0x001E0818)))).windowInsetsPadding(WindowInsets.statusBars).height(28.dp))

/** L'heure et la batterie, en clair ([light]) sur une zone ou une couverture. Chaque écran le dit en arrivant. */
@Composable
fun StatusBarIcons(light: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val night = PopoteTheme.colors.night // changer de thème remet les barres à leur défaut
    LaunchedEffect(light, night) { WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !light }
}

/** Les marges d'un écran dont la couverture, elle, va de bord à bord. */
@Composable
fun Modifier.sides() = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = 20.dp)

/**
 * Les boutons d'un écran qui s'ouvre sur une couverture de hauteur [cover] : ronds dessus, puis dans une barre pleine quand elle
 * a défilé, avec le nom du plat et son ourlet. Ils ne recouvrent jamais ce qu'on lit.
 */
@Composable
fun CoverBar(title: String, stripes: List<Stripe>, scroll: ScrollState, cover: Dp, onBack: () -> Unit, actions: @Composable (onPhoto: Boolean) -> Unit) {
    val colors = PopoteTheme.colors
    val turn = with(LocalDensity.current) { (coverHeight(cover) - 72.dp).toPx() } - WindowInsets.statusBars.getTop(LocalDensity.current)
    val onPhoto by remember(turn) { derivedStateOf { scroll.value < turn } }
    StatusBarIcons(light = onPhoto || colors.night)
    if (onPhoto) PictureScrim()
    Column(if (onPhoto) Modifier else Modifier.background(colors.surface)) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).padding(horizontal = 8.dp, vertical = 6.dp),
            Arrangement.spacedBy(if (onPhoto) 4.dp else 0.dp), Alignment.CenterVertically,
        ) {
            IconAction(Glyph.BACK, stringResource(R.string.action_back), onBack, onPhoto = onPhoto)
            // Le titre est déjà lu plus haut : ici, il ne sert qu'aux yeux.
            Box(Modifier.weight(1f).clearAndSetSemantics { }) { if (!onPhoto) PopoteText(title, style = PopoteTheme.type.name, maxLines = 1) }
            actions(onPhoto)
        }
        if (!onPhoto) Hem(stripes, 12.dp)
    }
}

/**
 * Un écran poussé : son titre sur la zone, l'ourlet, le contenu qui défile, et l'action principale épinglée en bas.
 * [below] se lit avec le titre, sur la zone ; [hem] : l'ourlet des plats, quand l'écran en montre ; [cover] : l'image qui ouvre
 * la page, de bord à bord.
 */
@Composable
fun PushedScreen(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: (@Composable () -> Unit)? = null,
    detail: String? = null,
    below: @Composable ColumnScope.() -> Unit = {},
    hem: @Composable () -> Unit = { PlainHem() },
    cover: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = PopoteTheme.colors
    Column(Modifier.fillMaxSize().background(colors.background)) {
        ZoneHeader(title, detail = detail, onBack = onBack, actions = actions, below = below)
        hem()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            cover()
            Column(Modifier.sides().padding(top = 18.dp, bottom = 24.dp), Arrangement.spacedBy(16.dp), content = content)
        }
        Box(Modifier.fillMaxWidth().messageFloor().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))) {
            if (bottom != null) Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { bottom() }
        }
    }
}

/** Une recette en ligne : image, titre, précision, et sa bande dessous. */
@Composable
fun RecipeRow(recipe: Recipe, detail: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Column(modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            RecipePicture(recipe, Modifier.size(64.dp).clipToBounds())
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                PopoteText(recipe.title, style = PopoteTheme.type.name)
                if (detail.isNotEmpty()) PopoteText(detail, style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
            }
            trailing()
        }
        Hem(rememberStripes(recipe.ingredients), 9.dp)
    }
}

/** Un plat cité dans une ligne serrée : ses rayures, puis ce qu'on en dit. En grande police, toute la place va au texte. */
@Composable
fun DishTag(text: String, ingredients: List<IngredientLine>?, color: Color = PopoteTheme.colors.mute) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    if (ingredients != null && LocalDensity.current.fontScale <= 1.4f) Band(rememberStripes(ingredients), Modifier.size(34.dp, 9.dp), mirror = false)
    PopoteText(text, style = PopoteTheme.type.small, color = color)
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
