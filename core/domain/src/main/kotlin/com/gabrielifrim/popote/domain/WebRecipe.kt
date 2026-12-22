package com.gabrielifrim.popote.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Lit la recette qu'une page web publie pour les moteurs de recherche (schema.org/Recipe, en JSON-LD). */
object WebRecipe {
    private val SCRIPT = Regex("""<script\b[^>]*application/ld\+json[^>]*>(.*?)</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    /** `null` si la page ne contient pas de recette lisible. La plus complète gagne : les autres sont des aperçus. */
    fun parse(html: String): Recipe? = SCRIPT.findAll(html).mapNotNull { read(it.groupValues[1]) }.flatMap(::recipes).map(::toRecipe)
        .filter { it.title.isNotEmpty() && (it.ingredients.isNotEmpty() || it.steps.isNotEmpty()) }
        .maxByOrNull { it.ingredients.size + it.steps.size }

    /** Un bloc abîmé n'empêche pas de lire les autres ; des sauts de ligne bruts dans un texte sont tolérés. */
    private fun read(raw: String): JsonElement? {
        val text = raw.trim().removePrefix("<!--").removeSuffix("-->").removePrefix("//<![CDATA[").removeSuffix("//]]>").trim().trimEnd(';')
        return runCatching { json.parseToJsonElement(text) }.getOrNull() ?: runCatching { json.parseToJsonElement(text.map { if (it < ' ') ' ' else it }.joinToString("")) }.getOrNull()
    }

    private fun recipes(node: JsonElement): List<JsonObject> = when (node) {
        is JsonArray -> node.flatMap(::recipes)
        is JsonObject -> if (texts(node["@type"]).any { it.substringAfterLast('/').substringAfterLast(':').equals("Recipe", ignoreCase = true) }) listOf(node) else node.values.filter { it is JsonObject || it is JsonArray }.flatMap(::recipes)
        else -> emptyList()
    }

    private fun toRecipe(node: JsonObject): Recipe {
        val prep = minutes(node["prepTime"])
        val total = minutes(node["totalTime"])
        val cook = minutes(node["cookTime"]) ?: total?.minus(prep ?: 0)?.takeIf { it > 0 }
        val ingredients = texts(node["recipeIngredient"] ?: node["ingredients"]).flatMap { it.lines() }.filter { it.isNotBlank() }.map(::readIngredient).filter { it.name.isNotEmpty() }
        val servings = texts(node["recipeYield"]).firstNotNullOfOrNull { Regex("""\d+""").find(it)?.value?.toIntOrNull() }?.takeIf { it in 1..50 }
        return Recipe(texts(node["name"]).firstOrNull().orEmpty(), servings ?: 4, prep, cook, emptyList(), ingredients, steps(node["recipeInstructions"]), null)
    }

    /** Texte, liste de textes, étapes (`HowToStep`) ou parties (`HowToSection`), selon le site. */
    private fun steps(node: JsonElement?): List<String> = when (node) {
        null, JsonNull -> emptyList()
        is JsonArray -> node.flatMap(::steps)
        is JsonObject -> node["itemListElement"]?.let(::steps) ?: texts(node["text"]).ifEmpty { texts(node["name"]) }.flatMap(StepParser::parse)
        is JsonPrimitive -> StepParser.parse(clean(node.content))
    }

    /** Les textes d'une valeur, qu'elle soit seule, en liste ou dans un objet (`name`, `value`, `text`). */
    private fun texts(node: JsonElement?): List<String> = when (node) {
        null, JsonNull -> emptyList()
        is JsonArray -> node.flatMap(::texts)
        is JsonObject -> node["itemListElement"]?.let(::texts) ?: listOf("name", "value", "text").firstNotNullOfOrNull { key -> texts(node[key]).ifEmpty { null } }.orEmpty()
        is JsonPrimitive -> listOf(clean(node.content)).filter { it.isNotEmpty() }
    }

    private val ISO = Regex("""P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:[\d.]+S)?)?""", RegexOption.IGNORE_CASE)

    private fun minutes(node: JsonElement?): Int? = texts(node).firstOrNull()?.let { text ->
        val (d, h, m) = ISO.matchEntire(text.trim())?.destructured ?: return@let StepReader.durations(text).firstOrNull()?.let { it.seconds / 60 }
        listOf(d to 1440, h to 60, m to 1).sumOf { (n, factor) -> (n.toIntOrNull() ?: 0) * factor }
    }?.takeIf { it in 1..14 * 1440 }

    private val TAG = Regex("<[^>]+>")
    private val BREAK = Regex("""<br\s*/?>|</p>|</li>""", RegexOption.IGNORE_CASE)
    private val ENTITY = Regex("""&(#x?[0-9a-f]+|[a-z]+[0-9]*);""", RegexOption.IGNORE_CASE)
    private val NAMED = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "rsquo" to "’", "lsquo" to "‘", "laquo" to "«", "raquo" to "»", "hellip" to "…", "ndash" to "–", "mdash" to "—", "deg" to "°",
        "eacute" to "é", "egrave" to "è", "ecirc" to "ê", "euml" to "ë", "agrave" to "à", "acirc" to "â", "ccedil" to "ç", "ocirc" to "ô", "ucirc" to "û", "ugrave" to "ù", "icirc" to "î", "iuml" to "ï", "oelig" to "œ",
        "Eacute" to "É", "Egrave" to "È", "Agrave" to "À", "Ccedil" to "Ç", "OElig" to "Œ", "frac12" to "½", "frac14" to "¼", "frac34" to "¾",
    )

    private fun decode(text: String) = ENTITY.replace(text) { m ->
        val e = m.groupValues[1]
        val code = when { e.startsWith("#x", true) -> e.drop(2).toIntOrNull(16); e.startsWith("#") -> e.drop(1).toIntOrNull(); else -> null }
        if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else NAMED[e] ?: m.value
    }

    /** Certains sites encodent deux fois (« &amp;eacute; »). */
    private fun clean(text: String) = decode(decode(text)).replace(BREAK, "\n").replace(TAG, "").replace(Regex("""[ \t\u00A0\u202F]+"""), " ").lines().joinToString("\n") { it.trim() }.trim()

    private const val OF = """(?:d['’]\s*|(?:de|du|des)\s+(?:la\s+|l['’]\s*)?)?"""
    private val AMOUNT = Regex("""^((?:\d+[.,/]?\d*|[½¼¾⅓⅔⅛])(?:\s+(?:\d+/\d+|[½¼¾⅓⅔⅛]|\d{3}(?!\d)))?[½¼¾⅓⅔⅛]?)\s*(.*)$""")
    private val UNIT = Regex(
        """^(kilogrammes?|kilos?|kg|grammes?|gr|g|millilitres?|ml|centilitres?|cl|décilitres?|dl|litres?|l|cuill[èe]res?\s+(?:à|a)\s+(?:soupe|caf[ée])|c(?:uil)?\.?\s*(?:à|a)\s*(?:soupe|s|caf[ée]|c)\.?|càs|càc|cs|cc|pinc[ée]es?|gousses?|tranches?|sachets?|pi[èe]ces?)(?![\p{L}])\.?\s*$OF""",
        RegexOption.IGNORE_CASE,
    )

    /** « 250 g de farine », « 2 gousses d'ail », « 1/2 oignon » : quantité, unité et nom séparés. */
    fun readIngredient(text: String): IngredientLine {
        val sentence = text.trim().trimStart('-', '•', '*', ' ')
        val amount = AMOUNT.matchEntire(sentence)
        var quantity = amount?.groupValues?.get(1)?.let(RecipeTextFormat::readNumber) ?: 0.0
        var rest = if (quantity > 0) amount!!.groupValues[2] else sentence
        val found = UNIT.find(rest)
        var unit: String? = null
        if (found != null && (quantity > 0 || fold(found.groupValues[1]).startsWith("pince"))) {
            rest = rest.substring(found.range.last + 1)
            unit = unit(fold(found.groupValues[1]))
            if (unit == "dl") { unit = "cl"; quantity *= 10 }
        }
        val name = capitalizeFirst(rest.trim().trimEnd('.', ',').replace(Regex("""^$OF""", RegexOption.IGNORE_CASE), "").ifEmpty { sentence })
        return IngredientLine(name, quantity, unit, Aisles.guess(name))
    }

    private fun unit(found: String): String = when {
        found.startsWith("kilo") || found == "kg" -> "kg"
        found.startsWith("g") && !found.startsWith("gousse") -> "g"
        found.startsWith("mill") || found == "ml" -> "ml"
        found.startsWith("cent") || found == "cl" -> "cl"
        found.startsWith("dec") || found == "dl" -> "dl"
        found == "l" || found.startsWith("lit") -> "L"
        found.startsWith("pince") -> "pincée"
        found.startsWith("gousse") -> "gousse"
        found.startsWith("tranche") -> "tranche"
        found.startsWith("sachet") -> "sachet"
        found.startsWith("piece") -> "pièce"
        // Il ne reste que les cuillères : « càs », « cs », « c. à soupe »… contre « càc », « cc », « c. à café ».
        found.trimEnd('.').endsWith("c") || "caf" in found -> "c. à café"
        else -> "c. à soupe"
    }
}
