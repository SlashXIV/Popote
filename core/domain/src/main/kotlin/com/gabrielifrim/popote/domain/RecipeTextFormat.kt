package com.gabrielifrim.popote.domain

data class TextImport(val recipe: Recipe, val warnings: List<ImportWarning>)

/** Ce que l'import n'a pas pu reprendre tel quel ; [line] vaut 0 pour un manque global. */
data class ImportWarning(val kind: ImportWarningKind, val line: Int, val value: String)

enum class ImportWarningKind {
    MISSING_TITLE, MISSING_SERVINGS, BAD_SERVINGS, BAD_DURATION, BAD_QUANTITY,
    UNKNOWN_UNIT, UNKNOWN_AISLE, NO_INGREDIENTS, NO_STEPS,
}

/**
 * Une recette au format texte de Popote (import par IA, partage) : lisible, tolérant, sans JSON.
 *
 *     # Crêpes de la Chandeleur
 *     Portions : 4
 *     Préparation : 10 min
 *     Tags : Dessert, Rapide
 *     ## Ingrédients
 *     - 250 g | Farine | Épicerie
 *     ## Étapes
 *     1. Verser la farine dans un saladier…
 *     ## Notes
 *     Moins de sucre la prochaine fois.
 *
 * [write] puis [parse] rend la même recette.
 */
object RecipeTextFormat {
    const val DEFAULT_SERVINGS = 2

    private enum class Section { HEADER, INGREDIENTS, STEPS, NOTES }

    fun parse(text: String?): TextImport = Reader().read(text.orEmpty().lines())

    /** Plusieurs recettes à la suite, chacune ouverte par « # Titre ». Les numéros de ligne restent ceux du texte entier. */
    fun parseMany(text: String?): List<TextImport> {
        val lines = text.orEmpty().lines()
        val starts = lines.indices.filter { i -> lines[i].trim().let { it.startsWith("#") && !it.startsWith("##") } }
        return starts.mapIndexed { k, start ->
            val import = Reader().read(lines.subList(start, starts.getOrElse(k + 1) { lines.size }))
            import.copy(warnings = import.warnings.map { if (it.line == 0) it else it.copy(line = it.line + start) })
        }
    }

    fun write(recipe: Recipe): String = buildString {
        appendLine("# ${recipe.title}")
        appendLine("Portions : ${recipe.servings}")
        recipe.prepMinutes?.let { appendLine("Préparation : $it min") }
        recipe.cookMinutes?.let { appendLine("Cuisson : $it min") }
        if (recipe.tags.isNotEmpty()) appendLine("Tags : ${recipe.tags.joinToString(", ")}")

        appendLine().appendLine("## Ingrédients")
        for (i in recipe.ingredients) {
            val amount = listOfNotNull(i.quantity.takeIf { it > 0 }?.let(::formatNumber), i.unit?.takeIf { it.isNotBlank() }).joinToString(" ")
            appendLine("- $amount | ${i.name} | ${i.aisle}".replace("-  |", "- |"))
        }

        appendLine().appendLine("## Étapes")
        recipe.steps.forEachIndexed { i, step -> appendLine("${i + 1}. $step") }

        if (!recipe.notes.isNullOrBlank()) appendLine().appendLine("## Notes").appendLine(recipe.notes)
    }.trimEnd() + "\n"

    private val FRACTIONS = mapOf('½' to 0.5, '¼' to 0.25, '¾' to 0.75, '⅓' to 1.0 / 3, '⅔' to 2.0 / 3, '⅛' to 0.125)
    private val THOUSANDS = Regex("""(?<=\d)$SPACE+(?=\d{3}(?!\d))""")
    private val SPACES = Regex("$SPACE+")

    /** « 1,5 », « 1/2 », « 1 ½ », « 1 000 » ; `null` si ce n'est pas une quantité. Partagé avec le formulaire. */
    fun readNumber(text: String): Double? {
        val spaced = FRACTIONS.keys.fold(text.replace(THOUSANDS, "")) { t, f -> t.replace(f.toString(), " $f") } // « 1½ » → « 1 ½ »
        return spaced.split(SPACES).filter { it.isNotEmpty() }.sumOf { token ->
            val parts = token.split('/')
            when {
                token.length == 1 && token[0] in FRACTIONS -> FRACTIONS.getValue(token[0])
                parts.size == 2 -> (decimal(parts[0]) ?: return null) / (decimal(parts[1])?.takeIf { it != 0.0 } ?: return null)
                else -> decimal(token) ?: return null
            }
        }.takeIf { it > 0 }
    }

