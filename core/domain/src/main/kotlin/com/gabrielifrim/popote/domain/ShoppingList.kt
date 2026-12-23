package com.gabrielifrim.popote.domain

/** Un besoin d'ingrédient, déjà mis aux portions voulues. [origin] : le plat qui le demande. */
data class ShoppingNeed(val name: String, val aisle: String?, val quantity: Double, val unit: String?, val origin: String)

data class ShoppingLine(val name: String, val aisle: String, val quantity: Double, val unit: String?, val origins: List<String>)

object ShoppingList {
    // Unité → (famille, combien elle vaut dans la plus petite).
    private val families = mapOf("g" to ("masse" to 1.0), "kg" to ("masse" to 1000.0), "ml" to ("volume" to 1.0), "cl" to ("volume" to 10.0), "L" to ("volume" to 1000.0))

    /** Un même ingrédient en g et en kg (ou ml, cl et L) tient sur une ligne ; « 2 pièces » et « 200 g » restent séparés. */
    fun build(needs: List<ShoppingNeed>): List<ShoppingLine> = needs
        .groupBy { Triple(fold(it.name), it.aisle, families[it.unit]?.first ?: it.unit.orEmpty()) }
        .map { (_, group) ->
            val (quantity, unit) = sum(group)
            ShoppingLine(
                name = group.first().name,
                aisle = group.first().aisle ?: RecipeVocabulary.DEFAULT_AISLE,
                quantity = quantity,
                unit = unit,
                origins = group.map { it.origin }.distinct(),
            )
        }
        .sortedWith(compareBy(frenchOrder, ShoppingLine::aisle).thenBy(frenchOrder, ShoppingLine::name))

    /** Ce qu'on a déjà ([have]) suffit-il à ce qu'il faut ([need]) ? Unités incomparables : non. */
    fun covers(have: Double, haveUnit: String?, need: Double, needUnit: String?): Boolean {
        val (family, factor) = families[haveUnit] ?: (haveUnit.orEmpty() to 1.0)
        val (needFamily, needFactor) = families[needUnit] ?: (needUnit.orEmpty() to 1.0)
        return family == needFamily && need * needFactor <= have * factor + 1e-6
    }

    /**
     * Les plats d'un article, retrouvés dans ses origines écrites (« Curry, Riz, pois et thym »). Un titre peut contenir une
     * virgule : le plus long gagne. Un plat renommé depuis garde le nom écrit, sans recette.
     */
    fun dishes(origins: String, recipes: List<Recipe>): List<Pair<String, Recipe?>> = buildList {
        val longestFirst = recipes.sortedByDescending { it.title.length }
        var rest = origins
        while (rest.isNotEmpty()) {
            val recipe = longestFirst.firstOrNull { rest == it.title || rest.startsWith("${it.title}, ") }
            val title = recipe?.title ?: rest.substringBefore(", ")
            add(title to recipe)
            rest = rest.removePrefix(title).removePrefix(", ")
        }
    }

    private val linkWord = Regex(""" (?:(?:de|du|des|à|au|aux|en|et|avec|sans|sur|façon|pour) |d['’])""", RegexOption.IGNORE_CASE)

    /** « Curry de pois chiches » se reconnaît à « Curry » dans une liste serrée. */
    internal fun shortTitle(title: String): String = title.split(linkWord, 2).first()

    /** Le nom court de chaque plat. Deux tartes gardent leur titre entier : « Tarte » ne dirait pas laquelle. */
    fun shortTitles(titles: List<String>): Map<String, String> {
        val count = titles.distinct().groupingBy(::shortTitle).eachCount()
        return titles.associateWith { title -> shortTitle(title).takeIf { count[it] == 1 } ?: title }
    }

    private fun sum(group: List<ShoppingNeed>): Pair<Double, String?> {
        val (family, _) = families[group.first().unit] ?: return group.sumOf { it.quantity } to group.first().unit
        val total = group.sumOf { it.quantity * families.getValue(it.unit!!).second }
        val smallest = group.map { it.unit!! }.minBy { families.getValue(it).second }
        val unit = if (total >= 1000) (if (family == "masse") "kg" else "L") else smallest
        return total / families.getValue(unit).second to unit
    }
}
