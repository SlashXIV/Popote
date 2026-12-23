package com.gabrielifrim.popote.ui.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Bols, cocotte, assiette et couvertures : vus de dessus, lumière en haut à gauche. */

/** Un ingrédient à dessiner : son aspect, et l'émail de son bol (la couleur du rayon). */
data class Served(val look: Look, val glaze: Color)

private val SHADOW = Color(0xFF1E0818)
private val HIGHLIGHT = Color(0xFFFFFDF6)
private val STONE = Color(0xFFF6EBD8)
private val STONE_NIGHT = Color(0xFFD9CBB9)

private fun DrawScope.disc(brush: Brush, x: Float, y: Float, r: Float) = drawCircle(brush, max(0f, r), Offset(x, y))

private fun diagonal(x: Float, y: Float, r: Float, vararg stops: Pair<Float, Color>) =
    Brush.linearGradient(*stops, start = Offset(x - r, y - r), end = Offset(x + r, y + r))

private fun DrawScope.softShadow(x: Float, y: Float, r: Float, dx: Float, dy: Float, reach: Float, alpha: Float) {
    val (cx, cy) = x + r * dx to y + r * dy
    val inner = (if (r * reach > 0) .7f / reach else 0f)
    disc(Brush.radialGradient(inner to SHADOW.copy(alpha = alpha), 1f to SHADOW.copy(alpha = 0f), center = Offset(cx, cy), radius = max(.1f, r * reach)), cx, cy, r * reach)
}

private inline fun DrawScope.clipDisc(x: Float, y: Float, r: Float, block: DrawScope.() -> Unit) =
    clipPath(Path().apply { addOval(Rect(Offset(x, y), max(0f, r))) }) { block() }

private fun DrawScope.arc(color: Color, x: Float, y: Float, r: Float, from: Float, to: Float, width: Float) =
    drawArc(color, from * 180f, (to - from) * 180f, false, Offset(x - r, y - r), Size(2 * r, 2 * r), style = Stroke(width, cap = StrokeCap.Round))

// Formes allongées : leur ombre ronde ferait une tache.
private val noRoundShadow = setOf(Shape.STICK, Shape.STRIP, Shape.SPRIG, Shape.FILLET)

/** Ce que contient un récipient, d'un seul ingrédient : poudre, liquide ou morceaux en tas, dans un disque de rayon [r]. */
internal fun DrawScope.content(x: Float, y: Float, r: Float, look: Look) {
    if (r <= .5f) return
    val c = look.color
    val random = Seeded(look.seed)
    when (look.shape) {
        Shape.POWDER -> {
            disc(c.shaded(.16f), x, y, r)
            disc(
                Brush.radialGradient(.05f to c.lit(.5f), .55f to c, 1f to c.shaded(.14f), center = Offset(x - r * .28f, y - r * .32f), radius = r * 1.35f),
                x - r * .02f, y - r * .03f, r * .95f,
            )
            for (i in 0 until 3) {
                val from = (.2f + i * .25f) / PI.toFloat()
                arc(c.shaded(.2f).copy(alpha = .5f), x + r * .1f, y + r * (.1f + i * .05f), r * (.3f + i * .19f), from, (1.6f + i * .1f) / PI.toFloat(), max(.5f, r * .025f))
            }
            repeat(16) {
                val a = random.next() * TAU
                val q = sqrt(random.next()) * r * .86f
                disc(c.shaded(.3f).copy(alpha = .35f), x + cos(a) * q, y + sin(a) * q, r * .016f)
            }
        }
        Shape.LIQUID -> {
            disc(diagonal(x, y, r, 0f to c.shaded(.1f), .5f to c, 1f to c.lit(.35f)), x, y, r)
            ring(c.shaded(.13f), x, y, r * .95f, max(.6f, r * .035f))
            oval(c.lit(.85f), x - r * .36f, y - r * .42f, r * .3f, r * .12f, -.75f)
            oval(c.lit(.85f), x + r * .02f, y - r * .66f, r * .07f, r * .035f)
        }
        else -> {
            val s = look.size * max(r, 1f)
            val density = when (look.shape) { Shape.GRAIN -> 2.7f; in noRoundShadow - Shape.FILLET -> 2.1f; else -> 1.35f }
            val n = max(if (look.size > .5f) 1 else 3, ((r / s) * (r / s) * density).roundToInt())
            disc(c.shaded(if (look.shape == Shape.RING || look.shape == Shape.CLOVE || look.shape == Shape.EGG) .42f else .5f), x, y, r)
            clipDisc(x, y, r) {
                for (i in n - 1 downTo 0) {
                    val q = if (n < 2) 0f else r * .9f * sqrt((i + .3f) / n)
                    val a = i * 2.39996f + random.next() * .7f
                    val px = x + cos(a) * q
                    val py = y + sin(a) * q
                    val k = s * (.88f + random.next() * .24f)
                    if (look.shape !in noRoundShadow) disc(INK_SHADOW.copy(alpha = .22f), px + k * .12f, py + k * .18f, k * .92f)
                    piece(look, px, py, k, if (look.shape == Shape.FILLET) -.5f else random.next() * TAU)
                }
            }
        }
    }
}