    private val DECIMAL = Regex("""\d+(?:[.,]\d*)?|[.,]\d+""")
    private fun decimal(token: String) = token.takeIf(DECIMAL::matches)?.replace(',', '.')?.toDoubleOrNull()

    private val AND = Regex("""\bet\b""")
    private val IGNORED = Regex("""[\s\u00A0\u2009\u202F.]""")

    /** Clé de comparaison : « c. à soupe » = « càsoupe », « Fruits et légumes » = « fruits & légumes ». */
    private fun key(text: String) = fold(text).replace(AND, "&").replace(IGNORED, "")

    private val UNIT_KEYS: Map<String, String> = buildMap {
        for (unit in RecipeVocabulary.units) { put(key(unit), unit); put(key(unit) + "s", unit) }
        fun add(unit: String, vararg synonyms: String) = synonyms.forEach { put(key(it), unit) }
        add("g", "gr", "gramme", "grammes")
        add("kg", "kilo", "kilos", "kilogramme", "kilogrammes")
        add("ml", "millilitre", "millilitres")
        add("cl", "centilitre", "centilitres")
        add("L", "litre", "litres")
        add("c. à soupe", "cs", "càs", "cuillère à soupe", "cuillères à soupe", "tbsp")
        add("c. à café", "cc", "càc", "cuillère à café", "cuillères à café", "tsp")
        add("pièce", "pc", "pcs", "unité", "unités")
    }

    private val AISLE_KEYS: Map<String, String> = buildMap {
        for (aisle in RecipeVocabulary.aisles) put(key(aisle), aisle)
        fun add(aisle: String, vararg synonyms: String) = synonyms.forEach { put(key(it), aisle) }
        add("Fruits & légumes", "fruits", "légumes", "primeur")
        add("Crèmerie", "produits laitiers", "frais", "produits frais")
        add("Viande & poisson", "viande", "poisson", "boucherie", "poissonnerie")
    }

    private val BULLET = Regex("""^(?:[-*•]|\d+$SPACE*[.)](?!\d))$SPACE*""")
    private val DURATION = Regex("""(?:(\d+)$SPACE*h(?:eures?)?)?$SPACE*(?:(\d+)$SPACE*(?:min(?:utes?)?\.?)?)?""", RegexOption.IGNORE_CASE)

    private class Reader {
        private val warnings = mutableListOf<ImportWarning>()
        private var title = ""
        private var servings: Int? = null
        private var prep: Int? = null
        private var cook: Int? = null
        private val tags = mutableListOf<String>()
        private val ingredients = mutableListOf<IngredientLine>()
        private val steps = mutableListOf<String>()
        private val notes = mutableListOf<String>()

        private fun warn(kind: ImportWarningKind, line: Int = 0, value: String = "") { warnings += ImportWarning(kind, line, value) }

        fun read(lines: List<String>): TextImport {
            var section = Section.HEADER
            lines.forEachIndexed { i, raw ->
                val line = raw.trim()
                val found = section(line)
                when {
                    line.startsWith("```") -> Unit // bloc de code autour de la réponse d'une IA
                    line.isEmpty() -> if (section == Section.NOTES && notes.isNotEmpty()) notes += ""
                    found != null -> section = found
                    line.startsWith("##") -> { section = Section.NOTES; notes += line.trimStart('#').trim() } // titre inconnu
                    line.startsWith("#") -> { section = Section.HEADER; title = line.trimStart('#').trim() }
                    else -> when (section) {
                        Section.HEADER -> readField(line, i + 1)
                        Section.INGREDIENTS -> readIngredient(line, i + 1)?.let { ingredients += it }
                        Section.STEPS -> steps += line.replaceFirst(BULLET, "")
                        Section.NOTES -> notes += line
                    }
                }
            }
            if (title.isEmpty()) warn(ImportWarningKind.MISSING_TITLE)
            if (servings == null) warn(ImportWarningKind.MISSING_SERVINGS)
            if (ingredients.isEmpty()) warn(ImportWarningKind.NO_INGREDIENTS)
            val stepList = StepParser.parse(steps.joinToString("\n"))
            if (stepList.isEmpty()) warn(ImportWarningKind.NO_STEPS)
            val noteText = notes.joinToString("\n").trim().ifEmpty { null }
            return TextImport(Recipe(title, servings ?: DEFAULT_SERVINGS, prep, cook, tags, ingredients, stepList, noteText), warnings)
        }

