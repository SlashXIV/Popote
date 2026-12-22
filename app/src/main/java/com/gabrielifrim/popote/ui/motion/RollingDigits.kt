package com.gabrielifrim.popote.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import com.gabrielifrim.popote.ui.component.PopoteText

/** Chiffres qui roulent : seul le caractère qui change bouge (repris de Dromos). Un seul nœud pour TalkBack. */
@Composable
fun RollingDigits(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Row(modifier.clipToBounds().clearAndSetSemantics { contentDescription = text }) {
        // Clé : rang depuis la droite, pour que « 9 » → « 10 » ne décale pas les unités.
        text.forEachIndexed { index, char -> key(text.length - index) { RollingChar(char, style, color) } }
    }
}

@Composable
private fun RollingChar(char: Char, style: TextStyle, color: Color) {
    val decorative = LocalMotionLevel.current.decorative
    val progress = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) } // à l'apparition, le chiffre est déjà là
    LaunchedEffect(char) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        if (!decorative) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(300, easing = Motion.Enter))
    }
    PopoteText(char.toString(), Modifier.graphicsLayer { translationY = -(1f - progress.value) * size.height * 0.35f; alpha = progress.value }, style, color, maxLines = 1)
}
