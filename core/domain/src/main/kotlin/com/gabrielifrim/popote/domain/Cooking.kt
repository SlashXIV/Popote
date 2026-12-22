package com.gabrielifrim.popote.domain

/** Une durée trouvée dans le texte d'une étape : sa place, et ses minutes. */
data class StepDuration(val range: IntRange, val seconds: Int)

/** Ce qu'une étape utilise. [shared] : l'ingrédient sert aussi à une autre étape, la quantité vaut pour toutes. */
data class StepIngredient(val line: IngredientLine, val shared: Boolean)

data class CookingStep(val text: String, val ingredients: List<StepIngredient>, val durations: List<StepDuration>)

/** Relie le texte des étapes aux ingrédients et aux durées, sans saisie en plus. */
object StepReader {
    /** Les étapes, avec les quantités pour [servings] portions. */
    fun read(recipe: Recipe, servings: Int = recipe.servings): List<CookingStep> {
        val lines = recipe.ingredients.map { it.copy(quantity = scale(it.quantity, recipe.servings, servings)) }
        val keys = lines.map { stems(it.name) }
        val cited = recipe.steps.map { step -> cited(step, keys).keys.toList() }
        val uses = cited.flatten().groupingBy { it }.eachCount()
        return recipe.steps.mapIndexed { i, step -> CookingStep(step, cited[i].map { StepIngredient(lines[it], uses.getValue(it) > 1) }, durations(step)) }
    }

    /** Les ingrédients qu'aucune étape ne cite : à montrer à part, plutôt que de les taire. */
    fun uncited(recipe: Recipe): List<IngredientLine> {
        val keys = recipe.ingredients.map { stems(it.name) }
        val used = recipe.steps.flatMapTo(HashSet()) { cited(it, keys).keys }
        return recipe.ingredients.filterIndexed { i, _ -> i !in used }
    }

    /** Où le texte cite un des ingrédients [names] : pour le montrer pendant la frappe. */
    fun citations(text: String, names: List<String>): List<IntRange> = cited(text, names.map(::stems)).values.flatten()

    // « Tomates cerises » est citée par « les tomates » ; « lait de coco » ne l'est pas par « huile de coco ».
    private fun cited(step: String, keys: List<List<String>>): Map<Int, List<IntRange>> {
        val words = words(step)
        // Le nom complet d'abord : « crème de coco » ne cite pas aussi « crème ».
        val taken = BooleanArray(words.size)
        val found = sortedMapOf<Int, MutableList<IntRange>>()
        fun take(ingredient: Int, from: Int, to: Int) {
            for (at in from..to) taken[at] = true
            found.getOrPut(ingredient) { mutableListOf() } += words[from].range.first..words[to].range.last
        }
        for ((i, key) in keys.withIndex().sortedByDescending { it.value.size }) {
            if (key.isEmpty()) continue
            for (at in words.indices) if (key.indices.all { words.getOrNull(at + it)?.stem == key[it] && !taken[at + it] }) take(i, at, at + key.lastIndex)
        }
        // Puis le premier mot seul, s'il ne désigne qu'un ingrédient de la recette.
        for ((i, key) in keys.withIndex()) {
            if (i in found || key.size < 2 || keys.count { it.firstOrNull() == key.first() } > 1) continue
            for (at in words.indices) if (words[at].stem == key.first() && !taken[at]) take(i, at, at)
        }
        return found
    }

    private class Word(val stem: String, val range: IntRange)

    private val WORD = Regex("""[\p{L}\p{M}\p{N}]+""")
    private val EMPTY_WORDS = setOf("de", "du", "des", "d", "la", "le", "les", "l", "a", "au", "aux", "en", "et")

    /** Mots utiles, sans accents ni pluriel. */
    private fun words(text: String): List<Word> = WORD.findAll(text).map { fold(it.value) to it.range }.filter { (word, _) -> word !in EMPTY_WORDS }
        .map { (word, range) -> Word(if (word.length > 3) word.trimEnd('s', 'x') else word, range) }.toList()

    private fun stems(text: String) = words(text).map { it.stem }

    // « 1 h 30 », « 1 heure et demie », « 5 minutes », « 10 à 15 min », « 30 secondes ».
    private val TIME = Regex(
        """(\d+)(?:$SPACE*(?:-|–|à|ou)$SPACE*(\d+))?$SPACE*(?:(h|heures?)\b(?:$SPACE*(\d{1,2})\b(?:$SPACE*(?:min(?:utes?)?|mn)\b)?|$SPACE+et$SPACE+(demie?|quart)\b)?|(min(?:utes?)?|mn)\b|(s|sec(?:ondes?)?)\b)""",
        RegexOption.IGNORE_CASE,
    )

    /** « 10 à 15 min » donne 10 : mieux vaut aller voir trop tôt que trop tard. */
    fun durations(text: String): List<StepDuration> = TIME.findAll(text).mapNotNull { m ->
        val (first, _, hours, extra, half, minutes) = m.destructured
        val n = first.toIntOrNull() ?: return@mapNotNull null
        val seconds = when {
            hours.isNotEmpty() -> n * 3600 + (extra.toIntOrNull() ?: 0) * 60 + when { half.startsWith("demi", true) -> 1800; half.isNotEmpty() -> 900; else -> 0 }
            minutes.isNotEmpty() -> n * 60
            else -> n
        }
        StepDuration(m.range, seconds).takeIf { seconds in 5..24 * 3600 }
    }.toList()
}
