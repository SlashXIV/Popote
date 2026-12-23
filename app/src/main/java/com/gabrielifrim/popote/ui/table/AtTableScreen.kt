package com.gabrielifrim.popote.ui.table

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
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
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.Scheduler
import com.gabrielifrim.popote.domain.ShoppingList
import com.gabrielifrim.popote.domain.Slot
import com.gabrielifrim.popote.plan.Cue
import com.gabrielifrim.popote.plan.MealPlan
import com.gabrielifrim.popote.plan.PlannedDish
import com.gabrielifrim.popote.ui.component.ActionRow
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.DishTag
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.LinkAction
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.PushedScreen
import com.gabrielifrim.popote.ui.component.RecipePicker
import com.gabrielifrim.popote.ui.component.RecipeRow
import com.gabrielifrim.popote.ui.cook.rememberSecond
import com.gabrielifrim.popote.ui.component.toBaseline
import com.gabrielifrim.popote.ui.drawing.Band
import com.gabrielifrim.popote.ui.drawing.SharedHem
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.durationLabel
import com.gabrielifrim.popote.ui.motion.RollingDigits
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import com.gabrielifrim.popote.ui.theme.numeral
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val MINUTE = 60_000L
private val HOUR_MINUTE = DateTimeFormatter.ofPattern("H:mm", Locale.FRANCE)
internal fun clock(at: Long): String = HOUR_MINUTE.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))

data class Dish(val recipe: Recipe, val servings: Int)

/** [slots] sont en minutes depuis l'époque ; [following] : les rappels sont armés. */
data class TableState(val dishes: List<Dish>, val serveAt: Long, val slots: List<Slot>, val earliest: Long, val following: Boolean, val recipes: List<Recipe>)

class AtTableViewModel(private val app: PopoteApp, recipeId: Long, servings: Int) : ViewModel() {
    // Rouvrir depuis un plat du menu suivi montre ce menu, pas un nouveau.
    private val menu = MutableStateFlow(app.plans.plan.value?.takeIf { plan -> plan.dishes.any { it.recipeId == recipeId } } ?: MealPlan(0, listOf(PlannedDish(recipeId, servings))))

