package com.gabrielifrim.popote.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.LocalDate

@Entity(tableName = "recipe")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val instructions: String,
    val servings: Int,
    @ColumnInfo(name = "prep_minutes") val prepMinutes: Int?,
    @ColumnInfo(name = "cook_minutes") val cookMinutes: Int?,
    val photo: String?,
    val favorite: Boolean,
    val notes: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** Le catalogue : un ingrédient et son rayon, partagés par toutes les recettes. */
@Entity(tableName = "ingredient", indices = [Index("name", unique = true)])
data class IngredientEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val aisle: String)

@Entity(
    tableName = "recipe_ingredient",
    foreignKeys = [
        ForeignKey(RecipeEntity::class, ["id"], ["recipe_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(IngredientEntity::class, ["id"], ["ingredient_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("recipe_id"), Index("ingredient_id")],
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "recipe_id") val recipeId: Long,
    @ColumnInfo(name = "ingredient_id") val ingredientId: Long,
    val position: Int,
    val quantity: Double,
    val unit: String?,
)

@Entity(tableName = "tag", indices = [Index("name", unique = true)])
data class TagEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(
    tableName = "recipe_tag",
    primaryKeys = ["recipe_id", "tag_id"],
    foreignKeys = [
        ForeignKey(RecipeEntity::class, ["id"], ["recipe_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TagEntity::class, ["id"], ["tag_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tag_id")],
)
data class RecipeTagEntity(@ColumnInfo(name = "recipe_id") val recipeId: Long, @ColumnInfo(name = "tag_id") val tagId: Long)

@Entity(
    tableName = "planned_meal",
    foreignKeys = [ForeignKey(RecipeEntity::class, ["id"], ["recipe_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("recipe_id"), Index("date")],
)
data class PlannedMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    @ColumnInfo(name = "recipe_id") val recipeId: Long,
    val servings: Int,
)

/** Le carnet : un plat servi, à [at], avec une remarque et une photo si on veut. */
@Entity(
    tableName = "cooked",
    foreignKeys = [ForeignKey(RecipeEntity::class, ["id"], ["recipe_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("recipe_id")],
)
data class CookedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "recipe_id") val recipeId: Long,
    val at: Long,
    val servings: Int,
    val note: String?,
    val photo: String?,
)

/** Un plat dont les ingrédients sont dans la liste de courses ; [mealId] : le repas prévu d'où il vient. */
@Entity(
    tableName = "shopping_dish",
    foreignKeys = [ForeignKey(RecipeEntity::class, ["id"], ["recipe_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("recipe_id"), Index("meal_id", unique = true)],
)
data class ShoppingDishEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "recipe_id") val recipeId: Long,
    val servings: Int,
    @ColumnInfo(name = "meal_id") val mealId: Long?,
)

/** Un article de la liste de courses. [origins] : les plats qui le demandent ; [manual] : ajouté à la main, sans plat. */
@Entity(tableName = "shopping_item")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val aisle: String,
    val quantity: Double,
    val unit: String?,
    val checked: Boolean,
    val manual: Boolean,
    val origins: String,
)

data class LineWithIngredient(
    @Embedded val line: RecipeIngredientEntity,
    @Relation(parentColumn = "ingredient_id", entityColumn = "id") val ingredient: IngredientEntity,
)

data class TagOfRecipe(
    @Embedded val link: RecipeTagEntity,
    @Relation(parentColumn = "tag_id", entityColumn = "id") val tag: TagEntity,
)

data class RecipeWithParts(
    @Embedded val recipe: RecipeEntity,
    @Relation(entity = RecipeIngredientEntity::class, parentColumn = "id", entityColumn = "recipe_id") val lines: List<LineWithIngredient>,
    @Relation(entity = RecipeTagEntity::class, parentColumn = "id", entityColumn = "recipe_id") val tags: List<TagOfRecipe>,
)
