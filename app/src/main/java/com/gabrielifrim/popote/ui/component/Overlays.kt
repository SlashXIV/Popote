package com.gabrielifrim.popote.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.theme.PopoteShapes
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Feuille montante, sans Material (reprise de Topo) : glisser, retour arrière ou toucher le voile la ferment. */
@Composable
fun Sheet(title: String, onDismiss: () -> Unit, actions: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val colors = PopoteTheme.colors
    val animates = LocalMotionLevel.current.animates
    val scope = rememberCoroutineScope()
    val screen = LocalWindowInfo.current.containerSize.height.toFloat()
    val offset = remember { Animatable(if (animates) screen else 0f) }
    val height = remember { floatArrayOf(screen) }
    LaunchedEffect(Unit) { offset.animateTo(0f, tween(if (animates) Motion.ENTER_MS else 0, easing = Motion.Enter)) }
    val close: () -> Unit = {
        scope.launch {
            if (animates) offset.animateTo(height[0], tween(280, easing = Motion.Transition))
            onDismiss()
        }
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) } // le voile ci-dessous suit la feuille, celui de la fenêtre non
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = 1f - (offset.value / height[0]).coerceIn(0f, 1f) }.background(colors.scrim)
                    .clickable(remember { MutableInteractionSource() }, null, onClick = close),
            )
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .heightIn(max = with(LocalDensity.current) { (screen * 0.9f).toDp() })
                    .onSizeChanged { height[0] = it.height.toFloat().coerceAtLeast(1f) }
                    .offset { IntOffset(0, offset.value.roundToInt()) }
                    .background(colors.surface, PopoteShapes.Sheet)
                    .semantics { paneTitle = title; dismiss { close(); true } }
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .draggable(
                        rememberDraggableState { delta -> scope.launch { offset.snapTo((offset.value + delta).coerceAtLeast(0f)) } }, Orientation.Vertical,
                        onDragStopped = { velocity ->
                            if (offset.value > height[0] * 0.3f || velocity > 1_500f) close() else offset.animateTo(0f, tween(280, easing = Motion.Release))
                        },
                    ),
            ) {
                Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), Alignment.Center) { Spacer(Modifier.width(44.dp).height(5.dp).background(colors.edge, CircleShape)) }
                PopoteText(title, Modifier.padding(horizontal = 20.dp, vertical = 8.dp).semantics { heading() }, PopoteTheme.type.title)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp), Arrangement.spacedBy(12.dp)) { content(close) }
                if (actions != null) Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 18.dp), Arrangement.spacedBy(8.dp)) { actions(close) }
            }
        }
    }
}

/** Un message bref en bas d'écran, avec de quoi annuler. Le dernier remplace le précédent. */
@Stable
class Messages(private val scope: kotlinx.coroutines.CoroutineScope) {
    internal class Message(val text: String, val action: String?, val onAction: () -> Unit)

    internal var current by mutableStateOf<Message?>(null)
    private var job: Job? = null

    /** Hauteur des boutons et des onglets de l'écran affiché : le message se pose au-dessus, jamais dessus. */
    internal var floor by mutableIntStateOf(0)

    fun show(text: String, action: String? = null, onAction: () -> Unit = {}) {
        job?.cancel()
        current = Message(text, action, onAction)
        // TalkBack et les gestes lents ont le temps d'annuler.
        job = scope.launch { delay(if (action == null) 4_000 else 8_000); current = null }
    }

    internal fun act() { current?.onAction?.invoke(); job?.cancel(); current = null }
}

val LocalMessages = staticCompositionLocalOf<Messages> { error("Messages absent") }

/** Le bas de l'écran, que les messages ne doivent pas couvrir. */
@Composable
fun Modifier.messageFloor(): Modifier { val messages = LocalMessages.current; return onSizeChanged { messages.floor = it.height } }

@Composable
fun MessageHost(messages: Messages, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val animates = LocalMotionLevel.current.animates
    val last = remember { mutableStateOf<Messages.Message?>(null) }
    messages.current?.let { last.value = it } // le texte reste pendant la sortie
    AnimatedVisibility(
        messages.current != null, modifier.offset { IntOffset(0, -messages.floor) }.fillMaxWidth().padding(14.dp),
        enter = if (animates) slideInVertically(tween(Motion.ENTER_MS, easing = Motion.Enter)) { it } + fadeIn() else fadeIn(tween(0)),
        exit = if (animates) slideOutVertically(tween(Motion.CALM_MS, easing = Motion.Transition)) { it } + fadeOut() else fadeOut(tween(0)),
    ) {
        val message = last.value ?: return@AnimatedVisibility
        Row(Modifier.fillMaxWidth().clip(PopoteShapes.Soft).background(colors.ink).padding(start = 18.dp, end = 6.dp).heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
            PopoteText(message.text, Modifier.weight(1f).padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, PopoteTheme.type.strong, colors.background)
            if (message.action != null) {
                Box(Modifier.heightIn(min = 48.dp).clip(PopoteShapes.SoftInner).clickable(role = Role.Button) { messages.act() }.padding(horizontal = 14.dp), Alignment.Center) {
                    PopoteText(message.action, style = PopoteTheme.type.name, color = if (colors.night) colors.zone else colors.highlight)
                }
            }
        }
    }
}
