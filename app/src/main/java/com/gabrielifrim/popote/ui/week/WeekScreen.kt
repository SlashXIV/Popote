package com.gabrielifrim.popote.ui.week

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.data.PlannedMealEntity
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.ui.component.ActionRow
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.RecipePicker
import com.gabrielifrim.popote.ui.component.RecipePicture
import com.gabrielifrim.popote.ui.component.Sheet
import com.gabrielifrim.popote.ui.component.Tab
import com.gabrielifrim.popote.ui.component.TabScreen
import com.gabrielifrim.popote.ui.component.ZoneHeader
import com.gabrielifrim.popote.ui.drawing.Band
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.recipe.ServingsStepper
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Meal(val entity: PlannedMealEntity, val recipe: Recipe)
data class WeekState(val monday: LocalDate, val today: LocalDate, val meals: Map<LocalDate, List<Meal>>, val recipes: List<Recipe>)

@OptIn(ExperimentalCoroutinesApi::class)
class WeekViewModel(private val app: PopoteApp) : ViewModel() {
    private val today = MutableStateFlow(LocalDate.now())
    private val monday = MutableStateFlow(mondayOf(LocalDate.now()))

    val state = combine(monday, monday.flatMapLatest { app.planning.meals(it, it.plusDays(6)) }, app.recipes.recipes, today) { monday, meals, recipes, today ->
        val byId = recipes.associateBy { it.id }
        WeekState(monday, today, meals.mapNotNull { meal -> byId[meal.recipeId]?.let { Meal(meal, it) } }.groupBy { it.entity.date }, recipes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** L'app peut rester ouverte plusieurs jours : au retour, « aujourd'hui » et la semaine suivent. */
    fun refresh() {
        val now = LocalDate.now()
        if (now == today.value) return
        if (monday.value == mondayOf(today.value)) monday.value = mondayOf(now)
        today.value = now
    }

    fun move(weeks: Long) { monday.value = monday.value.plusWeeks(weeks) }
    fun add(date: LocalDate, recipe: Recipe) = viewModelScope.launch { app.planning.add(date, recipe.id, recipe.servings) }
    fun setServings(meal: Meal, servings: Int) = viewModelScope.launch { app.planning.setServings(meal.entity.id, servings) }
    fun remove(meal: Meal) = viewModelScope.launch { app.planning.remove(meal.entity) }
    fun restore(meal: Meal) = viewModelScope.launch { app.planning.restore(meal.entity) }
    fun shop() = viewModelScope.launch { state.value?.let { week -> app.shopping.addMeals(week.meals.values.flatten().map { it.entity }) } }

    private fun mondayOf(date: LocalDate) = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}

private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)
private val FULL_DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)
private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)
private val SHORT_DATE = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)

@Composable
fun WeekScreen(app: PopoteApp, onTab: (Tab) -> Unit, openRecipe: (Long) -> Unit) {
    val model = viewModel { WeekViewModel(app) }
    LifecycleResumeEffect(Unit) { model.refresh(); onPauseOrDispose { } }
    val week by model.state.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val haptics = rememberHaptics()
    val shop: (@Composable () -> Unit)? = if (week?.meals.isNullOrEmpty()) null else { {
        val added = stringResource(R.string.week_shopped)
        val see = stringResource(R.string.action_see)
        PopoteButton(stringResource(R.string.week_shop), { haptics.confirm(); model.shop(); messages.show(added, see) { onTab(Tab.SHOPPING) } }, Modifier.fillMaxWidth())
    } }
    TabScreen(Tab.WEEK, onTab, shop) { week?.let { WeekContent(it, model, openRecipe) } }
}

@Composable
private fun WeekContent(state: WeekState, model: WeekViewModel, openRecipe: (Long) -> Unit) {
    val messages = LocalMessages.current
    val haptics = rememberHaptics()
    var adding by remember { mutableStateOf<LocalDate?>(null) }
    var editing by remember { mutableStateOf<Long?>(null) }

    Column(Modifier.fillMaxSize()) {
        // Les dates tiennent à côté du titre, sauf en grande police ou sur un petit écran : elles passent alors dessous.
        val beside = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() >= 300.dp + 70.dp * fontScale }
        val span: @Composable () -> Unit = { WeekSpan(state.monday, model::move) }
        ZoneHeader(stringResource(R.string.week_title), actions = { if (beside) span() }) { if (!beside) span() }
        // La hauteur de l'écran est un minimum : la couverture d'aujourd'hui prend ce que les sept jours laissent.
        Column(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).verticalScroll(rememberScrollState())) {
            for (day in 0L..6L) {
                val date = state.monday.plusDays(day)
                val meals = state.meals[date].orEmpty()
                val onMeal: (Meal) -> Unit = { editing = it.entity.id }
                if (date == state.today && meals.isNotEmpty()) TodayCovers(meals, onMeal, Modifier.weight(1f, fill = false))
                Day(date, state.today, meals, onAdd = { adding = date }, onMeal)
            }
        }
    }

    adding?.let { date ->
        RecipePicker(FULL_DAY.format(date).replaceFirstChar { it.uppercase() }, state.recipes, { adding = null }, detail = { servingsLabel(it.servings) }) { recipe, close ->
            haptics.tick(); model.add(date, recipe); close()
        }
    }
    state.meals.values.flatten().find { it.entity.id == editing }?.let { meal ->
        val removed = stringResource(R.string.week_removed, meal.recipe.title)
        val undo = stringResource(R.string.action_undo)
        Sheet(meal.recipe.title, { editing = null }) { close ->
            ServingsStepper(meal.entity.servings, { model.setServings(meal, it) })
            ActionRow(stringResource(R.string.week_open_recipe), { editing = null; openRecipe(meal.recipe.id) })
            PopoteButton(stringResource(R.string.week_remove), { model.remove(meal); messages.show(removed, undo) { model.restore(meal) }; close() }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
        }
    }
}

