package com.gabrielifrim.popote.ui.drawing

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal const val TAU = (2 * PI).toFloat()
internal val INK_SHADOW = Color(0xFF2A1016)
private val LIGHT = Color(0xFFFFFDF6)

/** Hasard reproductible : la même graine donne toujours le même dessin (mêmes tirages que la planche validée). */
internal class Seeded(seed: String) {
    private var a = seedOf(seed)
    fun next(): Float {
        a += 0x6D2B79F5
        var t = (a xor (a ushr 15)) * (1 or a)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296f
    }
}

internal fun seedOf(text: String): Int = text.codePoints().toArray().fold(0x811C9DC5.toInt()) { h, c -> (h xor c) * 16777619 }

/** Mélange en sRGB, comme la planche (`lerp` de Compose passe par OKLab et change les teintes). */
internal fun mix(a: Color, b: Color, t: Float) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t)
internal fun Color.lit(t: Float) = mix(this, LIGHT, t)
internal fun Color.shaded(t: Float) = mix(this, INK_SHADOW, t)

internal fun DrawScope.disc(color: Color, x: Float, y: Float, r: Float) = drawCircle(color, max(0f, r), Offset(x, y))
internal fun DrawScope.ring(color: Color, x: Float, y: Float, r: Float, width: Float) = drawCircle(color, max(0f, r), Offset(x, y), style = Stroke(width))
internal fun DrawScope.box(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float = 0f) = drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))

/** Ellipse de centre (x, y), inclinée de [angle] radians. */
internal fun DrawScope.oval(color: Color, x: Float, y: Float, rx: Float, ry: Float, angle: Float = 0f) =
    withTransform({ rotate(angle * 360f / TAU, Offset(x, y)) }) { drawOval(color, Offset(x - rx, y - ry), Size(2 * rx, 2 * ry)) }

private inline fun path(build: Path.() -> Unit) = Path().apply(build)

internal fun DrawScope.piece(look: Look, x: Float, y: Float, size: Float, angle: Float) =
    withTransform({ translate(x, y); rotate(angle * 360f / TAU, Offset.Zero) }) { shape(look, size) }

