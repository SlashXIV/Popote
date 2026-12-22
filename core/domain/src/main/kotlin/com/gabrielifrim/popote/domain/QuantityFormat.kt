package com.gabrielifrim.popote.domain

/** Quantités à l'écran (« 4 pièces », « 0,5 L ») et pour TalkBack (« 200 grammes »). */
object QuantityFormat {
    private const val NBSP = "\u00A0"

    // Unités qui prennent un « s » ; les abréviations restent invariables.
    private val countable = setOf("pièce", "pincée", "gousse", "tranche", "sachet")

    private val spoken = mapOf(
        "g" to ("gramme" to "grammes"), "kg" to ("kilogramme" to "kilogrammes"),
        "ml" to ("millilitre" to "millilitres"), "cl" to ("centilitre" to "centilitres"), "L" to ("litre" to "litres"),
        "c. à soupe" to ("cuillère à soupe" to "cuillères à soupe"), "c. à café" to ("cuillère à café" to "cuillères à café"),
    )

    // En français, le pluriel commence à 2 (« 1,5 pièce »).
    private fun plural(quantity: Double) = quantity >= 2

    private fun unit(quantity: Double, unit: String?) = when {
        unit.isNullOrBlank() -> ""
        plural(quantity) && unit in countable -> unit + "s"
        else -> unit
    }

    /** Vide si la quantité n'est pas précisée. L'espace insécable garde « 250 » et « g » ensemble. */
    fun label(quantity: Double, unit: String?): String =
        if (quantity <= 0) "" else listOf(formatNumber(quantity), unit(quantity, unit)).filter { it.isNotEmpty() }.joinToString(NBSP)

    fun spokenLabel(quantity: Double, unit: String?): String {
        if (quantity <= 0) return ""
        val word = spoken[unit]?.let { (one, many) -> if (plural(quantity)) many else one } ?: unit(quantity, unit)
        return "${formatNumber(quantity)} $word".trim()
    }

    /** « 04:59 », puis « 1:30:00 » à partir d'une heure. */
    fun countdown(seconds: Int): String {
        val (m, s) = seconds / 60 to seconds % 60
        return if (m < 60) "%02d:%02d".format(m, s) else "%d:%02d:%02d".format(m / 60, m % 60, s)
    }
}
