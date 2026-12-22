package com.gabrielifrim.popote.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Transaction @Query("SELECT * FROM recipe") fun all(): Flow<List<RecipeWithParts>>
    @Transaction @Query("SELECT * FROM recipe WHERE id = :id") fun one(id: Long): Flow<RecipeWithParts?>
    @Upsert suspend fun upsert(recipe: RecipeEntity): Long
    @Query("DELETE FROM recipe WHERE id = :id") suspend fun delete(id: Long)
    @Query("UPDATE recipe SET favorite = :favorite WHERE id = :id") suspend fun setFavorite(id: Long, favorite: Boolean)
    @Query("SELECT count(*) FROM recipe") suspend fun count(): Int
    /** Photos des recettes et du carnet. */
    @Query("SELECT photo FROM recipe WHERE photo IS NOT NULL UNION SELECT photo FROM cooked WHERE photo IS NOT NULL") suspend fun photos(): List<String>

    @Query("DELETE FROM recipe_ingredient WHERE recipe_id = :id") suspend fun clearLines(id: Long)
    @Insert suspend fun insertLines(lines: List<RecipeIngredientEntity>)
    @Query("DELETE FROM recipe_tag WHERE recipe_id = :id") suspend fun clearTags(id: Long)
    @Insert suspend fun insertTags(links: List<RecipeTagEntity>)

    @Query("SELECT * FROM ingredient") fun ingredients(): Flow<List<IngredientEntity>>
    @Query("SELECT * FROM ingredient") suspend fun ingredientsNow(): List<IngredientEntity>
    @Upsert suspend fun upsert(ingredient: IngredientEntity): Long
    @Query("SELECT * FROM tag") fun tags(): Flow<List<TagEntity>>
    @Query("SELECT * FROM tag") suspend fun tagsNow(): List<TagEntity>
    @Insert suspend fun insert(tag: TagEntity): Long
}

@Dao
interface PlanningDao {
    @Query("SELECT * FROM planned_meal WHERE date BETWEEN :from AND :to ORDER BY date, id")
    fun meals(from: LocalDate, to: LocalDate): Flow<List<PlannedMealEntity>>
    @Insert suspend fun insert(meals: List<PlannedMealEntity>)
    @Query("UPDATE planned_meal SET servings = :servings WHERE id = :id") suspend fun setServings(id: Long, servings: Int)
    @Query("DELETE FROM planned_meal WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM planned_meal WHERE recipe_id = :recipeId") suspend fun ofRecipe(recipeId: Long): List<PlannedMealEntity>
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM cooked WHERE recipe_id = :recipeId ORDER BY at DESC, id DESC") fun of(recipeId: Long): Flow<List<CookedEntity>>
    @Query("SELECT * FROM cooked") fun all(): Flow<List<CookedEntity>>
    @Query("SELECT * FROM cooked WHERE recipe_id = :recipeId") suspend fun ofNow(recipeId: Long): List<CookedEntity>
    @Upsert suspend fun upsert(entries: List<CookedEntity>)
    @Query("DELETE FROM cooked WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_item") fun all(): Flow<List<ShoppingItemEntity>>
    @Query("SELECT * FROM shopping_item") suspend fun now(): List<ShoppingItemEntity>
    @Insert suspend fun insert(items: List<ShoppingItemEntity>)
    @Query("UPDATE shopping_item SET checked = :checked WHERE id = :id") suspend fun setChecked(id: Long, checked: Boolean)
    @Query("DELETE FROM shopping_item WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM shopping_item WHERE manual = 0") suspend fun clearComputed()
    @Query("DELETE FROM shopping_item") suspend fun clearItems()

    @Query("SELECT * FROM shopping_dish") fun dishes(): Flow<List<ShoppingDishEntity>>
    @Query("SELECT * FROM shopping_dish") suspend fun dishesNow(): List<ShoppingDishEntity>
    @Insert suspend fun insertDishes(dishes: List<ShoppingDishEntity>)
    @Query("DELETE FROM shopping_dish WHERE recipe_id = :recipeId AND meal_id IS NULL") suspend fun removeDish(recipeId: Long)
    @Query("DELETE FROM shopping_dish WHERE meal_id IN (:mealIds)") suspend fun removeMeals(mealIds: List<Long>)
    @Query("DELETE FROM shopping_dish") suspend fun clearDishes()
}

class Converters {
    @TypeConverter fun toText(date: LocalDate): String = date.toString()
    @TypeConverter fun toDate(text: String): LocalDate = LocalDate.parse(text)
}

@Database(
    entities = [
        RecipeEntity::class, IngredientEntity::class, RecipeIngredientEntity::class, TagEntity::class, RecipeTagEntity::class,
        PlannedMealEntity::class, ShoppingItemEntity::class, ShoppingDishEntity::class, CookedEntity::class,
    ],
    version = PopoteDatabase.VERSION,
)
@TypeConverters(Converters::class)
abstract class PopoteDatabase : RoomDatabase() {
    abstract fun recipes(): RecipeDao
    abstract fun planning(): PlanningDao
    abstract fun shopping(): ShoppingDao
    abstract fun journal(): JournalDao

    companion object {
        const val NAME = "popote.db"

        /** Version du schéma ; une sauvegarde plus récente ne se restaure pas. */
        const val VERSION = 1

        fun open(context: Context): PopoteDatabase = Room.databaseBuilder(context, PopoteDatabase::class.java, NAME).build()
    }
}