/** Rayon du contenu, en part du bol : 0 = vide, 1 = plein, un peu plus = à ras bord. */
internal fun contentRadius(fill: Float): Float = when {
    fill <= 0f -> 0f
    fill < .15f -> .423f * fill / .15f // les premières cuillerées partent du fond
    else -> .36f + .42f * min(1.08f, fill)
}

/** Le bol vide : bord émaillé à la couleur du rayon, paroi de grès. */
internal fun DrawScope.bowlBase(x: Float, y: Float, r: Float, glaze: Color, night: Boolean, shadow: Float = 1f) {
    val stone = if (night) STONE_NIGHT else STONE
    if (shadow > 0) softShadow(x, y, r, .08f, .13f, 1.13f, .42f * shadow)
    disc(diagonal(x, y, r, 0f to glaze.lit(.3f), .45f to glaze, 1f to glaze.shaded(.25f)), x, y, r)
    disc(diagonal(x, y, r, 0f to stone.shaded(.34f), .55f to stone.shaded(.06f), 1f to stone.lit(.6f)), x, y, r * .87f)
    disc(stone.shaded(.1f), x, y, r * .5f)
}

/** Par-dessus le contenu : l'ombre du bord et le reflet de l'émail. */
internal fun DrawScope.bowlGloss(x: Float, y: Float, r: Float) {
    clipDisc(x, y, r * .87f) { ring(INK_SHADOW.copy(alpha = .2f), x + r * .1f, y + r * .13f, r * .95f, r * .16f) }
    arc(HIGHLIGHT.copy(alpha = .62f), x, y, r * .945f, 1.02f, 1.55f, r * .035f)
}

internal fun DrawScope.bowl(x: Float, y: Float, r: Float, served: Served, fill: Float = 1f, night: Boolean = false) {
    bowlBase(x, y, r, served.glaze, night)
    content(x, y, r * contentRadius(fill), served.look)
    bowlGloss(x, y, r)
}

/** Une couverture : les bols des vrais ingrédients sur un plan de travail, et le torchon à leurs rayures. Même titre, même dessin. */
internal fun DrawScope.cover(title: String, ingredients: List<Served>, stripes: List<Stripe>, night: Boolean) {
    val (w, h) = size
    val random = Seeded(title)
    val u = min(w, h)
    val main = ingredients.firstOrNull()?.look?.color ?: Color(0xFFC9C3B6)
    fun gap(c: Color) = 255 * sqrt((c.red - main.red).let { it * it } + (c.green - main.green).let { it * it } + (c.blue - main.blue).let { it * it })
    val choices = WORKTOPS.filter { gap(it) > 95 }
    val worktop = choices[((seedOf(title).toLong() and 0xFFFFFFFFL) % choices.size).toInt()]
    drawRect(if (night) worktop.shaded(.28f) else worktop)
    drawRect(Brush.linearGradient(listOf(Color(0x29FFFAEB), Color(0x241E0818)), Offset.Zero, Offset(w, h)))
    val sx = if (random.next() < .5f) 1f else -1f
    val sy = if (random.next() < .5f) 1f else -1f
    if (random.next() < .55f) towel(w / 2 + sx * u * .3f, h / 2 + sy * u * .3f, u * .72f, u * 1.5f, sx * .42f, stripes)
    spoon(w / 2 - sx * u * .47f, h / 2 + sy * u * .02f - (if (sy > 0) 0f else u * .06f), u * .78f, sx * (if (sy > 0) .5f else 2.6f))
    PLACES.zip(ingredients).forEach { (place, served) -> bowl(w / 2 + place.x * u * sx, h / 2 + place.y * u * sy, place.r * u, served) }

    // Quelques morceaux tombés à côté du grand bol.
    val still = setOf(Shape.POWDER, Shape.LIQUID, Shape.FILLET, Shape.BLOCK, Shape.CITRUS, Shape.EGG)
    val look = (ingredients.firstOrNull { it.look.shape !in still } ?: return).look
    for (i in 0 until 4) {
        val s = u * .3f * look.size * .72f
        val x = w / 2 + sx * u * (.1f + i * .075f)
        val y = h / 2 + sy * u * (.03f + (i % 2) * .055f + .42f)
        disc(SHADOW.copy(alpha = .2f), x + s * .14f, y + s * .2f, s * .9f)
        piece(look, x, y, s, random.next() * TAU)
    }
}