        // « ## Ingrédients », « Étapes : », « ## Préparation » (en titre, pas « Préparation : 10 min »).
        private fun section(line: String): Section? {
            if (!line.startsWith("##") && !line.endsWith(":")) return null
            return when (key(line.trimStart('#').trimEnd(':'))) {
                "ingredients" -> Section.INGREDIENTS
                "etapes", "preparation", "instructions" -> Section.STEPS
                "notes", "note" -> Section.NOTES
                else -> null
            }
        }

        private fun readField(line: String, number: Int) {
            val colon = line.indexOf(':')
            if (colon <= 0) return // phrase d'introduction d'une IA : ignorée
            val value = line.substring(colon + 1).trim()
            when (key(line.substring(0, colon))) {
                "portions", "portion", "personnes", "parts" -> {
                    val n = Regex("""\d+""").find(value)?.value?.toIntOrNull()?.takeIf { it > 0 }
                    if (n != null) servings = n else warn(ImportWarningKind.BAD_SERVINGS, number, value)
                }
                "preparation", "prepa", "tempsdepreparation" -> prep = readMinutes(value, number)
                "cuisson", "tempsdecuisson" -> cook = readMinutes(value, number)
                "tags", "tag", "etiquettes" -> value.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
                    .forEach { tag -> if (tags.none { it.equals(tag, ignoreCase = true) }) tags += tag }
            }
        }

        // « 10 min », « 1 h 30 », « 1h30 », « 2 heures », « 45 » (minutes).
        private fun readMinutes(value: String, number: Int): Int? {
            val (hours, minutes) = DURATION.matchEntire(value)?.destructured?.let { (h, m) -> h to m } ?: ("" to "")
            if (hours.isEmpty() && minutes.isEmpty()) { warn(ImportWarningKind.BAD_DURATION, number, value); return null }
            // Une valeur trop longue pour un entier est traitée comme illisible, pas comme un plantage.
            val total = (hours.ifEmpty { "0" }.toIntOrNull() ?: 0) * 60 + (minutes.ifEmpty { "0" }.toIntOrNull() ?: 0)
            return total.takeIf { it > 0 }
        }

        // « - 250 g | Farine | Épicerie » ; sans « | », toute la ligne est le nom.
        private fun readIngredient(line: String, number: Int): IngredientLine? {
            val parts = line.replaceFirst(BULLET, "").split('|').map { it.trim() }
            val (amount, name) = if (parts.size >= 2) parts[0] to parts[1] else "" to parts[0]
            if (name.isEmpty()) return null
            val (quantity, unit) = readAmount(amount, number)
            val aisle = parts.getOrNull(2)?.takeIf { it.isNotEmpty() }?.let { readAisle(it, number) } ?: RecipeVocabulary.DEFAULT_AISLE
            return IngredientLine(name, quantity, unit, aisle)
        }

        // « 250 g », « 1 ½ c. à soupe », « 3/4 », « pincée » (sans nombre).
        private fun readAmount(amount: String, number: Int): Pair<Double, String?> {
            val digits = amount.takeWhile { it.isDigit() || it.isWhitespace() || it in ",./" || it in FRACTIONS }
            var quantity = 0.0
            if (digits.isNotBlank()) readNumber(digits)?.let { quantity = it } ?: warn(ImportWarningKind.BAD_QUANTITY, number, amount)
            return quantity to readUnit(amount.substring(digits.length).trim(), number)
        }

        private fun readUnit(unit: String, number: Int): String? {
            if (unit.isEmpty()) return null
            UNIT_KEYS[key(unit)]?.let { return it }
            warn(ImportWarningKind.UNKNOWN_UNIT, number, unit) // gardée telle quelle
            return unit
        }

        private fun readAisle(aisle: String, number: Int): String =
            AISLE_KEYS[key(aisle)] ?: RecipeVocabulary.DEFAULT_AISLE.also { warn(ImportWarningKind.UNKNOWN_AISLE, number, aisle) }
    }
}
