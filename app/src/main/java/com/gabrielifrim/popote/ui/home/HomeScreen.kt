package com.gabrielifrim.popote.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.RecipeSort
import com.gabrielifrim.popote.domain.RecipeVocabulary
import com.gabrielifrim.popote.domain.browse
import com.gabrielifrim.popote.ui.component.ActionRow
import com.gabrielifrim.popote.ui.component.Chip
import com.gabrielifrim.popote.ui.component.EmptyBowl
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.Icon
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.PictureScrim
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.RecipePicture
import com.gabrielifrim.popote.ui.component.SearchField
import com.gabrielifrim.popote.ui.component.Sheet
import com.gabrielifrim.popote.ui.component.StatusBarIcons
import com.gabrielifrim.popote.ui.component.StatusBarVeil
import com.gabrielifrim.popote.ui.component.Tab
import com.gabrielifrim.popote.ui.component.TabScreen
import com.gabrielifrim.popote.ui.component.ZoneHeader
import com.gabrielifrim.popote.ui.component.coverHeight
import com.gabrielifrim.popote.ui.drawing.Hem
import com.gabrielifrim.popote.ui.drawing.PlainHem
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.durationLabel
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.sharedCover
import com.gabrielifrim.popote.ui.sharedHem
import com.gabrielifrim.popote.ui.theme.OnZone
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class Filter(val searching: Boolean = false, val search: String = "", val favorites: Boolean = false, val tags: Set<String> = emptySet()) {
    val active get() = searching || favorites || tags.isNotEmpty()
}

/** Le plat mis en avant : prévu ce soir ([servings] connu), ou un favori proposé quand rien n'est prévu. */
data class Tonight(val recipe: Recipe, val servings: Int?)

data class HomeState(val total: Int, val recipes: List<Recipe>, val tonight: Tonight?, val tags: List<String>, val filter: Filter, val sort: RecipeSort)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val app: PopoteApp) : ViewModel() {
    val filter = MutableStateFlow(Filter())
    private val today = MutableStateFlow(LocalDate.now())
    private val meals = today.flatMapLatest { app.planning.meals(it, it) }

    /** L'app peut rester ouverte d'un jour à l'autre : « ce soir » suit. */
    fun refresh() { today.value = LocalDate.now() }
    fun sortBy(sort: RecipeSort) = app.settings.update { copy(sort = sort) }

