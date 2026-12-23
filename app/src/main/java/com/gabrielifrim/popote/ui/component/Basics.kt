package com.gabrielifrim.popote.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.ui.motion.pressScale
import com.gabrielifrim.popote.ui.theme.OnZone
import com.gabrielifrim.popote.ui.theme.PopoteShapes
import com.gabrielifrim.popote.ui.theme.PopoteTheme

@Composable
fun PopoteText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = PopoteTheme.type.body,
    color: Color = PopoteTheme.colors.ink,
    align: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) = BasicText(text, modifier, style.merge(color = color, textAlign = align), maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/** Icônes au trait, sur une grille de 24 (tracés de la 1.x). */
enum class Glyph(internal val path: String) {
    BACK("M15 5 L8 12 L15 19"),
    FORWARD("M9 5 L16 12 L9 19"),
    PLUS("M12 5 L12 19 M5 12 L19 12"),
    MINUS("M5 12 L19 12"),
    CLOSE("M6 6 L18 18 M18 6 L6 18"),
    CHECK("M5 12.5 L9.5 17 L19 7.5"),
    STAR("M12 3.5 L14.6 8.9 L20.5 9.7 L16.2 13.8 L17.2 19.6 L12 16.8 L6.8 19.6 L7.8 13.8 L3.5 9.7 L9.4 8.9 Z"),
    SHARE("M12 15 L12 4 M8 8 L12 4 L16 8 M5 13 L5 18 C5 19.1 5.9 20 7 20 L17 20 C18.1 20 19 19.1 19 18 L19 13"),
    EDIT("M4 20 L8 20 L19 9 L15 5 L4 16 Z M13.5 6.5 L17.5 10.5"),
    SEARCH("M17.5 11 A6.5 6.5 0 1 1 4.5 11 A6.5 6.5 0 1 1 17.5 11 Z M16 16 L20 20"),
    TRASH("M5 7 L19 7 M10 7 L10 4.5 L14 4.5 L14 7 M7 7 L8 20 L16 20 L17 7"),
    UP("M6 15 L12 9 L18 15"),
    DOWN("M6 9 L12 15 L18 9"),
    MORE("M12 5.5 L12.01 5.5 M12 12 L12.01 12 M12 18.5 L12.01 18.5"),
    SORT("M5 7 L19 7 M5 12 L15 12 M5 17 L11 17"),
    GEAR("M15 12 A3 3 0 1 1 9 12 A3 3 0 1 1 15 12 Z M12 3 L12 5.5 M12 18.5 L12 21 M3 12 L5.5 12 M18.5 12 L21 12 M5.6 5.6 L7.4 7.4 M16.6 16.6 L18.4 18.4 M5.6 18.4 L7.4 16.6 M16.6 7.4 L18.4 5.6"),
    RECIPES("M18.5 13 A7.5 7.5 0 1 1 3.5 13 A7.5 7.5 0 1 1 18.5 13 Z M17 7 L21 3 M13 13 A2 2 0 1 1 9 13 A2 2 0 1 1 13 13 Z"),
    WEEK("M7 4.5 L17 4.5 A4 4 0 0 1 21 8.5 L21 16.5 A4 4 0 0 1 17 20.5 L7 20.5 A4 4 0 0 1 3 16.5 L3 8.5 A4 4 0 0 1 7 4.5 Z M3 9.5 L21 9.5 M8 14.5 L8.01 14.5 M12 14.5 L12.01 14.5 M16 14.5 L16.01 14.5"),
    BASKET("M4 9 L20 9 L18.4 18.2 C18.2 19.2 17.4 20 16.4 20 L7.6 20 C6.6 20 5.8 19.2 5.6 18.2 Z M8.5 9 L12 4 L15.5 9"),
}

@Composable
fun Icon(glyph: Glyph, modifier: Modifier = Modifier, tint: Color = PopoteTheme.colors.ink, size: Dp = 24.dp, filled: Boolean = false) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            if (filled) drawPath(path, tint, style = Fill)
            drawPath(path, tint, style = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Action en icône seule, cible de 48 dp. [onPhoto] : pastille lisible par-dessus une photo. */
@Composable
fun IconAction(
    glyph: Glyph,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PopoteTheme.colors.ink,
    filled: Boolean = false,
    onPhoto: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val base = modifier.size(48.dp).pressScale(interaction)
    Box(
        (if (onPhoto) base.padding(2.dp).shadow(4.dp, CircleShape).background(PopoteTheme.colors.surface, CircleShape) else base)
            .clip(CircleShape)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(glyph, tint = tint, filled = filled) }
}

enum class ButtonKind { MAIN, SOFT }

@Composable
fun PopoteButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: ButtonKind = ButtonKind.MAIN) {
    val colors = PopoteTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val main = kind == ButtonKind.MAIN
    Box(
        modifier
            .pressScale(interaction)
            .defaultMinSize(minHeight = if (main) 58.dp else 52.dp)
            .clip(PopoteShapes.Soft)
            .background(if (main) colors.highlight else colors.accentSoft)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        PopoteText(text, style = if (main) PopoteTheme.type.action else PopoteTheme.type.name, color = if (main) colors.onHighlight else colors.ink, align = TextAlign.Center)
    }
}

/** Une action discrète, écrite dans le fil de la page : elle ne dispute pas l'écran à l'action principale. */
@Composable
fun LinkAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Box(modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), Alignment.CenterStart) { PopoteText(text, style = PopoteTheme.type.strong, color = PopoteTheme.colors.accent) }

