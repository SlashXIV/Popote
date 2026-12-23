package com.gabrielifrim.popote.ui.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.theme.PopoteShapes
import com.gabrielifrim.popote.ui.theme.PopoteTheme

/**
 * Champ de saisie : le libellé est dans son nœud d'accessibilité, l'erreur dit quoi corriger. [underlined] : une ligne au lieu du
 * cadre, pour ce qui s'écrit directement en affiche.
 */
@Composable
fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String?,
    modifier: Modifier = Modifier,
    hint: String = "",
    error: String? = null,
    suffix: String? = null,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    singleLine: Boolean = minLines == 1,
    align: TextAlign = TextAlign.Unspecified,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    look: VisualTransformation = VisualTransformation.None,
    style: TextStyle = PopoteTheme.type.body,
    underlined: Boolean = false,
) {
    val colors = PopoteTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val edge = if (error != null) colors.danger else if (focused) colors.accent else colors.edge
    val stroke = if (focused || error != null) 2.5.dp else 1.5.dp
    val frame = if (underlined) Modifier.drawBehind { drawRect(edge, Offset(0f, size.height - stroke.toPx()), size.copy(height = stroke.toPx())) }.padding(bottom = 10.dp)
    else Modifier.heightIn(min = 52.dp).background(colors.surface, PopoteShapes.Soft).border(stroke, edge, PopoteShapes.Soft).padding(horizontal = 14.dp, vertical = 12.dp)
    Column(modifier, Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value, onValueChange, if (error != null) Modifier.semantics { error(error) } else Modifier,
            textStyle = style.copy(color = colors.ink, textAlign = align), singleLine = singleLine, minLines = minLines, maxLines = if (singleLine) 1 else maxLines,
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, interactionSource = interaction, cursorBrush = SolidColor(colors.accent), visualTransformation = look,
            decorationBox = { inner ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (label != null) PopoteText(label, style = PopoteTheme.type.small, color = if (error != null) colors.danger else colors.mute)
                    Row(Modifier.fillMaxWidth().then(frame), Arrangement.spacedBy(8.dp), if (singleLine) Alignment.CenterVertically else Alignment.Top) {
                        Box(Modifier.weight(1f)) { if (value.isEmpty() && hint.isNotEmpty()) PopoteText(hint, Modifier.fillMaxWidth(), style, if (underlined) colors.edge else colors.mute, align); inner() }
                        if (suffix != null) PopoteText(suffix, color = colors.mute)
                    }
                }
            },
        )
        // Hors du champ : TalkBack la dit une fois, pas à chaque lettre.
        if (error != null) PopoteText(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, PopoteTheme.type.strong, colors.danger)
    }
}

/** Choix unique entre quelques options : côte à côte, ou l'une sous l'autre en grande police. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val haptics = rememberHaptics()
    val frame = modifier.fillMaxWidth().border(1.5.dp, colors.edge, PopoteShapes.Soft).padding(3.dp).selectableGroup()
    val item = @Composable { i: Int, place: Modifier ->
        val on = i == selected
        Box(
            place.heightIn(min = 48.dp).clip(PopoteShapes.SoftInner).background(if (on) colors.zone else colors.background)
                .selectable(on, role = Role.RadioButton) { haptics.tick(); onSelect(i) }.padding(horizontal = 6.dp),
            Alignment.Center,
        ) { PopoteText(options[i], style = PopoteTheme.type.strong, color = if (on) colors.onZone else colors.ink, align = TextAlign.Center) }
    }
    if (LocalDensity.current.fontScale > 1.4f) Column(frame) { for (i in options.indices) item(i, Modifier.fillMaxWidth()) }
    else Row(frame) { for (i in options.indices) item(i, Modifier.weight(1f)) }
}

/** Réglage allumé ou éteint : toute la ligne se touche. */
@Composable
fun SwitchRow(title: String, help: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val haptics = rememberHaptics()
    val knob by animateDpAsState(if (checked) 22.dp else 0.dp, label = "interrupteur")
    Row(modifier.fillMaxWidth().drawBehind { drawRect(colors.line, size = size.copy(height = 1.dp.toPx())) }.padding(top = 1.dp).heightIn(min = 60.dp).toggleable(checked, role = Role.Switch) { haptics.tick(); onChange(it) }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            PopoteText(title, style = PopoteTheme.type.strong)
            PopoteText(help, style = PopoteTheme.type.small, color = colors.mute)
        }
        Box(Modifier.size(54.dp, 32.dp).background(if (checked) colors.accent else colors.surface, CircleShape).border(2.dp, if (checked) colors.accent else colors.edge, CircleShape).padding(5.dp)) {
            Box(Modifier.offset { IntOffset(knob.roundToPx(), 0) }.size(22.dp).background(if (checked) colors.onAccent else colors.edge, CircleShape))
        }
    }
}

/** Une ligne qui mène ailleurs ou lance une action. */
@Composable
fun ActionRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, help: String? = null) {
    val line = PopoteTheme.colors.line
    Row(modifier.fillMaxWidth().drawBehind { drawRect(line, size = size.copy(height = 1.dp.toPx())) }.heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            PopoteText(title, style = PopoteTheme.type.strong)
            if (help != null) PopoteText(help, style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
        }
        Icon(Glyph.FORWARD, tint = PopoteTheme.colors.mute, size = 20.dp)
    }
}