private val PLUM = Color(0xFF7A2F6B)
private val WORKTOPS = listOf(Color(0xFFF0B43C), Color(0xFF5B2752), Color(0xFFEAD3AC), Color(0xFFB9553A), Color(0xFF77883F), Color(0xFF35506B))

private class Place(val x: Float, val y: Float, val r: Float)

/** Du plus grand au plus petit bol, en part du petit côté, depuis le centre. */
private val PLACES = listOf(
    Place(-.12f, .06f, .3f), Place(.3f, -.23f, .2f), Place(.32f, .27f, .175f), Place(-.37f, -.35f, .165f),
    Place(-.46f, .42f, .145f), Place(.02f, -.44f, .11f), Place(.68f, .03f, .17f), Place(-.74f, -.02f, .16f),
)

/** Nombre de bols d'une couverture : au-delà, les ingrédients restent dans la fiche. */
const val COVER_BOWLS = 8

private fun DrawScope.spoon(x: Float, y: Float, l: Float, angle: Float) = withTransform({ translate(x, y); rotate(angle * 360f / TAU, Offset.Zero) }) {
    val shade = SHADOW.copy(alpha = .2f)
    oval(shade, l * .02f, l * .03f, l * .13f, l * .19f); box(shade, -l * .01f, l * .12f, l * .06f, l * .8f)
    val wood = Color(0xFFB77B43)
    box(wood, -l * .028f, l * .1f, l * .056f, l * .84f, l * .028f); oval(wood, 0f, 0f, l * .125f, l * .185f)
    oval(Color(0xFFD49C62), -l * .008f, -l * .01f, l * .098f, l * .15f); oval(Color(0xFFC08A51), l * .015f, l * .02f, l * .075f, l * .12f)
}

private fun DrawScope.towel(x: Float, y: Float, w: Float, h: Float, angle: Float, stripes: List<Stripe>) = withTransform({ translate(x, y); rotate(angle * 360f / TAU, Offset.Zero) }) {
    box(SHADOW.copy(alpha = .18f), -w / 2 + w * .02f, -h / 2 + w * .025f, w, h)
    box(Color(0xFFFBF3E6), -w / 2, -h / 2, w, h)
    var at = .06f
    for (stripe in stripes) {
        val width = if (stripe.wide) .034f else .012f
        if (at + width > .46f) break // le milieu reste nu
        for (k in floatArrayOf(at, 1f - at - width)) box(stripe.edge ?: stripe.color, -w / 2 + w * k, -h / 2, w * width, h)
        at += width + .014f
    }
}

/** Un contenu mêlé (cocotte, assiette) : chaque aspect avec sa dose, de 0 à 1. */
typealias Mix = List<Pair<Look, Float>>

private val enamel = Color(0xFF6B2C5E)
private val enamelNight = Color(0xFF8A4A7D)