/** « 21–27 déc. » entre ses deux flèches. */
@Composable
private fun WeekSpan(monday: LocalDate, move: (Long) -> Unit) {
    val sunday = monday.plusDays(6)
    val sameMonth = sunday.month == monday.month
    val spoken = stringResource(R.string.week_range, if (sameMonth) monday.dayOfMonth.toString() else DAY_MONTH.format(monday), DAY_MONTH.format(sunday))
    val written = if (sameMonth) stringResource(R.string.week_span, monday.dayOfMonth.toString(), SHORT_DATE.format(sunday)) else stringResource(R.string.week_span_months, SHORT_DATE.format(monday), SHORT_DATE.format(sunday))
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconAction(Glyph.BACK, stringResource(R.string.week_previous), { move(-1) })
        PopoteText(written, Modifier.clearAndSetSemantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite }, PopoteTheme.type.data, PopoteTheme.colors.mute, TextAlign.Center)
        IconAction(Glyph.FORWARD, stringResource(R.string.week_next), { move(1) })
    }
}

/** Les plats d'aujourd'hui, dans la place qui reste : les sept jours d'abord. Trop mince pour qu'on y voie un plat, elle s'efface. */
@Composable
private fun TodayCovers(meals: List<Meal>, onMeal: (Meal) -> Unit, modifier: Modifier) = Row(
    modifier.layout { measurable, constraints ->
        val height = minOf(constraints.maxHeight, 240.dp.roundToPx()).let { if (it < 56.dp.roundToPx()) 0 else it }
        val row = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(row.width, height) { row.place(0, 0) }
    },
    Arrangement.spacedBy(3.dp),
) {
    // TalkBack a déjà la ligne du repas, juste dessous.
    for (meal in meals) RecipePicture(meal.recipe, Modifier.weight(1f).fillMaxHeight().clipToBounds().clearAndSetSemantics { }.clickable { onMeal(meal) })
}

/** Un chiffre n'a pas de jambage : sa boîte s'arrête à la ligne de base, et le nom du jour se lit juste dessous. */
private fun Modifier.toBaseline() = layout { measurable, constraints ->
    val text = measurable.measure(constraints)
    layout(text.width, text[LastBaseline]) { text.place(0, 0) }
}

/** Un jour prévu est tissé des rayures de ses plats, un jour libre reste en lin nu. Aujourd'hui est le seul en grand ; un jour passé s'efface. */
@Composable
private fun Day(date: LocalDate, today: LocalDate, meals: List<Meal>, onAdd: () -> Unit, onMeal: (Meal) -> Unit) {
    val colors = PopoteTheme.colors
    val type = PopoteTheme.type
    val isToday = date == today
    val past = date < today
    val free = meals.isEmpty()
    val spoken = FULL_DAY.format(date).let { if (isToday) stringResource(R.string.week_today, it) else it }
    val add = stringResource(R.string.week_add_to, spoken)
    Row(Modifier.fillMaxWidth().background(if (isToday) colors.surface else colors.background).padding(start = 20.dp, end = 6.dp, top = if (past || free) 0.dp else 4.dp, bottom = if (past || free) 0.dp else 5.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        // 62 dp en police normale : la colonne suit la taille des chiffres, et les noms des plats restent alignés.
        val label = Modifier.widthIn(min = with(LocalDensity.current) { type.figure.fontSize.toDp() } * 2.7f).clearAndSetSemantics { contentDescription = spoken; heading() }
        if (!isToday && (past || free)) Row(label, Arrangement.spacedBy(6.dp)) {
            PopoteText(date.dayOfMonth.toString(), Modifier.alignByBaseline(), type.figure, colors.mute)
            PopoteText(SHORT_DAY.format(date), Modifier.alignByBaseline(), type.data, colors.mute)
        } else Column(label) {
            PopoteText(date.dayOfMonth.toString(), Modifier.toBaseline(), if (isToday) type.today else type.clock, color = if (isToday) colors.accent else colors.ink)
            PopoteText(SHORT_DAY.format(date), style = type.data, color = colors.mute)
        }
        Column(Modifier.weight(1f)) {
            for (meal in meals) Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onMeal(meal) }.heightIn(min = 48.dp), Arrangement.Center) {
                PopoteText(meal.recipe.title, style = if (isToday && meals.size == 1) type.title else type.name, color = if (past) colors.mute else colors.ink)
                val servings = servingsLabel(meal.entity.servings)
                if (!past) PopoteText(if (isToday) stringResource(R.string.home_tonight, servings) else servings, style = type.data, color = colors.mute)
            }
            if (free) Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onAdd).clearAndSetSemantics { contentDescription = add }, Alignment.CenterStart) {
                PopoteText(stringResource(R.string.week_add), style = type.strong, color = colors.accent)
            }
        }
        if (!free) IconAction(Glyph.PLUS, add, onAdd, tint = colors.mute)
    }
    if (free) Spacer(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    else Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { for (meal in meals) Band(rememberStripes(meal.recipe.ingredients), Modifier.weight(1f).height(if (isToday) 22.dp else if (past) 6.dp else 9.dp)) }
}
