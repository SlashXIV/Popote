package com.gabrielifrim.popote.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.QuantityFormat
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.drawing.Cover
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import java.io.File

/** L'image d'une recette : sa photo, sinon sa couverture dessinée. Décorative, le titre est toujours à côté. */
@Composable
fun RecipePicture(recipe: Recipe, modifier: Modifier = Modifier) {
    if (recipe.photo == null) Cover(recipe.title, recipe.ingredients, modifier) else Photo(recipe.photo!!, modifier)
}

/** Le bol vide des écrans sans contenu. */
@Composable
fun EmptyBowl(aisle: String? = null) = Bowl("", aisle, size = 150.dp, fill = { 0f })

/** Un ingrédient en ligne : son bol, son nom, sa quantité. */
@Composable
fun IngredientRow(line: IngredientLine, onClick: (() -> Unit)? = null) {
    val rule = PopoteTheme.colors.line
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).spokenAs(line, line.quantity)
            .drawBehind { val thin = 1.dp.toPx(); drawRect(rule, Offset(0f, size.height - thin), size.copy(height = thin)) }.heightIn(min = 60.dp).padding(vertical = 4.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Bowl(line.name, line.aisle, size = 50.dp)
        PopoteText(line.name, Modifier.weight(1f), PopoteTheme.type.strong)
        PopoteText(QuantityFormat.label(line.quantity, line.unit), style = PopoteTheme.type.figure)
    }
}

/** Une photo du dossier de l'app, chargée à la taille affichée (Coil) et orientée selon son EXIF. Déjà vue plus petite, elle tient la place. */
@Composable
fun Photo(name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val request = remember(name) { ImageRequest.Builder(context).data(File(context.filesDir, name)).memoryCacheKey(name).placeholderMemoryCacheKey(name).build() }
    AsyncImage(request, contentDescription = null, modifier, contentScale = ContentScale.Crop)
}

/** « 200 grammes, farine » : une phrase par ingrédient. */
fun Modifier.spokenAs(line: IngredientLine, quantity: Double) =
    clearAndSetSemantics { contentDescription = listOf(QuantityFormat.spokenLabel(quantity, line.unit), line.name).filter { it.isNotEmpty() }.joinToString(", ") }