/** Un chiffre n'a pas de jambage : sa boîte s'arrête à la ligne de base, et ce qui suit se lit juste dessous. */
fun Modifier.toBaseline() = layout { measurable, constraints ->
    val text = measurable.measure(constraints)
    layout(text.width, text[LastBaseline]) { text.place(0, 0) }
}

/** Un tissu va de bord à bord, malgré la marge de 20 dp de la page qui le porte. */
fun Modifier.bleed() = layout { measurable, constraints ->
    val margin = 20.dp.roundToPx()
    val cloth = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + 2 * margin, maxWidth = constraints.maxWidth + 2 * margin))
    layout(constraints.maxWidth, cloth.height) { cloth.place(-margin, 0) }
}

/** Une puce qu'on allume ou qu'on éteint : pleine quand elle est allumée. La cible fait 48 dp, le dessin 44. */
@Composable
fun Chip(text: String, selected: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val shape = PopoteShapes.Soft
    Box(modifier.heightIn(min = 48.dp).toggleable(selected, remember { MutableInteractionSource() }, null, role = Role.Checkbox, onValueChange = onToggle), contentAlignment = Alignment.Center) {
        Box(
            Modifier.heightIn(min = 44.dp).clip(shape).background(if (selected) colors.accent else colors.surface).border(1.5.dp, if (selected) colors.accent else colors.edge, shape)
                .padding(horizontal = 15.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) { PopoteText(text, style = PopoteTheme.type.strong, color = if (selected) colors.onAccent else colors.ink) }
    }
}

/**
 * En-tête d'écran, sur la zone aubergine qui passe sous l'heure et la batterie : le titre, ce qu'il précise dessous, jamais
 * au-dessus. [below] : ce qui se lit avec lui (les fils des courses, l'heure du repas).
 */
@Composable
fun ZoneHeader(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    below: @Composable ColumnScope.() -> Unit = {},
) = OnZone {
    StatusBarIcons(light = true)
    Column(modifier.fillMaxWidth().background(PopoteTheme.colors.background).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).padding(bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = if (onBack == null) 20.dp else 4.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconAction(Glyph.BACK, stringResource(R.string.action_back), onBack)
            PopoteText(title, Modifier.weight(1f).semantics { heading() }, if (onBack == null) PopoteTheme.type.poster else PopoteTheme.type.page)
            Row(content = actions)
        }
        if (detail != null) PopoteText(detail, Modifier.padding(horizontal = 20.dp), PopoteTheme.type.data, PopoteTheme.colors.mute)
        below()
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val colors = PopoteTheme.colors
    val shape = PopoteShapes.Soft
    BasicTextField(
        value, onValueChange, modifier,
        textStyle = PopoteTheme.type.body.copy(color = colors.ink), singleLine = true, cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search), keyboardActions = KeyboardActions { onDone() },
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).background(colors.surface, shape).border(1.5.dp, colors.edge, shape).padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Glyph.SEARCH, tint = colors.mute, size = 20.dp)
                // Le conseil est dans le nœud du champ : TalkBack l'annonce avec la saisie.
                Box(Modifier.weight(1f)) { if (value.isEmpty()) PopoteText(hint, color = colors.mute); inner() }
            }
        },
    )
}
