package com.gabrielifrim.popote.ui.drawing

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.gabrielifrim.popote.domain.IngredientLine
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

private fun render(width: Int, height: Int, density: Density, draw: DrawScope.() -> Unit): ImageBitmap {
    val image = ImageBitmap(width, height)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat()), draw)
    return image
}

@Composable
private fun Drawn(key: String, width: Int, height: Int, modifier: Modifier, draw: DrawScope.() -> Unit) {
    val density = LocalDensity.current
    val full = "$key|$width|$height"
    var image by remember(full) { mutableStateOf(DrawingCache[full]) }
    LaunchedEffect(full) {
        if (image == null) image = withContext(Dispatchers.Default) { render(width, height, density, draw).also { DrawingCache.put(full, it) } }
    }
    image?.let { Image(it, contentDescription = null, modifier, contentScale = ContentScale.FillBounds) }
}

/** Un bol et son contenu. Décoratif : le nom de l'ingrédient est toujours écrit à côté. */
@Composable
fun Bowl(name: String, aisle: String?, modifier: Modifier = Modifier, size: Dp = 64.dp, fill: Float = 1f) {
    val night = PopoteTheme.colors.night
    val served = Served(remember(name, aisle) { Looks.of(name, aisle) }, PopoteTheme.colors.aisle(aisle))
    val px = with(LocalDensity.current) { size.roundToPx() }
    Box(modifier.size(size)) {
        Drawn("bol|${served.look.seed}|${served.look.shape}|${served.glaze}|$fill|$night", px, px, Modifier.fillMaxSize()) {
            // Décalé vers la lumière : l'ombre portée tient dans le cadre.
            bowl(this.size.width * .48f, this.size.height * .47f, this.size.width * .39f, served, fill, night)
        }
    }
}

/** La couverture d'une recette sans photo, dessinée d'après ses ingrédients. */
@Composable
fun Cover(title: String, ingredients: List<IngredientLine>, modifier: Modifier = Modifier) {
    val colors = PopoteTheme.colors
    val served = remember(ingredients, colors) { coverOrder(ingredients).map { Served(Looks.of(it.name, it.aisle), colors.day.aisle(it.aisle)) } }
    BoxWithConstraints(modifier.background(colors.worktop)) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (width == 0 || height == 0) return@BoxWithConstraints
        val key = "couverture|$title|${served.joinToString { it.look.seed }}|${colors.night}"
        Drawn(key, width, height, Modifier.fillMaxSize()) { cover(title, served, colors.night) }
    }
}

/** Le grand bol va à un ingrédient qui se reconnaît ; farine, huile et épices passent derrière. */
internal fun coverOrder(ingredients: List<IngredientLine>): List<IngredientLine> =
    ingredients.distinctBy { it.name }.sortedBy { line -> Looks.of(line.name, line.aisle).shape.let { it == Shape.POWDER || it == Shape.LIQUID } }.take(COVER_BOWLS)
