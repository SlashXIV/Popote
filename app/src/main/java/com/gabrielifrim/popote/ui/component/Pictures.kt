package com.gabrielifrim.popote.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.QuantityFormat
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.drawing.Cover
import java.io.File

/** L'image d'une recette : sa photo, sinon sa couverture dessinée. Décorative, le titre est toujours à côté. */
@Composable
fun RecipePicture(recipe: Recipe, modifier: Modifier = Modifier) {
    if (recipe.photo == null) Cover(recipe.title, recipe.ingredients, modifier) else Photo(recipe.photo!!, modifier)
}

/** Le bol vide des écrans sans contenu. */
@Composable
fun EmptyBowl() = Bowl("", null, size = 150.dp, fill = { 0f })

/** Une photo du dossier de l'app, chargée à la taille affichée (Coil) et orientée selon son EXIF. */
@Composable
fun Photo(name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AsyncImage(File(context.filesDir, name), contentDescription = null, modifier, contentScale = ContentScale.Crop)
}

/** « 200 grammes, farine » : une phrase par ingrédient. */
fun Modifier.spokenAs(line: IngredientLine, quantity: Double) =
    clearAndSetSemantics { contentDescription = listOf(QuantityFormat.spokenLabel(quantity, line.unit), line.name).filter { it.isNotEmpty() }.joinToString(", ") }
