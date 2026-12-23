package com.gabrielifrim.popote.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.rememberMotionLevel
import kotlinx.coroutines.launch

private val LocalColors = staticCompositionLocalOf { Palettes.Day }
private val LocalType = staticCompositionLocalOf { PopoteType() }

object PopoteTheme {
    val colors: PopoteColors @Composable @ReadOnlyComposable get() = LocalColors.current
    val type: PopoteType @Composable @ReadOnlyComposable get() = LocalType.current
}

/** Thème de Popote, sans Material. [calm] : ambiance « Sobre ». */
@Composable
fun PopoteTheme(night: Boolean, calm: Boolean, content: @Composable () -> Unit) {
    val colors = if (night) Palettes.Night else Palettes.Day
    CompositionLocalProvider(
        LocalColors provides colors,
        LocalMotionLevel provides rememberMotionLevel(calm),
        LocalIndication provides PressIndication,
        LocalTextSelectionColors provides TextSelectionColors(colors.accent, colors.accent.copy(alpha = 0.3f)),
        content = content,
    )
}

/** Dans une zone aubergine : tout ce qui s'y pose prend les couleurs de la zone. */
@Composable
fun OnZone(content: @Composable () -> Unit) = CompositionLocalProvider(LocalColors provides PopoteTheme.colors.onZone(), content = content)

/** Retour de pression par défaut : un voile d'encre, sans ondulation (repris de Topo). */
private object PressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = javaClass.hashCode()
}

private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var pressed = false

    override fun onAttach() {
        coroutineScope.launch {
            var presses = 0
            source.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> presses++
                    is PressInteraction.Release, is PressInteraction.Cancel -> presses--
                }
                if ((presses > 0) != pressed) { pressed = presses > 0; invalidateDraw() }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (pressed) drawRect(currentValueOf(LocalColors).ink.copy(alpha = 0.08f))
    }
}
