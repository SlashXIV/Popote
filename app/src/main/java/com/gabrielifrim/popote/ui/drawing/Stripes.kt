package com.gabrielifrim.popote.ui.drawing

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Une rayure du torchon d'une recette. Large pour ce qui se coupe ou se compte, fine pour une poudre ou un liquide : elle ne
 * dit pas la quantité, et le nom du plat est toujours écrit à côté. [edge] : le liseré d'une teinte qui se perdrait sur le lin.
 */
@Immutable
data class Stripe(val color: Color, val wide: Boolean, val edge: Color? = null)

/** Les rayures d'une recette : une par ingrédient, dans l'ordre. La même recette a toujours les mêmes. */
fun stripesOf(ingredients: List<IngredientLine>): List<Stripe> = ingredients.map { Looks.of(it.name, it.aisle) }.distinctBy { it.seed }.map(::stripeOf)

internal fun stripeOf(look: Look): Stripe {
    val color = if (look.color.isPale() && !look.skin.isPale()) look.skin else look.color // l'oignon a la couleur de sa peau
    return Stripe(color, look.shape != Shape.POWDER && look.shape != Shape.LIQUID, if (color.isPale()) color.shaded(.42f) else null)
}

private fun Color.isPale() = luminance() > .62f

/** Une rayure à sa place : de [start] à [start] + [width], en part de la bande. */
internal class Span(val stripe: Stripe, val start: Float, val width: Float)

/** Répartit les rayures sur toute la bande. [mirror] : la suite puis son reflet, comme sur un vrai torchon. */
internal fun spans(stripes: List<Stripe>, mirror: Boolean): List<Span> {
    val all = if (mirror) stripes + stripes.dropLast(1).asReversed() else stripes
    fun weight(stripe: Stripe) = if (stripe.wide) WIDE else 1f
    val unit = 1f / (GAP + all.fold(0f) { sum, stripe -> sum + weight(stripe) + GAP })
    var at = GAP * unit
    return all.map { stripe -> Span(stripe, at, weight(stripe) * unit).also { at += it.width + GAP * unit } }
}

private const val WIDE = 3.2f
private const val GAP = .7f

/** L'armure : des fils croisés, à peine visibles. Un carreau de deux points, répété par la carte graphique. */
private class Weave(density: Density, dark: Float) {
    val brush: ShaderBrush

    init {
        val side = with(density) { 2.dp.toPx() }.roundToInt().coerceAtLeast(3)
        val tile = ImageBitmap(side, side)
        val thread = side / 3f
        Canvas(tile).run {
            drawRect(0f, 0f, side.toFloat(), thread, Paint().apply { color = INK_SHADOW.copy(alpha = dark) })
            drawRect(0f, 0f, thread, side.toFloat(), Paint().apply { color = Color(0x1FFFFAEB) })
        }
        brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    }
}

/** Remplit la zone de dessin d'une bande tissée. */
private fun DrawScope.band(stripes: List<Span>, linen: Color, weave: Weave) {
    drawRect(linen)
    for (span in stripes) {
        val x = span.start * size.width
        val width = span.width * size.width
        fun fill(color: Color, inset: Float) = drawRect(color, Offset(x + inset, 0f), Size(width - 2 * inset, size.height))
        fill(span.stripe.edge ?: span.stripe.color, 0f)
        if (span.stripe.edge != null) fill(span.stripe.color, min(1.5.dp.toPx(), width * .3f))
    }
    drawRect(weave.brush)
}

@Composable
fun rememberStripes(ingredients: List<IngredientLine>): List<Stripe> = remember(ingredients) { stripesOf(ingredients) }

/** La bande d'une recette. Décorative. [mirror] à faux pour un ruban étroit, qui n'a pas la place du reflet. */
@Composable
fun Band(stripes: List<Stripe>, modifier: Modifier = Modifier, mirror: Boolean = true) {
    val linen = PopoteTheme.colors.linen
    val density = LocalDensity.current
    val weave = remember(density) { Weave(density, .10f) }
    val spans = remember(stripes, mirror) { spans(stripes, mirror) }
    Spacer(modifier.drawBehind { band(spans, linen, weave) })
}

/** L'ourlet : la bande sur toute la largeur. */
@Composable
fun Hem(stripes: List<Stripe>, height: Dp, modifier: Modifier = Modifier) = Band(stripes, modifier.fillMaxWidth().height(height))

/** L'ourlet neutre des écrans sans recette : un fil safran entre deux fils de lin. */
@Composable
fun PlainHem(modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    Spacer(modifier.fillMaxWidth().height(9.dp).drawBehind { drawRect(colors.onZone); drawRect(colors.highlight, Offset(0f, size.height / 3), Size(size.width, size.height / 3)) })
}

/** Le torchon sous les bols : du lin nu au milieu, les rayures de la recette le long des deux lisières. */
@Composable
fun Modifier.cloth(stripes: List<Stripe>): Modifier {
    val colors = PopoteTheme.colors
    val density = LocalDensity.current
    val weave = remember(density, colors.night) { Weave(density, if (colors.night) .10f else .035f) }
    return drawBehind {
        drawRect(colors.cloth)
        var x = 7.dp.toPx()
        for (stripe in stripes) {
            val width = if (stripe.wide) 4.dp.toPx() else 1.5.dp.toPx()
            if (x + width > SELVEDGE.toPx()) break // les bols commencent là
            for (left in floatArrayOf(x, size.width - x - width)) {
                drawRect(stripe.edge ?: stripe.color, Offset(left, 0f), Size(width, size.height))
                if (stripe.edge != null && stripe.wide) drawRect(stripe.color, Offset(left + .8.dp.toPx(), 0f), Size(width - 1.6.dp.toPx(), size.height))
            }
            x += width + 1.8.dp.toPx()
        }
        drawRect(weave.brush)
    }
}

/** Largeur d'une lisière : ce qui se pose sur le torchon garde cette marge. */
val SELVEDGE = 38.dp
