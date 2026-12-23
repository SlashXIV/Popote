package com.gabrielifrim.popote.data

import androidx.room.withTransaction
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.StepParser
import com.gabrielifrim.popote.domain.capitalizeFirst
import com.gabrielifrim.popote.domain.fold
import com.gabrielifrim.popote.domain.frenchOrder
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Une recette supprimée, ses repas prévus et son carnet, gardés le temps de pouvoir annuler. */
data class DeletedRecipe(val recipe: Recipe, val meals: List<PlannedMealEntity>, val journal: List<CookedEntity>)

class RecipeRepository(private val db: PopoteDatabase, private val photosDir: File) {
    private val dao = db.recipes()

    val recipes: Flow<List<Recipe>> = dao.all().map { all -> all.map(RecipeWithParts::toRecipe) }
    val tags: Flow<List<String>> = dao.tags().map { all -> all.map { it.name }.sortedWith(frenchOrder) }

    /** Le catalogue (nom, rayon), pour les suggestions de saisie et « Cuisiner avec ». */
    val ingredients: Flow<List<IngredientEntity>> = dao.ingredients().map { all -> all.sortedWith(compareBy(frenchOrder) { it.name }) }

    fun recipe(id: Long): Flow<Recipe?> = dao.one(id).map { it?.toRecipe() }

    /** Crée la recette (id 0) ou la remplace. @return son identifiant. */
    suspend fun save(recipe: Recipe): Long = db.withTransaction {
        val stamped = if (recipe.createdAt == 0L) recipe.copy(createdAt = System.currentTimeMillis()) else recipe
        val id = dao.upsert(stamped.toEntity()).let { if (it == -1L) recipe.id else it } // Upsert rend -1 pour une mise à jour
        dao.clearLines(id)
        dao.insertLines(
            recipe.ingredients.filter { it.name.isNotBlank() }.mapIndexed { i, line ->
                RecipeIngredientEntity(recipeId = id, ingredientId = ingredientId(line.name, line.aisle), position = i, quantity = line.quantity, unit = line.unit)
            },
        )
        dao.clearTags(id)
        dao.insertTags(recipe.tags.filter { it.isNotBlank() }.map { tagId(it) }.distinct().map { RecipeTagEntity(id, it) })
        id
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    /** Supprime la recette et ses repas prévus. @return de quoi tout remettre avec [restore]. */
    suspend fun delete(recipe: Recipe): DeletedRecipe = db.withTransaction {
        DeletedRecipe(recipe, db.planning().ofRecipe(recipe.id), db.journal().ofNow(recipe.id)).also { dao.delete(recipe.id) }
    }

    suspend fun restore(deleted: DeletedRecipe) = db.withTransaction {
        save(deleted.recipe)
        db.planning().insert(deleted.meals)
        db.journal().upsert(deleted.journal)
    }

    /** Un ingrédient se retrouve sans casse ni accents ; son rayon suit la dernière saisie. */
    internal suspend fun ingredientId(name: String, aisle: String): Long {
        val typed = capitalizeFirst(name)
        val known = dao.ingredientsNow().firstOrNull { fold(it.name) == fold(typed) }
            ?: return dao.upsert(IngredientEntity(name = typed, aisle = aisle))
        // « Creme » tapé vite ne remplace pas « Crème » ; l'inverse corrige le catalogue.
        val best = if (typed.count { it > '\u007F' } > known.name.count { it > '\u007F' }) typed else known.name
        if (best != known.name || aisle != known.aisle) dao.upsert(known.copy(name = best, aisle = aisle))
        return known.id
    }

    internal suspend fun tagId(name: String): Long =
        dao.tagsNow().firstOrNull { fold(it.name) == fold(name) }?.id ?: dao.insert(TagEntity(name = name.trim()))

    /**
     * Efface les photos qu'aucune recette n'utilise (recette supprimée, photo remplacée, saisie abandonnée).
     * Au démarrage seulement : « Annuler » après une suppression retrouve ainsi sa photo. Et seulement au bout d'un
     * jour : une photo récente peut appartenir à une saisie que l'arrêt de l'app a interrompue.
     */
    suspend fun deleteOrphanPhotos() {
        val used = dao.photos().toSet()
        val yesterday = System.currentTimeMillis() - 24 * 3_600_000L
        photosDir.listFiles { file -> file.name.startsWith(PHOTO_PREFIX) && file.name !in used && file.lastModified() < yesterday }?.forEach { it.delete() }
    }

    companion object {
        const val PHOTO_PREFIX = "recipe_"
    }
}

internal fun RecipeWithParts.toRecipe() = Recipe(
    title = recipe.title,
    servings = recipe.servings,
    prepMinutes = recipe.prepMinutes,
    cookMinutes = recipe.cookMinutes,
    tags = tags.map { it.tag.name }.sortedWith(frenchOrder),
    ingredients = lines.sortedBy { it.line.position }.map { IngredientLine(it.ingredient.name, it.line.quantity, it.line.unit, it.ingredient.aisle) },
    steps = StepParser.parse(recipe.instructions),
    notes = recipe.notes,
    favorite = recipe.favorite,
    photo = recipe.photo,
    createdAt = recipe.createdAt,
    id = recipe.id,
)

private fun Recipe.toEntity() = RecipeEntity(
    id = id,
    title = title.trim(),
    instructions = steps.joinToString("\n"),
    servings = servings,
    prepMinutes = prepMinutes,
    cookMinutes = cookMinutes,
    photo = photo,
    favorite = favorite,
    notes = notes?.trim()?.ifEmpty { null },
    createdAt = createdAt,
)
