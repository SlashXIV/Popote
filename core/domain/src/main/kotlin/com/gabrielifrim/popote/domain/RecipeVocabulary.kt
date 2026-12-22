package com.gabrielifrim.popote.domain

/** Unités et rayons proposés à la saisie, donnés à une IA et reconnus à l'import : une seule source. */
object RecipeVocabulary {
    val units = listOf(
        "g", "kg", "ml", "cl", "L",
        "c. à soupe", "c. à café",
        "pièce", "pincée", "gousse", "tranche", "sachet",
    )

    val aisles = listOf("Fruits & légumes", "Crèmerie", "Épicerie", "Viande & poisson", "Surgelés", "Divers")

    const val DEFAULT_AISLE = "Divers"
}
