package com.gabrielifrim.popote.domain

data class IngredientLine(val name: String, val quantity: Double, val unit: String?, val aisle: String)

/** Une recette, qu'elle vienne de la base, du formulaire ou d'un texte importé ([id] vaut alors 0). */
data class Recipe(
    val title: String,
    val servings: Int,
    val prepMinutes: Int?,
    val cookMinutes: Int?,
    val tags: List<String>,
    val ingredients: List<IngredientLine>,
    val steps: List<String>,
    val notes: String?,
    val favorite: Boolean = false,
    /** Nom du fichier dans le dossier de l'app, jamais un chemin : il change d'un téléphone à l'autre. */
    val photo: String? = null,
    val createdAt: Long = 0,
    val id: Long = 0,
) {
    /** Préparation + cuisson, ou `null` si aucune des deux n'est renseignée. */
    val totalMinutes: Int? get() = if (prepMinutes == null && cookMinutes == null) null else (prepMinutes ?: 0) + (cookMinutes ?: 0)
}

enum class RecipeSort { FAVORITES, RECENT, TITLE, TIME }

/** Recherche dans le titre et les ingrédients, filtre par tags (tous exigés), puis tri. */
fun browse(recipes: List<Recipe>, search: String = "", tags: Set<String> = emptySet(), sort: RecipeSort = RecipeSort.FAVORITES): List<Recipe> {
    val recent = compareByDescending(Recipe::createdAt)
    return recipes
        .filter { r -> r.tags.containsAll(tags) && (matches(r.title, search) || r.ingredients.any { matches(it.name, search) }) }
        .sortedWith(
            when (sort) {
                RecipeSort.FAVORITES -> compareByDescending(Recipe::favorite).then(recent)
                RecipeSort.RECENT -> recent
                RecipeSort.TITLE -> compareBy(frenchOrder, Recipe::title)
                RecipeSort.TIME -> compareBy(nullsLast(), Recipe::totalMinutes) // durée inconnue : pas « la plus rapide »
            },
        )
}
