package com.gabrielifrim.popote.ui.cook

import android.Manifest
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.domain.CookingStep
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.QuantityFormat
import com.gabrielifrim.popote.domain.StepIngredient
import com.gabrielifrim.popote.domain.StepReader
import com.gabrielifrim.popote.timer.KitchenTimer
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.Field
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.Sheet
import com.gabrielifrim.popote.ui.component.StatusBarIcons
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.drawing.Look
import com.gabrielifrim.popote.ui.drawing.Looks
import com.gabrielifrim.popote.ui.drawing.Pot
import com.gabrielifrim.popote.ui.drawing.SELVEDGE
import com.gabrielifrim.popote.ui.drawing.Shape
import com.gabrielifrim.popote.ui.drawing.cloth
import com.gabrielifrim.popote.ui.drawing.falling
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CookState(val title: String, val steps: List<CookingStep>, val uncited: List<IngredientLine>) {
    /** Un ingrédient tombe dans la cocotte à la dernière étape qui l'utilise. */
    fun poured(step: Int): List<IngredientLine> = steps[step].ingredients.map { it.line }.filter { line -> steps.drop(step + 1).none { s -> s.ingredients.any { it.line === line || it.line == line } } }
}

class CookViewModel(private val app: PopoteApp, private val id: Long, private val servings: Int) : ViewModel() {
    val state = app.recipes.recipe(id).map { recipe -> recipe?.let { CookState(it.title, StepReader.read(it, servings), StepReader.uncited(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val timers = app.timers.timers

    fun start(label: String, seconds: Int, step: Int) = app.timers.start(label, seconds, id, servings, step)
    fun stop(timer: KitchenTimer) = app.timers.stop(timer.id)
    fun addMinute(timer: KitchenTimer) = app.timers.addMinute(timer.id)
}

private fun dose(line: IngredientLine): Pair<Look, Float> = Looks.of(line.name, line.aisle).let { it to if (it.shape == Shape.POWDER) .5f else .9f }

/** En cuisine : une étape à la fois, avec ses ingrédients et leurs quantités. Rien ne bouge pendant la lecture. */
@Composable
fun CookScreen(app: PopoteApp, id: Long, servings: Int, startStep: Int, onExit: () -> Unit, onServed: () -> Unit) {
    val model = viewModel { CookViewModel(app, id, servings) }
    val state = model.state.collectAsStateWithLifecycle().value ?: return
    if (state.steps.isEmpty()) return
    val timers by model.timers.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val decorative = LocalMotionLevel.current.decorative
    val scope = rememberCoroutineScope()
    KeepScreenOn()
    StatusBarIcons(light = PopoteTheme.colors.night)

    var step by rememberSaveable { mutableIntStateOf(startStep.coerceIn(0, state.steps.lastIndex)) }
    var custom by remember { mutableStateOf(false) }
    val pour = remember { Animatable(0f) }
    var pouring by remember { mutableStateOf<Job?>(null) }
    val bowls = remember { mutableStateMapOf<String, Offset>() }
    var potCenter by remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val current = state.steps[step]
    val falling = state.poured(step)
    // Pendant le versement, la cocotte montre déjà l'étape d'après : elle se remplit en fondu.
    val filled = if (pour.value > .45f) step + 1 else step
    val contents = (0 until filled).flatMap { state.poured(it) }.map(::dose)

    val start: (Int) -> Unit = { seconds ->
        haptics.confirm()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        model.start(state.title, seconds, step)
    }
    val next: () -> Unit = {
        val finish = { bowls.clear(); step = (step + 1).coerceAtMost(state.steps.lastIndex) }
        if (pouring?.isActive == true) { // un second appui coupe l'animation
            pouring?.cancel()
            scope.launch { pour.snapTo(0f); finish() }
        } else {
            haptics.tick()
            if (decorative && falling.isNotEmpty()) pouring = scope.launch { pour.animateTo(1f, tween(1_050, easing = LinearEasing)); finish(); pour.snapTo(0f) } else finish()
        }
    }

    Box(Modifier.fillMaxSize().background(PopoteTheme.colors.background).onGloballyPositioned { origin = it.boundsInRoot().topLeft }) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // Téléphone couché contre un pot : la cocotte et le titre à gauche, l'étape et ses quantités à droite, sur toute la hauteur.
            val wide = LocalWindowInfo.current.containerSize.let { it.width > it.height }
            if (!wide) Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                PopoteText(state.title, Modifier.weight(1f), PopoteTheme.type.strong, PopoteTheme.colors.mute, maxLines = 2)
                IconAction(Glyph.CLOSE, stringResource(R.string.cook_exit), onExit)
            }
            val pot = @Composable { place: Modifier ->
                Column(place, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                    Pot(contents, Modifier.width(190.dp).height(150.dp).onGloballyPositioned { potCenter = it.boundsInRoot().center })
                    if (wide) PopoteText(state.title, Modifier.width(190.dp), PopoteTheme.type.strong, PopoteTheme.colors.mute, align = TextAlign.Center, maxLines = 2)
                    PopoteText(stringResource(R.string.cook_progress, step + 1, state.steps.size), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, PopoteTheme.type.small, PopoteTheme.colors.mute)
                }
            }
            val details = @Composable {
                StepText(current, start)
                if (current.ingredients.isNotEmpty()) Ingredients(current.ingredients, falling, pour = { pour.value }, potCenter, bowls)
                if (step == 0 && state.uncited.isNotEmpty()) {
                    // Aucune étape ne les cite : on le dit dès le début, plutôt que de les découvrir à la fin.
                    PopoteText(stringResource(R.string.cook_uncited), style = PopoteTheme.type.strong, color = PopoteTheme.colors.mute)
                    Ingredients(state.uncited.map { StepIngredient(it, shared = false) }, emptyList(), pour = { 0f }, potCenter, bowls)
                }
                TextButton(stringResource(R.string.timer_other)) { custom = true }
            }
            if (wide) {
                Row(Modifier.weight(1f).padding(start = 20.dp, end = 8.dp, top = 4.dp), Arrangement.spacedBy(16.dp)) {
                    pot(Modifier.verticalScroll(rememberScrollState()))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) { details() }
                    IconAction(Glyph.CLOSE, stringResource(R.string.cook_exit), onExit)
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(14.dp)) {
                    pot(Modifier.fillMaxWidth())
                    details()
                }
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
                for (timer in timers.sortedBy { it.endsAt }) TimerRow(timer, { model.addMinute(timer) }, { model.stop(timer) })
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (step > 0) IconAction(Glyph.BACK, stringResource(R.string.cook_previous), { haptics.tick(); bowls.clear(); step-- }, Modifier.heightIn(min = 54.dp), PopoteTheme.colors.accent)
                    val last = step == state.steps.lastIndex
                    PopoteButton(stringResource(if (last) R.string.cook_serve else R.string.cook_next), { if (last) { haptics.confirm(); onServed() } else next() }, Modifier.weight(1f))
                }
            }
        }
        val piece = with(LocalDensity.current) { 11.dp.toPx() }
        val radius = with(LocalDensity.current) { 52.dp.toPx() }
        Canvas(Modifier.fillMaxSize()) {
            if (pour.value > 0f) for (line in falling) bowls[line.name]?.let { falling(dose(line).first, hover(it, potCenter, radius) - origin, potCenter - origin, radius, piece, (pour.value - .3f) / .5f) }
        }
    }
    if (custom) CustomTimer({ custom = false }, start)
}