    val state = combine(app.recipes.recipes, app.recipes.tags, meals, filter, app.settings.settings) { all, tags, meals, filter, settings ->
        val planned = meals.firstNotNullOfOrNull { meal -> all.find { it.id == meal.recipeId }?.let { Tonight(it, meal.servings) } }
        val favorites = all.filter { it.favorite }.sortedBy { it.id }
        // Un favori différent chaque jour, le même toute la journée.
        val idea = favorites.getOrNull(if (favorites.isEmpty()) 0 else (today.value.toEpochDay() % favorites.size).toInt())?.let { Tonight(it, null) }
        HomeState(
            total = all.size,
            recipes = browse(all, filter.search, filter.tags, settings.sort).filter { !filter.favorites || it.favorite },
            tonight = if (filter.active) null else planned ?: idea,
            tags = tags.filter { tag -> all.any { tag in it.tags } },
            filter = filter,
            sort = settings.sort,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun HomeScreen(app: PopoteApp, onTab: (Tab) -> Unit, openRecipe: (Long) -> Unit, cook: (Long, Int) -> Unit, open: (String) -> Unit) = TabScreen(Tab.RECIPES, onTab) {
    val model = viewModel { HomeViewModel(app) }
    LifecycleResumeEffect(Unit) { model.refresh(); onPauseOrDispose { } }
    val state = model.state.collectAsStateWithLifecycle().value ?: return@TabScreen
    var adding by remember { mutableStateOf(false) }
    var sorting by remember { mutableStateOf(false) }
    val filter = state.filter
    val tonight = state.tonight
    val actions: @Composable RowScope.() -> Unit = {
        val label = stringResource(if (filter.searching) R.string.action_close_search else R.string.action_search)
        if (state.total > 0 || filter.searching) IconAction(if (filter.searching) Glyph.CLOSE else Glyph.SEARCH, label, { model.filter.value = filter.copy(searching = !filter.searching, search = "") })
        IconAction(Glyph.PLUS, stringResource(R.string.action_add), { adding = true })
        IconAction(Glyph.GEAR, stringResource(R.string.settings_title), { open("settings") })
    }
    val grid = rememberLazyGridState()
    Column(Modifier.fillMaxSize()) {
        // Sans plat du soir à montrer, le titre prend sa place et reste là : la recherche ne défile pas avec ses résultats.
        if (tonight == null) {
            ZoneHeader(stringResource(R.string.home_title), detail = if (filter.active && state.recipes.isNotEmpty()) recipesLabel(state.recipes.size) else null, actions = actions) {
                if (filter.searching) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    SearchField(filter.search, { model.filter.value = filter.copy(search = it) }, stringResource(R.string.home_search_hint), Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).focusRequester(focus))
                }
            }
            PlainHem()
        }
        if (state.total == 0) Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), Arrangement.Center) { Empty(stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_text)) { adding = true } }
        else Box(Modifier.weight(1f)) {
            LazyVerticalGrid(
                GridCells.Adaptive(150.dp),
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                grid,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                fun wide(key: String, content: @Composable () -> Unit) = item(key, { GridItemSpan(maxLineSpan) }) { content() }

                if (tonight != null) {
                    wide("ce soir") { TonightPoster(tonight, openRecipe) { cook(tonight.recipe.id, tonight.servings ?: tonight.recipe.servings) } }
                    wide("titre") {
                        Row(Modifier.padding(start = 20.dp, end = 6.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            val spoken = recipesLabel(state.total)
                            Row(Modifier.weight(1f).clearAndSetSemantics { heading(); contentDescription = spoken }, Arrangement.spacedBy(10.dp)) {
                                PopoteText(stringResource(R.string.home_title), Modifier.alignByBaseline(), PopoteTheme.type.page)
                                PopoteText(state.total.toString(), Modifier.alignByBaseline(), PopoteTheme.type.figure, PopoteTheme.colors.mute)
                            }
                            actions()
                        }
                    }
                }
                wide("filtres") {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 8.dp, end = 20.dp, bottom = 8.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                        IconAction(Glyph.SORT, stringResource(R.string.sort_by, stringResource(sortLabels.getValue(state.sort))), { sorting = true })
                        FilterWord(stringResource(R.string.home_favorites), filter.favorites) { model.filter.value = filter.copy(favorites = it) }
                        for (tag in state.tags) FilterWord(tag, tag in filter.tags) { on -> model.filter.value = filter.copy(tags = if (on) filter.tags + tag else filter.tags - tag) }
                    }
                }
                if (filter.searching) wide("cuisiner avec") { ActionRow(stringResource(R.string.cookwith_title), { open("cookwith") }, Modifier.padding(horizontal = 20.dp), help = stringResource(R.string.cookwith_help)) }
                if (state.recipes.isEmpty()) wide("vide") { Empty(stringResource(R.string.home_no_match_title), stringResource(R.string.home_no_match_text)) }
                items(state.recipes, key = { it.id }) { recipe ->
                    // La couverture du plat du soir est déjà à l'écran : deux éléments partagés de même clé se gêneraient.
                    RecipeCard(recipe, shared = recipe.id != tonight?.recipe?.id, onClick = { openRecipe(recipe.id) })
                }
            }
            if (tonight != null) StatusBarOverPoster(grid)
        }
    }

    if (adding) Sheet(stringResource(R.string.add_title), { adding = false }) {
        ActionRow(stringResource(R.string.add_write), { adding = false; open("edit/0") }, help = stringResource(R.string.add_write_help))
        ActionRow(stringResource(R.string.add_link), { adding = false; open("web") }, help = stringResource(R.string.add_link_help))
        ActionRow(stringResource(R.string.add_paste), { adding = false; open("import") }, help = stringResource(R.string.add_paste_help))
    }
    if (sorting) Sheet(stringResource(R.string.sort_title), { sorting = false }) { close ->
        for ((sort, label) in sortLabels) Chip(stringResource(label), sort == state.sort, { model.sortBy(sort); close() })
    }
}

private val sortLabels = mapOf(
    RecipeSort.FAVORITES to R.string.sort_favorites, RecipeSort.RECENT to R.string.sort_recent, RecipeSort.TITLE to R.string.sort_title_order, RecipeSort.TIME to R.string.sort_time,
)

private val POSTER_COVER = 240.dp