/** Un morceau centré à l'origine, de demi-taille [s] : une base, un côté à l'ombre, une arête claire. */
private fun DrawScope.shape(look: Look, s: Float) {
    val c = look.color
    val skin = look.skin
    when (look.shape) {
        Shape.POWDER, Shape.LIQUID -> disc(c, 0f, 0f, s)
        Shape.BALL -> {
            disc(c.shaded(.18f), 0f, 0f, s); disc(c, -s * .1f, -s * .12f, s * .86f)
            if (skin != c) disc(c.shaded(.55f), s * .1f, s * .05f, s * .26f)
            disc(c.lit(.55f), -s * .34f, -s * .38f, s * .2f)
        }
        Shape.GRAIN -> { oval(c.shaded(.16f), 0f, 0f, s, s * look.flat); oval(c, -s * .06f, -s * .08f, s * .88f, s * look.flat * .8f) }
        Shape.LEAF -> {
            drawPath(path { moveTo(-s, 0f); cubicTo(-s * .5f, -s * .8f, s * .5f, -s * .7f, s, 0f); cubicTo(s * .5f, s * .7f, -s * .5f, s * .8f, -s, 0f) }, c)
            drawPath(path { moveTo(-s, 0f); cubicTo(-s * .5f, s * .8f, s * .5f, s * .7f, s, 0f); close() }, c.shaded(.2f))
            drawLine(c.lit(.35f), Offset(-s * .95f, 0f), Offset(s * .8f, 0f), max(.5f, s * .06f))
        }
        Shape.SPRIG -> {
            drawPath(path { moveTo(-s, s * .1f); quadraticTo(0f, -s * .18f, s, 0f) }, c.shaded(.15f), style = Stroke(max(.6f, s * .07f)))
            for (i in -4..4) for (k in intArrayOf(-1, 1)) {
                withTransform({ translate(i * s * .21f, -s * .06f + kotlin.math.abs(i) * s * .02f); rotate(k * 60f, Offset.Zero) }) {
                    oval(if (k > 0) c.shaded(.12f) else c, s * .15f, 0f, s * .16f, s * .055f)
                }
            }
        }
        Shape.SLICE -> {
            disc(skin, 0f, 0f, s); disc(c, 0f, 0f, s * .86f); disc(mix(c, skin, .16f), 0f, 0f, s * .46f)
            for (i in 0 until 6) { val a = i / 6f * TAU; oval(c.lit(.55f), cos(a) * s * .5f, sin(a) * s * .5f, s * .1f, s * .05f, a) }
        }
        Shape.CUBE -> { box(c.shaded(.22f), -s, -s, 2 * s, 2 * s, s * .3f); box(c, -s, -s, s * 1.74f, s * 1.74f, s * .26f); box(skin, -s, -s, s * 1.74f, s * .34f, s * .16f) }
        Shape.TOMATO -> {
            disc(c.shaded(.22f), 0f, 0f, s); disc(c, -s * .07f, -s * .09f, s * .9f); oval(c.lit(.6f), -s * .42f, -s * .44f, s * .2f, s * .11f, -.8f)
            val leaf = path { moveTo(0f, -s * .07f); quadraticTo(s * .3f, -s * .1f, s * .44f, 0f); quadraticTo(s * .3f, s * .08f, 0f, s * .07f) }
            for (i in 0 until 5) withTransform({ rotate(i * 72f, Offset.Zero) }) { drawPath(leaf, Color(0xFF4C7F2E)) }
            disc(Color(0xFF35601F), 0f, 0f, s * .1f)
        }
        Shape.STRIP -> {
            fun arc(color: Color, x: Float, y: Float, from: Float, to: Float, w: Float) =
                drawArc(color, from * 360f / TAU, (to - from) * 360f / TAU, false, Offset(x - s * .95f, y - s * .95f), Size(s * 1.9f, s * 1.9f), style = Stroke(w, cap = StrokeCap.Round))
            arc(c.shaded(.22f), 0f, s * .5f, -2.5f, -.64f, s * .3f); arc(c, 0f, s * .5f, -2.5f, -.64f, s * .2f); arc(c.lit(.5f), -s * .03f, s * .46f, -2.2f, -1.5f, s * .05f)
        }
        Shape.RING -> for (r in floatArrayOf(1f, .72f, .44f)) { ring(skin, 0f, 0f, s * r, s * .2f); ring(c, 0f, 0f, s * r - s * .035f, s * .13f) }
        Shape.CLOVE -> {
            fun clove(k: Float) = path { moveTo(-s, 0f); cubicTo(-s * .5f, -s * .75f * k, s * .55f, -s * .8f * k, s * .92f, 0f); cubicTo(s * .55f, s * .62f * k, -s * .4f, s * .5f * k, -s, 0f) }
            drawPath(clove(1f), c.shaded(.2f)); withTransform({ translate(-s * .02f, -s * .07f) }) { drawPath(clove(.86f), c) }
            drawPath(path { moveTo(-s * .8f, -s * .04f); quadraticTo(0f, -s * .3f, s * .7f, -s * .05f) }, Color(0xFFD9B9C4), style = Stroke(s * .06f))
        }
        Shape.MUSHROOM -> {
            box(c.lit(.45f), -s * .24f, -s * .1f, s * .48f, s * .95f, s * .16f)
            drawRoundRect(c.shaded(.22f), Offset(-s * .24f, -s * .1f), Size(s * .48f, s * .95f), CornerRadius(s * .16f), Stroke(s * .07f))
            val cap = path { moveTo(-s, s * .12f); cubicTo(-s, -s * 1.08f, s, -s * 1.08f, s, s * .12f); quadraticTo(0f, s * .42f, -s, s * .12f) }
            drawPath(cap, c.lit(.3f)); drawPath(cap, Color(0xFFA98662), style = Stroke(s * .1f))
            drawPath(path { moveTo(-s * .66f, s * .1f); quadraticTo(0f, -s * .2f, s * .66f, s * .1f) }, Color(0xFF8A6A4C), style = Stroke(s * .1f))
        }
        Shape.WEDGE -> {
            fun half(r: Float, from: Float) = path { arcTo(Rect(-r, -s * .3f - r, r, -s * .3f + r), from * 360f / TAU, (PI.toFloat() - 2 * from) * 360f / TAU, true); close() }
            drawPath(half(s, .12f), skin); drawPath(half(s * .88f, .1f), c)
            drawArc(c.shaded(.16f), 0f, 180f, true, Offset(-s * .26f, -s * .25f), Size(s * .52f, s * .3f)); oval(Color(0xFF5A3221), -s * .08f, -s * .06f, s * .07f, s * .035f, .6f)
        }
        Shape.CITRUS -> {
            disc(c.shaded(.12f), 0f, 0f, s); disc(c, -s * .03f, -s * .04f, s * .93f); disc(Color(0xFFFFF8DF), 0f, 0f, s * .82f)
            val segment = path { moveTo(s * .1f, 0f); lineTo(s * .7f, -s * .2f); quadraticTo(s * .8f, 0f, s * .7f, s * .2f); close() }
            for (i in 0 until 9) withTransform({ rotate(i * 40f, Offset.Zero) }) { drawPath(segment, mix(c, Color(0xFFFFF3A8), .35f)) }
        }
        Shape.STICK -> {
            fun stick(d: Float) = path { moveTo(-s, d); quadraticTo(0f, s * .16f + d, s, d) }
            fun line(color: Color, w: Float, d: Float) = drawPath(stick(d), color, style = Stroke(s * w, cap = StrokeCap.Round))
            line(c.shaded(.24f), .24f, 0f); line(c, .16f, -s * .03f); line(c.lit(.4f), .04f, -s * .07f)
        }
        Shape.EGG -> { oval(c.shaded(.2f), 0f, 0f, s, s * .76f); oval(c, -s * .05f, -s * .06f, s * .93f, s * .707f); oval(c.lit(.5f), -s * .28f, -s * .26f, s * .42f, s * .32f) }
        Shape.BLOCK -> {
            box(c.shaded(.2f), -s, -s * .62f, s * 2, s * 1.3f, s * .12f); box(c, -s, -s * .66f, s * 1.9f, s * 1.16f, s * .1f)
            box(c.lit(.5f), -s * .9f, -s * .58f, s * 1.7f, s * .1f); for (x in floatArrayOf(-.4f, .2f)) box(c.shaded(.14f), x * s, -s * .62f, s * .035f, s * 1.08f)
        }
        Shape.SHAVING -> {
            drawPath(path { moveTo(-s, s * .2f); lineTo(-s * .4f, -s * .55f); lineTo(s * .7f, -s * .4f); lineTo(s, s * .15f); lineTo(s * .1f, s * .5f); close() }, c.shaded(.18f))
            drawPath(path { moveTo(-s * .95f, s * .1f); lineTo(-s * .4f, -s * .55f); lineTo(s * .7f, -s * .4f); lineTo(s * .86f, s * .02f); lineTo(0f, s * .34f); close() }, c)
        }
        Shape.FILLET -> {
            val fillet = path {
                moveTo(-s, -s * .2f); quadraticTo(-s * .8f, -s * .56f, 0f, -s * .52f); quadraticTo(s * .9f, -s * .5f, s, -s * .05f)
                quadraticTo(s * .8f, s * .46f, 0f, s * .48f); quadraticTo(-s * .9f, s * .5f, -s, -s * .2f)
            }
            withTransform({ translate(s * .04f, s * .07f) }) { drawPath(fillet, c.shaded(.28f)) }
            drawPath(fillet, c)
            clipPath(fillet) {
                for (i in -4 until 5) { val x = i * s * .26f; drawPath(path { moveTo(x, -s * .6f); quadraticTo(x + s * .26f, 0f, x, s * .6f) }, c.lit(.6f), style = Stroke(s * .06f)) }
            }
        }
        Shape.SQUARE -> {
            box(c.shaded(.4f), -s, -s, 2 * s, 2 * s, s * .14f); box(c, -s, -s, s * 1.82f, s * 1.82f, s * .12f)
            box(c.lit(.13f), -s * .66f, -s * .66f, s * 1.2f, s * 1.2f, s * .08f); box(c.lit(.32f), -s * .62f, -s * .66f, s * 1.1f, s * .07f)
        }
    }
}