/** La cocotte de fonte aubergine, intérieur crème. Ce qu'elle contient montre où en est la recette. */
internal fun DrawScope.pot(x: Float, y: Float, r: Float, mix: Mix, night: Boolean = false) {
    val iron = if (night) enamelNight else enamel
    for (k in floatArrayOf(-1f, 1f)) {
        box(iron.shaded(.25f), x + k * r * .98f - r * .16f, y - r * .3f, r * .32f, r * .6f, r * .15f)
        box(Color(0x73140612), x + k * r - r * .06f, y - r * .16f, r * .12f, r * .32f, r * .06f)
    }
    softShadow(x, y, r, .1f, .16f, 1.2f, .42f)
    disc(diagonal(x, y, r, 0f to iron.lit(.3f), .5f to iron, 1f to iron.shaded(.3f)), x, y, r)
    disc(diagonal(x, y, r, 0f to Color(0xFFC9B89F), .6f to Color(0xFFF1E4CD), 1f to Color(0xFFFFF9EC)), x, y, r * .9f)
    blend(x, y, r * .82f, mix)
    clipDisc(x, y, r * .9f) { ring(INK_SHADOW.copy(alpha = .22f), x + r * .08f, y + r * .11f, r * .97f, r * .14f) }
    arc(HIGHLIGHT.copy(alpha = .5f), x, y, r * .95f, 1.02f, 1.5f, r * .025f)
}

internal fun DrawScope.plate(x: Float, y: Float, r: Float, mix: Mix, night: Boolean = false) {
    softShadow(x, y, r, .08f, .13f, 1.14f, .34f)
    val china = if (night) Color(0xFFEADFCD) else Color(0xFFFFFAEF)
    disc(china, x, y, r); ring(PLUM, x, y, r * .94f, r * .018f)
    disc(diagonal(x, y, r, 0f to china.shaded(.16f), 1f to china.lit(.7f)), x, y, r * .7f)
    blend(x, y, r * .6f, mix)
}

private class Piece(val order: Float, val look: Look, val x: Float, val y: Float, val s: Float, val angle: Float)

private fun DrawScope.blend(x: Float, y: Float, r: Float, mix: Mix) {
    val present = mix.filter { it.second > .01f }
    if (present.isEmpty()) return
    var sauce: Color? = null
    var weight = 0f
    for ((look, dose) in present) {
        val k = dose * if (look.shape == Shape.LIQUID || look.shape == Shape.POWDER || look.shape == Shape.TOMATO) 1f else .35f
        weight += k
        sauce = sauce?.let { mix(it, look.color, k / weight) } ?: look.color
    }
    val base = sauce!!
    val rr = r * min(1f, .55f + present.sumOf { it.second.toDouble() }.toFloat() * .2f)
    disc(Brush.radialGradient(.1f to base.lit(.28f), 1f to base.shaded(.1f), center = Offset(x - rr * .3f, y - rr * .3f), radius = rr * 1.35f), x, y, rr)
    clipDisc(x, y, rr) {
        present.flatMap { (look, dose) ->
            if (look.shape == Shape.LIQUID || look.shape == Shape.POWDER) return@flatMap emptyList()
            val random = Seeded(look.seed + "melange")
            val (count, scale) = when (look.shape) {
                Shape.GRAIN -> 90 to .06f; Shape.BALL -> 44 to .075f; Shape.LEAF -> 20 to .1f; Shape.SPRIG -> 9 to .2f
                else -> 16 to min(.17f, look.size * .55f + .02f)
            }
            // Le nombre de morceaux suit la dose ; leurs places ne changent pas quand elle augmente.
            List((count * min(1f, dose)).roundToInt()) {
                val q = sqrt(random.next()) * rr * .9f
                val a = random.next() * TAU
                Piece(random.next() + if (look.shape == Shape.LEAF) 2 else 0, look, x + cos(a) * q, y + sin(a) * q, r * scale * (.85f + random.next() * .3f), random.next() * TAU)
            }
        }.sortedBy { it.order }.forEach { p ->
            if (p.look.shape != Shape.SPRIG) disc(INK_SHADOW.copy(alpha = .14f), p.x + p.s * .1f, p.y + p.s * .16f, p.s * .9f)
            piece(p.look, p.x, p.y, p.s, p.angle)
        }
    }
    oval(HIGHLIGHT.copy(alpha = .4f), x - rr * .42f, y - rr * .52f, rr * .2f, rr * .07f, -.7f)
}