/** Sous l'heure et la batterie : la couverture, puis la zone du plat du soir, puis la page. Rien ne s'y mêle en défilant. */
@Composable
private fun StatusBarOverPoster(grid: LazyGridState) {
    val colors = PopoteTheme.colors
    val cover = with(LocalDensity.current) { coverHeight(POSTER_COVER).toPx() }
    val onPoster by remember { derivedStateOf { grid.firstVisibleItemIndex == 0 } }
    val pastCover by remember(cover) { derivedStateOf { grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > cover * .8f } }
    StatusBarIcons(light = onPoster || colors.night)
    if (pastCover) StatusBarVeil(if (onPoster) colors.zone else colors.background)
}

/** Le plat du soir, en affiche : sa couverture jusqu'en haut de l'écran, son ourlet, et son nom sur la zone. */
@Composable
private fun TonightPoster(tonight: Tonight, openRecipe: (Long) -> Unit, onCook: () -> Unit) {
    val recipe = tonight.recipe
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { openRecipe(recipe.id) }) {
        Box {
            RecipePicture(recipe, Modifier.fillMaxWidth().height(coverHeight(POSTER_COVER)).sharedCover(recipe.id))
            PictureScrim()
        }
        Hem(rememberStripes(recipe.ingredients), 24.dp, Modifier.sharedHem(recipe.id))
        OnZone {
            Column(Modifier.fillMaxWidth().background(PopoteTheme.colors.background).padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 20.dp)) {
                PopoteText(recipe.title, Modifier.semantics { heading() }, PopoteTheme.type.poster)
                val details = listOfNotNull(servingsLabel(tonight.servings ?: recipe.servings), recipe.totalMinutes?.let { durationLabel(it) }).joinToString(", ")
                PopoteText(if (tonight.servings != null) stringResource(R.string.home_tonight, details) else stringResource(R.string.home_suggestion), Modifier.padding(top = 10.dp, bottom = 16.dp), PopoteTheme.type.data, PopoteTheme.colors.mute)
                PopoteButton(stringResource(R.string.action_cook), onCook, Modifier.fillMaxWidth())
            }
        }
    }
}

/** Un filtre : un mot, souligné quand il est allumé. */
@Composable
private fun FilterWord(text: String, selected: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = PopoteTheme.colors
    Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).toggleable(selected, role = Role.Checkbox, onValueChange = onToggle).padding(horizontal = 8.dp), Alignment.Center) {
        PopoteText(
            text, Modifier.drawBehind { if (selected) drawRect(colors.accent, Offset(0f, size.height + 2.dp.toPx()), Size(size.width, 3.dp.toPx())) },
            PopoteTheme.type.strong, if (selected) colors.accent else colors.mute, maxLines = 1,
        )
    }
}

@Composable
private fun recipesLabel(count: Int) = pluralStringResource(R.plurals.recipes, count, count)

/** Les couvertures vont de bord à bord et se touchent : un patchwork, pas des cartes. */
@Composable
private fun RecipeCard(recipe: Recipe, shared: Boolean, onClick: () -> Unit) {
    val colors = PopoteTheme.colors
    val details = listOfNotNull(recipe.totalMinutes?.let { durationLabel(it) }, servingsLabel(recipe.servings)).joinToString(", ")
    val spoken = listOfNotNull(recipe.title, if (recipe.favorite) stringResource(R.string.home_favorite) else null, details).joinToString(", ")
    Column(Modifier.clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = spoken }.padding(bottom = 18.dp)) {
        Box {
            RecipePicture(recipe, Modifier.fillMaxWidth().aspectRatio(1f).then(if (shared) Modifier.sharedCover(recipe.id) else Modifier).clipToBounds())
            if (recipe.favorite) Box(Modifier.align(Alignment.TopStart).padding(8.dp).background(colors.surface, CircleShape).padding(7.dp)) { Icon(Glyph.STAR, tint = colors.accent, size = 18.dp, filled = true) }
        }
        Hem(rememberStripes(recipe.ingredients), 11.dp, if (shared) Modifier.sharedHem(recipe.id) else Modifier)
        Column(Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp), Arrangement.spacedBy(3.dp)) {
            PopoteText(recipe.title, style = PopoteTheme.type.name, maxLines = 4)
            PopoteText(details, style = PopoteTheme.type.data, color = colors.mute)
        }
    }
}

@Composable
private fun Empty(title: String, text: String, onAdd: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 34.dp, vertical = 56.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        EmptyBowl(RecipeVocabulary.aisles.first())
        PopoteText(title, style = PopoteTheme.type.page, align = TextAlign.Center)
        PopoteText(text, color = PopoteTheme.colors.mute, align = TextAlign.Center)
        if (onAdd != null) PopoteButton(stringResource(R.string.action_add), onAdd, Modifier.fillMaxWidth())
    }
}