    val state = combine(menu, app.plans.plan, app.recipes.recipes) { menu, followed, recipes ->
        val dishes = menu.dishes.mapNotNull { dish -> recipes.find { it.id == dish.recipeId }?.let { Dish(it, dish.servings) } }
        val steps = dishes.map { Scheduler.time(it.recipe) }
        val earliest = (System.currentTimeMillis() / MINUTE + Scheduler.length(steps) + 1) * MINUTE
        val serveAt = if (menu.serveAt > 0) menu.serveAt else suggestion(earliest)
        TableState(dishes, serveAt, Scheduler.plan(steps, (serveAt / MINUTE).toInt()), earliest, followed == menu.copy(serveAt = serveAt), recipes.filter { it.steps.isNotEmpty() })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** 20 h si c'est encore possible, sinon le plus tôt, arrondi aux cinq minutes. */
    private fun suggestion(earliest: Long): Long {
        val dinner = LocalDateTime.now().with(LocalTime.of(20, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return if (dinner >= earliest) dinner else (earliest + 5 * MINUTE - 1) / (5 * MINUTE) * (5 * MINUTE)
    }

    fun shift(minutes: Int) {
        val now = state.value ?: return
        menu.update { it.copy(serveAt = now.serveAt + minutes * MINUTE) }
        if (now.following) follow(now.copy(serveAt = now.serveAt + minutes * MINUTE)) // les rappels suivent le retard
    }

    fun toggle(recipe: Recipe) = menu.update { m -> m.copy(dishes = if (m.dishes.any { it.recipeId == recipe.id }) m.dishes.filter { it.recipeId != recipe.id } else m.dishes + PlannedDish(recipe.id, recipe.servings)) }

    fun follow(state: TableState) {
        val plan = MealPlan(state.serveAt, state.dishes.map { PlannedDish(it.recipe.id, it.servings) })
        val slots = Scheduler.plan(state.dishes.map { Scheduler.time(it.recipe) }, (state.serveAt / MINUTE).toInt())
        menu.value = plan
        // Un rappel par geste, et par cuisson à lancer ou à sortir.
        app.plans.follow(plan, slots.map { s -> state.dishes[s.dish].let { Cue(s.start * MINUTE, it.recipe.title, s.step.text, it.recipe.id, it.servings, s.step.step) } })
    }

    fun stop() = app.plans.stop()
}

/** « À table à 20 h » : on choisit les plats et l'heure, Popote dit quand lancer chaque étape. */
@Composable
fun AtTableScreen(app: PopoteApp, recipeId: Long, servings: Int, onBack: () -> Unit, cook: (Long, Int, Int) -> Unit) {
    val model = viewModel { AtTableViewModel(app, recipeId, servings) }
    val state = model.state.collectAsStateWithLifecycle().value ?: return
    val haptics = rememberHaptics()
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var picking by remember { mutableStateOf(false) }
    val now = rememberSecond()
    val current = state.slots.filter { it.step.handsOn && it.start * MINUTE <= now && now < it.end * MINUTE }.maxByOrNull { it.start }

    val upcoming = current ?: state.slots.firstOrNull { it.step.handsOn && it.start * MINUTE > now }
    val late = state.serveAt < state.earliest && !state.following

    PushedScreen(
        stringResource(R.string.table_title), onBack,
        below = { ServingTime(state, model::shift) },
        hem = { SharedHem(state.dishes.map { it.recipe.ingredients }, 14.dp) },
        bottom = {
            if (state.following) {
                if (upcoming != null) PopoteButton(stringResource(if (current != null) R.string.table_now else R.string.table_next, clock(upcoming.start * MINUTE)), { state.dishes[upcoming.dish].let { cook(it.recipe.id, it.servings, upcoming.step.step) } }, Modifier.fillMaxWidth())
                else PopoteButton(stringResource(R.string.table_stop), model::stop, Modifier.fillMaxWidth(), ButtonKind.SOFT)
            } else if (state.dishes.isNotEmpty()) PopoteButton(stringResource(R.string.table_follow), {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                haptics.confirm(); model.follow(state)
            }, Modifier.fillMaxWidth())
        },
    ) {
        if (late) PopoteText(stringResource(R.string.table_too_early, clock(state.earliest)), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, PopoteTheme.type.strong, PopoteTheme.colors.danger)
        // Une fois le menu suivi, le déroulé suffit : chaque ligne dit son plat.
        if (!state.following) {
            for (dish in state.dishes) RecipeRow(dish.recipe, servingsLabel(dish.servings)) {
                if (state.dishes.size > 1) IconAction(Glyph.CLOSE, stringResource(R.string.table_remove, dish.recipe.title), { model.toggle(dish.recipe) }, tint = PopoteTheme.colors.mute)
            }
            ActionRow(stringResource(R.string.table_add), { picking = true }, help = stringResource(R.string.table_add_help))
        }
        if (state.slots.isNotEmpty()) {
            PopoteText(stringResource(R.string.table_schedule), Modifier.semantics { heading() }, PopoteTheme.type.title)
            Timeline(state, now, current) { slot -> state.dishes[slot.dish].let { cook(it.recipe.id, it.servings, slot.step.step) } }
            if (state.slots.any { it.step.estimated }) PopoteText(stringResource(R.string.table_estimated), style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
            if (state.dishes.size > 1) PopoteText(stringResource(R.string.table_one_oven), style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
        }
        if (state.following && upcoming != null) LinkAction(stringResource(R.string.table_stop), model::stop)
    }
    if (picking) RecipePicker(stringResource(R.string.table_add), state.recipes, { picking = false }, detail = { servingsLabel(it.servings) }, selected = { r -> state.dishes.any { it.recipe.id == r.id } }) { recipe, _ -> haptics.tick(); model.toggle(recipe) }
}

/** L'heure du repas, en grand : tout le reste s'en déduit. */
@Composable
private fun ServingTime(state: TableState, onShift: (Int) -> Unit) {
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconAction(Glyph.MINUS, stringResource(R.string.table_earlier), { haptics.tick(); onShift(-5) })
        RollingDigits(clock(state.serveAt), numeral(112.dp), Modifier.toBaseline(), color = PopoteTheme.colors.ink)
        IconAction(Glyph.PLUS, stringResource(R.string.table_later), { haptics.tick(); onShift(5) })
    }
    state.slots.minOfOrNull { it.start }?.let { start -> PopoteText(stringResource(R.string.table_start, clock(start * MINUTE)), Modifier.fillMaxWidth().padding(top = 8.dp), PopoteTheme.type.data, PopoteTheme.colors.mute, TextAlign.Center) }
}

/** À gauche, ce qu'il faut faire ou lancer, dans l'ordre. À droite, ce qui cuit tout seul, et combien de temps. */
@Composable
private fun Timeline(state: TableState, now: Long, current: Slot?, onOpen: (Slot) -> Unit) {
    val colors = PopoteTheme.colors
    val type = PopoteTheme.type
    val names = remember(state.dishes) { ShoppingList.shortTitles(state.dishes.map { it.recipe.title }) }
    val alone = state.slots.filter { !it.step.handsOn }
    val rows = state.slots // une cuisson aussi se lance : elle a sa ligne, et son ruban dit combien de temps elle dure
    // La hauteur réelle de chaque ligne : les rubans les suivent.
    val measured = remember { mutableStateMapOf<Int, Int>() }
    val hours = Modifier.widthIn(min = with(LocalDensity.current) { type.data.fontSize.toDp() } * 2.75f)

    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            rows.forEachIndexed { i, slot ->
                val past = state.following && slot.end * MINUTE <= now
                val on = state.following && slot === current
                val ink = if (on) colors.onHighlight else if (past) colors.mute else colors.ink
                val soft = if (on) colors.onHighlight else colors.mute
                Row(
                    Modifier.fillMaxWidth().onSizeChanged { measured[i] = it.height }.heightIn(min = 68.dp)
                        // L'étape en cours part du bord de l'écran.
                        .drawBehind { if (on) drawRect(colors.highlight, Offset(-20.dp.toPx(), 0f), Size(size.width + 26.dp.toPx(), size.height)) }
                        .clickable(role = Role.Button) { onOpen(slot) }.padding(vertical = 10.dp),
                    Arrangement.spacedBy(10.dp),
                ) {
                    PopoteText(clock(slot.start * MINUTE), hours, type.data, soft)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                        PopoteText(slot.step.text, style = type.strong, color = ink, maxLines = 3)
                        val length = if (slot.step.estimated) stringResource(R.string.table_about, slot.step.minutes) else durationLabel(slot.step.minutes)
                        val recipe = state.dishes[slot.dish].recipe
                        DishTag(names.getValue(recipe.title) + ", " + if (slot.step.handsOn) length else stringResource(R.string.table_alone, length), recipe.ingredients, soft)
                    }
                }
            }
            Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(10.dp)) {
                PopoteText(clock(state.serveAt), hours.alignByBaseline(), type.data)
                PopoteText(stringResource(R.string.cook_serve), Modifier.alignByBaseline(), type.title)
            }
        }
        if (LocalDensity.current.fontScale <= 1.4f && alone.isNotEmpty()) Ribbons(rows, List(rows.size) { measured[it] ?: 0 }, alone, state)
    }
}

