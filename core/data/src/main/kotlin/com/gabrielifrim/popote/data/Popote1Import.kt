package com.gabrielifrim.popote.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.RecipeVocabulary
import com.gabrielifrim.popote.domain.StepParser
import com.gabrielifrim.popote.domain.fold
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Reprise des données de Popote 1.x (.NET MAUI, base EF Core `recettes.db3`), à la mise à jour comme à la
 * restauration d'une ancienne sauvegarde. La base d'origine n'est jamais ouverte sur place : on lit une copie.
 */
class Popote1Import(private val context: Context, private val db: PopoteDatabase, private val photosDir: File) {

    /** Au premier lancement de la 2.0 : reprend l'ancienne base si la nouvelle est vide. Sans effet ensuite. */
    suspend fun runOnce() {
        val prefs = context.getSharedPreferences("popote1", Context.MODE_PRIVATE)
        val old = File(context.filesDir, OLD_NAME)
        if (prefs.getBoolean(DONE, false) || !old.exists()) return
        importFrom(old)
        prefs.edit().putBoolean(DONE, true).commit()
    }

    /** Tout ou rien : une erreur laisse la nouvelle base vide et l'ancienne intacte. */
    suspend fun importFrom(source: File) {
        val dir = File(context.cacheDir, "reprise").apply { deleteRecursively(); mkdirs() }
        try {
            // Le journal WAL peut contenir les dernières recettes : on copie les trois fichiers.
            for (suffix in listOf("", "-wal", "-shm")) File(source.path + suffix).takeIf { it.exists() }?.copyTo(File(dir, OLD_NAME + suffix))
            SQLiteDatabase.openDatabase(File(dir, OLD_NAME).path, null, SQLiteDatabase.OPEN_READWRITE).use { old ->
                db.withTransaction { if (db.recipes().count() == 0) copy(old) }
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    private suspend fun copy(old: SQLiteDatabase) {
        val repository = RecipeRepository(db, photosDir)
        // Catalogue d'abord, y compris les ingrédients et les tags qu'aucune recette n'utilise plus.
        val catalog = old.rows("Ingredients") { row ->
            row.long("Id") to (row.text("Name").orEmpty() to (row.text("Aisle") ?: RecipeVocabulary.DEFAULT_AISLE))
        }.toMap()
        // « Oeuf » et « Œuf » ne font plus qu'un : le rayon choisi l'emporte sur « Divers ».
        val aisles = catalog.values.filter { it.second != RecipeVocabulary.DEFAULT_AISLE }.associate { (name, aisle) -> fold(name) to aisle }
        val ingredients = catalog.mapValues { (_, item) -> item.first to (aisles[fold(item.first)] ?: item.second) }
        for ((name, aisle) in ingredients.values) if (name.isNotBlank()) repository.ingredientId(name, aisle)
        val tags = old.rows("Tags") { it.long("Id") to it.text("Name").orEmpty() }.toMap()
        for (name in tags.values) if (name.isNotBlank()) repository.tagId(name)

        val lines = old.rows("RecipeIngredients") { row ->
            val (name, aisle) = ingredients[row.long("IngredientId")] ?: ("" to RecipeVocabulary.DEFAULT_AISLE)
            Triple(row.long("RecipeId"), row.long("Id"), IngredientLine(name, row.double("Quantity"), row.text("Unit"), aisle))
        }.sortedBy { it.second }.groupBy({ it.first }, { it.third })
        val recipeTags = old.rows("RecipeTags") { it.long("RecipeId") to tags[it.long("TagId")].orEmpty() }.groupBy({ it.first }, { it.second })

        val servings = mutableMapOf<Long, Int>()
        for (recipe in old.rows("Recipes") { it.toRecipe(lines, recipeTags) }) {
            servings[recipe.id] = recipe.servings
            repository.save(recipe) // même identifiant qu'avant : les repas prévus le retrouvent
        }

        db.planning().insert(
            old.rows("PlannedMeals") { row ->
                val id = row.long("RecipeId")
                servings[id]?.let { PlannedMealEntity(date = LocalDate.parse(row.text("Date")!!.take(10)), recipeId = id, servings = it) }
            }.filterNotNull(),
        )
        db.shopping().insert(
            old.rows("ShoppingListItems") { row ->
                ShoppingItemEntity(
                    name = row.text("Name").orEmpty(), aisle = row.text("Aisle") ?: RecipeVocabulary.DEFAULT_AISLE,
                    quantity = row.double("Quantity"), unit = row.text("Unit"),
                    checked = row.long("IsChecked") != 0L,
                    manual = true, // la 1.x ne disait pas de quel plat venait un article : il reste jusqu'à ce qu'on vide la liste
                    origins = "",
                )
            },
        )
    }

    private fun Cursor.toRecipe(lines: Map<Long, List<IngredientLine>>, tags: Map<Long, List<String>>): Recipe {
        val id = long("Id")
        return Recipe(
            title = text("Title").orEmpty(),
            servings = long("Servings").toInt().coerceAtLeast(1),
            prepMinutes = text("PrepMinutes")?.toIntOrNull(),
            cookMinutes = text("CookMinutes")?.toIntOrNull(),
            tags = tags[id].orEmpty(),
            ingredients = lines[id].orEmpty(),
            steps = StepParser.parse(text("Instructions")),
            notes = text("Notes"),
            favorite = long("IsFavorite") != 0L,
            // Chemin absolu de l'ancien téléphone : seul le nom compte. Fichier disparu : la couverture dessinée prend le relais.
            photo = text("PhotoPath")?.substringAfterLast('/')?.takeIf { it.isNotEmpty() && File(photosDir, it).exists() },
            createdAt = runCatching { LocalDateTime.parse(text("CreatedAt")!!.replace(' ', 'T')).toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrDefault(1),
            id = id,
        )
    }

    /** Une table absente (sauvegarde des toutes premières versions) est une table vide. */
    private fun <T> SQLiteDatabase.rows(table: String, read: (Cursor) -> T): List<T> {
        val exists = rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use { it.moveToFirst() }
        if (!exists) return emptyList()
        return rawQuery("SELECT * FROM $table", null).use { cursor -> buildList { while (cursor.moveToNext()) add(read(cursor)) } }
    }

    // Une colonne absente vaut « vide » : `Notes` et `IsFavorite` sont arrivées après la 1.0.
    private fun Cursor.text(column: String): String? = getColumnIndex(column).takeIf { it >= 0 && !isNull(it) }?.let(::getString)
    private fun Cursor.long(column: String): Long = getColumnIndex(column).takeIf { it >= 0 }?.let(::getLong) ?: 0
    private fun Cursor.double(column: String): Double = getDouble(getColumnIndexOrThrow(column))

    companion object {
        const val OLD_NAME = "recettes.db3"
        private const val DONE = "done"
    }
}