/** Où un bol se tient pour verser : au bord de la cocotte, de son côté. */
private fun hover(bowl: Offset, pot: Offset, radius: Float) = Offset(pot.x + (bowl.x - pot.x).coerceIn(-radius * 1.3f, radius * 1.3f) * .8f, pot.y + radius * .75f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Ingredients(items: List<StepIngredient>, falling: List<IngredientLine>, pour: () -> Float, pot: Offset, bowls: MutableMap<String, Offset>) {
    val radius = with(LocalDensity.current) { 52.dp.toPx() }
    FlowRow(
        Modifier.fillMaxWidth().cloth(rememberStripes(items.map { it.line })).padding(vertical = 14.dp, horizontal = SELVEDGE),
        Arrangement.SpaceEvenly, Arrangement.spacedBy(12.dp),
    ) {
        for (item in items) {
            val line = item.line
            val pours = line in falling
            val label = QuantityFormat.label(line.quantity, line.unit)
            val quantity = if (item.shared && label.isNotEmpty()) stringResource(R.string.cook_in_all, label) else label
            val spoken = listOf(QuantityFormat.spokenLabel(line.quantity, line.unit), line.name).filter { it.isNotEmpty() }.joinToString(", ")
            Column(Modifier.width(98.dp).clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                Bowl(
                    line.name, line.aisle,
                    Modifier.onGloballyPositioned { if (pour() == 0f) bowls[line.name] = it.boundsInRoot().center }.graphicsLayer {
                        val t = if (pours) pour() else 0f
                        if (t <= 0f) return@graphicsLayer
                        val home = bowls[line.name] ?: return@graphicsLayer
                        // Aller en 0,35, verser, revenir après 0,75.
                        val away = Motion.Transition.transform((t / .35f).coerceIn(0f, 1f)) * (1f - Motion.Transition.transform(((t - .75f) / .25f).coerceIn(0f, 1f)))
                        val target = hover(home, pot, radius)
                        translationX = (target.x - home.x) * away
                        translationY = (target.y - home.y) * away
                        rotationX = 38f * away
                        scaleX = 1f - .18f * away; scaleY = scaleX
                    },
                    76.dp,
                ) { if (pours) 1f - ((pour() - .35f) / .35f).coerceIn(0f, 1f) else 1f }
                PopoteText(line.name, style = PopoteTheme.type.strong, align = TextAlign.Center)
                if (quantity.isNotEmpty()) PopoteText(quantity, style = PopoteTheme.type.figure, align = TextAlign.Center)
            }
        }
    }
}

/** Le texte de l'étape ; chaque durée se touche pour lancer son minuteur. */
@Composable
private fun StepText(step: CookingStep, start: (Int) -> Unit) {
    val colors = PopoteTheme.colors
    val style = TextLinkStyles(SpanStyle(color = colors.onHighlight, background = colors.highlight, fontWeight = FontWeight.SemiBold))
    val text = buildAnnotatedString {
        var from = 0
        for (duration in step.durations) {
            append(step.text.substring(from, duration.range.first))
            // Les espaces insécables font la marge du surlignage.
            withLink(LinkAnnotation.Clickable("minuteur", style) { start(duration.seconds) }) { append("\u00A0" + step.text.substring(duration.range).replace(' ', '\u00A0') + "\u00A0") }
            from = duration.range.last + 1
        }
        append(step.text.substring(from))
    }
    BasicText(text, style = PopoteTheme.type.step.copy(color = colors.ink))
    if (step.durations.isNotEmpty()) PopoteText(pluralStringResource(R.plurals.cook_touch_duration, step.durations.size), style = PopoteTheme.type.small, color = colors.mute)
}

/** L'heure courante, relue à chaque seconde tant que l'écran est visible. */
@Composable
fun rememberSecond(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000 - System.currentTimeMillis() % 1_000); now = System.currentTimeMillis() } }
    return now
}

