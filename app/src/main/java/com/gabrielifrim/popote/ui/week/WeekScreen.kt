package com.gabrielifrim.popote.ui.week

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
        val sunday = state.monday.plusDays(6)
        val from = if (sunday.month == state.monday.month) state.monday.dayOfMonth.toString() else DAY_MONTH.format(state.monday)
        ZoneHeader(stringResource(R.string.week_title), detail = stringResource(R.string.week_range, from, DAY_MONTH.format(sunday)), actions = {
            IconAction(Glyph.BACK, stringResource(R.string.week_previous), { model.move(-1) })
            IconAction(Glyph.FORWARD, stringResource(R.string.week_next), { model.move(1) })
        })
        Column(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 12.dp)) { for (day in 0L..6L) {
            val date = state.monday.plusDays(day)
            Day(date, date == state.today, state.meals[date].orEmpty(), onAdd = { adding = date }, onMeal = { editing = it.entity.id })
            if (day < 6) Spacer(Modifier.fillMaxWidth().height(1.dp).background(PopoteTheme.colors.line))
        } }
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

@Composable
private fun Day(date: LocalDate, today: Boolean, meals: List<Meal>, onAdd: () -> Unit, onMeal: (Meal) -> Unit) {
    val colors = PopoteTheme.colors
    val spoken = FULL_DAY.format(date)
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Column(Modifier.widthIn(min = 44.dp).clearAndSetSemantics { contentDescription = spoken; heading() }, horizontalAlignment = Alignment.CenterHorizontally) {
            PopoteText(SHORT_DAY.format(date), style = PopoteTheme.type.data, color = if (today) colors.accent else colors.mute)
            PopoteText(date.dayOfMonth.toString(), style = PopoteTheme.type.clock, color = if (today) colors.accent else colors.ink)
        }
        Column(Modifier.weight(1f)) {
            for (meal in meals) {
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onMeal(meal) }.padding(vertical = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    RecipePicture(meal.recipe, Modifier.size(56.dp).clipToBounds())
                    Column(Modifier.weight(1f)) {
                        PopoteText(meal.recipe.title, style = PopoteTheme.type.name)
                        PopoteText(servingsLabel(meal.entity.servings), style = PopoteTheme.type.small, color = colors.mute)
                    }
                }
            }
            if (meals.isEmpty()) {
                val label = stringResource(R.string.week_add_to, spoken)
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onAdd).clearAndSetSemantics { contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
                    PopoteText(stringResource(R.string.week_add), style = PopoteTheme.type.strong, color = colors.accent)
                }
            }
        }
        if (meals.isNotEmpty()) IconAction(Glyph.PLUS, stringResource(R.string.week_add_to, spoken), onAdd, tint = colors.mute)
    }
}
