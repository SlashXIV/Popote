package com.gabrielifrim.popote.data

import androidx.room.withTransaction
import com.gabrielifrim.popote.domain.RecipeVocabulary
import com.gabrielifrim.popote.domain.ShoppingList
import com.gabrielifrim.popote.domain.capitalizeFirst
import com.gabrielifrim.popote.domain.fold
import com.gabrielifrim.popote.domain.needs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Ce que contenait la liste avant d'être vidée, pour pouvoir annuler. */
data class ShoppingSnapshot(val items: List<ShoppingItemEntity>, val dishes: List<ShoppingDishEntity>)

/**
 * Une seule liste de courses : les articles des plats choisis, recalculés à chaque plat ajouté ou retiré,
 * et ceux ajoutés à la main. Une coche tient tant qu'il n'en faut pas davantage.
 */
class ShoppingRepository(private val db: PopoteDatabase) {
    private val dao = db.shopping()

    val items: Flow<List<ShoppingItemEntity>> = dao.all()
    val dishes: Flow<List<ShoppingDishEntity>> = dao.dishes()

    /** Met un plat dans la liste, ou change ses portions s'il y est déjà. */
    suspend fun setDish(recipeId: Long, servings: Int) = db.withTransaction {
        dao.removeDish(recipeId)
        dao.insertDishes(listOf(ShoppingDishEntity(recipeId = recipeId, servings = servings, mealId = null)))
        rebuild()
    }

    suspend fun removeDish(recipeId: Long) = db.withTransaction { dao.removeDish(recipeId); rebuild() }

    /** Les repas prévus : un même repas ajouté deux fois est mis à jour, pas doublé. */
    suspend fun addMeals(meals: List<PlannedMealEntity>) = db.withTransaction {
        dao.removeMeals(meals.map { it.id })
        dao.insertDishes(meals.map { ShoppingDishEntity(recipeId = it.recipeId, servings = it.servings, mealId = it.id) })
        rebuild()
    }

    private suspend fun rebuild() {
        val needs = dao.dishesNow().flatMap { dish -> db.recipes().one(dish.recipeId).first()?.toRecipe()?.needs(dish.servings).orEmpty() }
        val before = dao.now().filter { !it.manual }
        dao.clearComputed()
        dao.insert(
            ShoppingList.build(needs).map { line ->
                // Même article qu'avant, et pas plus qu'avant (comparé dans la même unité, d'où le recalcul).
                val taken = before.any { old ->
                    old.checked && fold(old.name) == fold(line.name) && ShoppingList.covers(old.quantity, old.unit, line.quantity, line.unit)
                }
                ShoppingItemEntity(name = line.name, aisle = line.aisle, quantity = line.quantity, unit = line.unit, checked = taken, manual = false, origins = line.origins.joinToString(", "))
            },
        )
    }

    /** Un article connu du catalogue va dans son rayon ; sinon « Divers ». */
    suspend fun addManual(name: String) {
        if (name.isBlank()) return
        val aisle = db.recipes().ingredientsNow().firstOrNull { fold(it.name) == fold(name) }?.aisle ?: RecipeVocabulary.DEFAULT_AISLE
        dao.insert(listOf(ShoppingItemEntity(name = capitalizeFirst(name), aisle = aisle, quantity = 0.0, unit = null, checked = false, manual = true, origins = "")))
    }

    suspend fun setChecked(id: Long, checked: Boolean) = dao.setChecked(id, checked)
    suspend fun removeItem(id: Long) = dao.delete(id)

    suspend fun clear(): ShoppingSnapshot = db.withTransaction {
        ShoppingSnapshot(dao.now(), dao.dishesNow()).also { dao.clearItems(); dao.clearDishes() }
    }

    suspend fun restore(snapshot: ShoppingSnapshot) = db.withTransaction { dao.insertDishes(snapshot.dishes); dao.insert(snapshot.items) }
}