/** Un minuteur : le bol se vide avec le temps ; fini, il déborde trois fois puis attend. */
@Composable
fun TimerRow(timer: KitchenTimer, onMinute: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val now = rememberSecond()
    val left = timer.remaining(now)
    val done = left == 0
    val level = LocalMotionLevel.current
    val overflow = remember { Animatable(1f) }
    LaunchedEffect(done) { if (done && level.decorative) repeat(3) { overflow.animateTo(1.22f, tween(240, easing = Motion.Release)); overflow.animateTo(1f, tween(360, easing = Motion.Enter)) } }
    Row(
        modifier.fillMaxWidth().background(if (done) colors.highlight else colors.surface).padding(start = 10.dp, end = 4.dp).heightIn(min = 60.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Bowl("Bouillon", "Épicerie", Modifier.graphicsLayer { scaleX = overflow.value; scaleY = overflow.value }, 48.dp) { if (done) 1.08f else .1f + .95f * left / timer.totalSeconds.coerceAtLeast(1) }
        val time = QuantityFormat.countdown(left)
        // Annoncé à la fin seulement : pas une fois par seconde.
        val doneText = stringResource(R.string.timer_done)
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { if (done) liveRegion = LiveRegionMode.Assertive }) {
            PopoteText(if (done) doneText else time, style = PopoteTheme.type.clock, color = if (done) colors.onHighlight else colors.ink)
            PopoteText(timer.label, style = PopoteTheme.type.small, color = if (done) colors.onHighlight else colors.mute, maxLines = 1)
        }
        IconAction(Glyph.PLUS, stringResource(R.string.timer_add_minute), onMinute, tint = if (done) colors.onHighlight else colors.ink)
        IconAction(Glyph.CLOSE, stringResource(R.string.timer_stop), onStop, tint = if (done) colors.onHighlight else colors.ink)
    }
}

@Composable
private fun TextButton(text: String, onClick: () -> Unit) = PopoteButton(text, onClick, Modifier.fillMaxWidth().padding(bottom = 8.dp), ButtonKind.SOFT)

@Composable
private fun CustomTimer(onDismiss: () -> Unit, start: (Int) -> Unit) {
    var minutes by remember { mutableStateOf("") }
    Sheet(stringResource(R.string.timer_other), onDismiss) { close ->
        val go = { minutes.toIntOrNull()?.takeIf { it > 0 }?.let { start(it * 60); close() } }
        Field(minutes, { v -> minutes = v.filter(Char::isDigit).take(3) }, stringResource(R.string.timer_minutes), Modifier.fillMaxWidth(), suffix = stringResource(R.string.unit_minutes),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { go() })
        PopoteButton(stringResource(R.string.timer_start), { go() }, Modifier.fillMaxWidth())
    }
}

/** L'écran reste allumé pendant la cuisson, et seulement là. */
@Composable
fun KeepScreenOn() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
