package com.gabrielifrim.popote.ui.drawing

import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dessins gardés en mémoire (24 Mo) : un bol compte jusqu'à deux cents tracés, une couverture plus de mille.
 * Ils sont calculés une fois, hors du fil d'interface, puis affichés comme des images.
 */
private object DrawingCache : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

/** Sous quelle taille un dessin a été fait en dernier : il peut tenir la place du même, en cours à une autre taille. */
private val lastDrawn = LruCache<String, String>(64)

/** Deux dessins à la fois au plus : au défilement, l'interface garde ses cœurs. */
private val painter = Dispatchers.Default.limitedParallelism(2)

private fun render(width: Int, height: Int, density: Density, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(width, height)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat()), draw)
    return image
}

/** L'image d'un dessin, ou `null` le temps de la calculer. */
@Composable
private fun rememberDrawing(key: String, width: Int, height: Int, draw: DrawScope.() -> Unit): ImageBitmap? {
    val density = LocalDensity.current
    val full = "$key|$width|$height"
    var image by remember(full) { mutableStateOf(DrawingCache[full]) }
    LaunchedEffect(full) {
        if (image == null) image = withContext(painter) { render(width, height, density, draw).also { DrawingCache.put(full, it); lastDrawn.put(key, full) } }
    }
    return image
}

/**
 * Un bol et son contenu, en trois couches : la vaisselle, le contenu, le reflet. Seul le contenu grandit quand
 * [fill] change, sans rien redessiner. Décoratif : le nom de l'ingrédient est toujours écrit à côté.
 */
@Composable
fun Bowl(name: String, aisle: String?, modifier: Modifier = Modifier, size: Dp = 64.dp, fill: () -> Float = { 1f }) {
    val night = PopoteTheme.colors.night
    val glaze = PopoteTheme.colors.aisle(aisle)
    val look = remember(name, aisle) { Looks.of(name, aisle) }
    val px = with(LocalDensity.current) { size.roundToPx() }
    val inside = (px * RADIUS * 2 * contentRadius(1f)).toInt()
    val base = rememberDrawing("vaisselle|$glaze|$night", px, px) { bowlBase(this.size.width * CENTER_X, this.size.height * CENTER_Y, this.size.width * RADIUS, glaze, night) }
    val gloss = rememberDrawing("reflet", px, px) { bowlGloss(this.size.width * CENTER_X, this.size.height * CENTER_Y, this.size.width * RADIUS) }
    val food = rememberDrawing("contenu|${look.seed}|${look.shape}|${look.color}", inside, inside) { content(this.size.width / 2, this.size.height / 2, this.size.width / 2, look) }
    Canvas(modifier.size(size)) {
        base?.let { drawImage(it) }
        val k = contentRadius(fill()) / contentRadius(1f)
        if (k > 0 && food != null) {
            val side = (inside * k).toInt().coerceAtLeast(1)
            drawImage(
                food, dstOffset = IntOffset((px * CENTER_X - side / 2f).toInt(), (px * CENTER_Y - side / 2f).toInt()), dstSize = IntSize(side, side), filterQuality = FilterQuality.Medium,
            )
        }
        gloss?.let { drawImage(it) }
    }
}

// Décalé vers la lumière : l'ombre portée tient dans le cadre.
private const val CENTER_X = .48f
private const val CENTER_Y = .47f
private const val RADIUS = .39f

/** La couverture d'une recette sans photo, dessinée d'après ses ingrédients. */
@Composable
fun Cover(title: String, ingredients: List<IngredientLine>, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val served = remember(ingredients, colors) { coverOrder(ingredients).map { Served(Looks.of(it.name, it.aisle), colors.day.aisle(it.aisle)) } }
    val stripes = rememberStripes(ingredients)
    BoxWithConstraints(modifier.background(colors.cloth)) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (width == 0 || height == 0) return@BoxWithConstraints
        val key = "couverture|$title|${ingredients.joinToString { it.name + it.aisle }}|${colors.night}"
        // De la liste à la fiche, elle change de taille : celle qu'on vient de voir reste le temps de redessiner, sans page vide.
        // Entière et centrée : les bols se règlent sur le petit côté, elle est donc déjà à l'échelle de la suivante.
        val seen = remember(key) { lastDrawn[key]?.let { DrawingCache[it] } }
        val drawn = rememberDrawing(key, width, height) { cover(title, served, stripes, colors.night) }
        (drawn ?: seen)?.let { Image(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = if (drawn != null) ContentScale.FillBounds else ContentScale.Fit) }
    }
}

/** Le grand bol va à un ingrédient qui se reconnaît ; farine, huile et épices passent derrière. */
internal fun coverOrder(ingredients: List<IngredientLine>): List<IngredientLine> =
    ingredients.distinctBy { it.name }.sortedBy { line -> Looks.of(line.name, line.aisle).shape.let { it == Shape.POWDER || it == Shape.LIQUID } }.take(COVER_BOWLS)

/** La cocotte et ce qu'elle contient. Un changement se fond dans le précédent, sans redessiner à chaque image. */
@Composable
fun Pot(contents: Mix, modifier: Modifier = Modifier) {
    val night = PopoteTheme.colors.night
    BoxWithConstraints(modifier) {
        val key = "cocotte|$night|" + contents.joinToString { "${it.first.seed}:${it.second}" }
        val image = rememberDrawing(key, constraints.maxWidth, constraints.maxHeight) { pot(size.width / 2, size.height * .47f, size.height * .42f, contents, night) }
        var last by remember { mutableStateOf<ImageBitmap?>(null) } // l'image d'avant reste le temps de calculer la suivante
        LaunchedEffect(image) { if (image != null) last = image }
        val level = LocalMotionLevel.current
        Crossfade(image ?: last, Modifier.fillMaxSize(), tween(if (level.decorative) 420 else if (level.animates) Motion.CALM_MS else 0), "cocotte") { shown ->
            if (shown != null) Image(shown, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
    }
}

@Composable
fun Plate(contents: Mix, modifier: Modifier = Modifier) {
    val night = PopoteTheme.colors.night
    BoxWithConstraints(modifier) {
        val key = "assiette|$night|" + contents.joinToString { "${it.first.seed}:${it.second}" }
        rememberDrawing(key, constraints.maxWidth, constraints.maxHeight) { plate(size.width * .48f, size.height * .47f, size.minDimension * .42f, contents, night) }
            ?.let { Image(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
    }
}

/** Les morceaux qui tombent du bol dans la cocotte ; [progress] de 0 à 1. */
fun DrawScope.falling(look: Look, from: Offset, to: Offset, potRadius: Float, pieceSize: Float, progress: Float) {
    if (progress <= 0f || progress >= 1f) return
    val random = Seeded(look.seed + "chute")
    repeat(18) {
        val delay = random.next() * .55f
        val dx = random.next() - .5f
        val tx = random.next() - .5f
        val ty = random.next() - .5f
        val angle = random.next() * TAU
        val t = (progress - delay) / .45f
        if (t <= 0f || t >= 1f) return@repeat
        val x = from.x + dx * pieceSize * 5 + (to.x + tx * potRadius * 1.1f - from.x - dx * pieceSize * 5) * t
        val y = from.y + (to.y + ty * potRadius * .9f - from.y) * t * t
        if (look.shape == Shape.POWDER || look.shape == Shape.LIQUID) drawCircle(look.color, pieceSize * .35f, Offset(x, y)) else piece(look, x, y, pieceSize * look.size.coerceIn(.25f, .5f) * 2f, angle + t * 3)
    }
}