/** Un ruban par cuisson ou repos, aux rayures du plat, aligné sur les lignes de gauche. */
@Composable
private fun Ribbons(rows: List<Slot>, heights: List<Int>, alone: List<Slot>, state: TableState) {
    val lanes = remember(alone) { lanes(alone) }
    val spoken = alone.map { stringResource(R.string.table_alone_spoken, clock(it.start * MINUTE), clock(it.end * MINUTE), it.step.text) }.joinToString(". ")
    val tops = heights.runningFold(0f) { y, h -> y + h }
    // De l'heure à la hauteur : linéaire entre deux lignes.
    fun y(minute: Int): Float {
        val i = rows.indexOfLast { it.start <= minute }
        if (i < 0) return 0f
        val from = rows[i].start
        val to = rows.getOrNull(i + 1)?.start ?: maxOf(rows[i].end, (state.serveAt / MINUTE).toInt())
        return tops[i] + (tops[i + 1] - tops[i]) * ((minute - from).toFloat() / (to - from).coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    with(LocalDensity.current) {
        Box(Modifier.padding(start = 14.dp).width((lanes.values.max() * 32 + 24).dp).height(tops.last().toDp()).semantics { contentDescription = spoken }) {
            for (slot in alone) {
                val top = y(slot.start).toDp() + 8.dp
                Band(rememberStripes(state.dishes[slot.dish].recipe.ingredients), Modifier.offset((lanes.getValue(slot) * 32).dp, top).size(24.dp, (y(slot.end).toDp() - top).coerceAtLeast(24.dp)), mirror = false)
            }
        }
    }
}

/** Range les barres qui se chevauchent côte à côte. */
private fun lanes(slots: List<Slot>): Map<Slot, Int> {
    val free = mutableListOf<Int>() // fin de la dernière barre de chaque colonne
    return slots.sortedBy { it.start }.associateWith { slot ->
        val lane = free.indexOfFirst { it <= slot.start }.takeIf { it >= 0 } ?: free.size.also { free += 0 }
        free[lane] = slot.end
        lane
    }
}
