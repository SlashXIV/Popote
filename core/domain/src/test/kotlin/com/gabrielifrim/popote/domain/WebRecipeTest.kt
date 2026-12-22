package com.gabrielifrim.popote.domain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** Formes relevées sur les grands sites français : `@graph`, entités HTML, étapes nommées, tableau racine, plusieurs blocs. */
class WebRecipeTest {
    private fun page(vararg blocks: String) = "<html><head><title>x</title>" + blocks.joinToString("") { """<script type="application/ld+json">$it</script>""" } + "</head><body></body></html>"

    @Test
    fun graphe_avec_etapes_detaillees() {
        val html = page(
            """{"@context":"https://schema.org","@graph":[{"@type":"WebPage","name":"Site"},{"@type":["Recipe"],"name":"Tarte aux pommes","recipeYield":"8 personnes","prepTime":"PT20M","cookTime":"PT1H5M",
            "recipeIngredient":["200 g de farine","100 g de beurre","4 pommes"],"recipeInstructions":[{"@type":"HowToStep","text":"Étaler la pâte."},{"@type":"HowToSection","name":"Garniture","itemListElement":[{"@type":"HowToStep","text":"Couper les pommes."},{"@type":"HowToStep","name":"Enfourner 35 minutes."}]}]}]}""",
        )
        assertThat(WebRecipe.parse(html)).isEqualTo(
            Recipe(
                "Tarte aux pommes", 8, 20, 65, emptyList(),
                listOf(IngredientLine("Farine", 200.0, "g", "Épicerie"), IngredientLine("Beurre", 100.0, "g", "Crèmerie"), IngredientLine("Pommes", 4.0, null, "Fruits & légumes")),
                listOf("Étaler la pâte.", "Couper les pommes.", "Enfourner 35 minutes."), null,
            ),
        )
    }

    @Test
    fun entites_double_encodage_texte_d_un_bloc_et_duree_totale() {
        val html = page(
            """{"@type":"BreadcrumbList"}""", "{ abîmé",
            """[{"@type":"http://schema.org/Recipe","name":"Cr&amp;egrave;me br&ucirc;l&eacute;e","recipeYield":["6"],"prepTime":"PT15M","totalTime":"PT1H","recipeIngredient":["1/2 l de cr&egrave;me","6 jaunes d&#39;oeufs"],
            "recipeInstructions":"<p>1. M&eacute;langer.</p><p>2. Cuire 45 min.<br>3. Laisser refroidir.</p>"}]""",
        )
        val recipe = WebRecipe.parse(html)!!
        assertThat(recipe.title).isEqualTo("Crème brûlée")
        assertThat(listOf(recipe.servings, recipe.prepMinutes, recipe.cookMinutes)).containsExactly(6, 15, 45).inOrder()
        assertThat(recipe.steps).containsExactly("Mélanger.", "Cuire 45 min.", "Laisser refroidir.").inOrder()
        assertThat(recipe.ingredients.map { Triple(it.name, it.quantity, it.unit) }).containsExactly(Triple("Crème", .5, "L"), Triple("Jaunes d'oeufs", 6.0, null)).inOrder()
    }

    @Test
    fun la_recette_la_plus_complete_et_les_sauts_de_ligne_bruts() {
        val teaser = """{"@type":"Recipe","name":"Aperçu","recipeIngredient":["Sel"]}"""
        val full = "{\"@type\":\"Recipe\",\"name\":\"Soupe\",\"recipeYield\":{\"@type\":\"QuantitativeValue\",\"value\":4},\"recipeIngredient\":[\"2 carottes\",\"1 oignon\"],\"recipeInstructions\":[\"Couper\nles légumes.\",\"Cuire.\"]}"
        assertThat(WebRecipe.parse(page("""{"@type":"ItemList","itemListElement":[$teaser]}""", """{"@type":"WebPage","mainEntity":$full}"""))!!.title).isEqualTo("Soupe")
        assertThat(WebRecipe.parse(page(teaser.replace("Recipe", "Article")))).isNull()
        assertThat(WebRecipe.parse("<html>rien</html>")).isNull()
    }

    @Test
    fun phrases_d_ingredients() {
        val cases = listOf(
            "250 g de farine" to Triple("Farine", 250.0, "g"), "200g de chocolat noir" to Triple("Chocolat noir", 200.0, "g"), "2 gousses d'ail" to Triple("Ail", 2.0, "gousse"),
            "1/2 oignon" to Triple("Oignon", .5, null), "1 ½ cuillère à soupe d’huile d'olive" to Triple("Huile d'olive", 1.5, "c. à soupe"), "2 c. à café de cumin" to Triple("Cumin", 2.0, "c. à café"),
            "3 càs de sucre" to Triple("Sucre", 3.0, "c. à soupe"), "1 cc de sel" to Triple("Sel", 1.0, "c. à café"), "10 cl de lait" to Triple("Lait", 10.0, "cl"), "2 dl de crème" to Triple("Crème", 20.0, "cl"),
            "1 kg de pommes de terre" to Triple("Pommes de terre", 1.0, "kg"), "1 000 g de moules" to Triple("Moules", 1000.0, "g"), "Sel et poivre" to Triple("Sel et poivre", 0.0, null),
            "3 oeufs" to Triple("Oeufs", 3.0, null), "1 pincée de sel" to Triple("Sel", 1.0, "pincée"), "Pincée de muscade" to Triple("Muscade", 0.0, "pincée"), "1 l d'eau" to Triple("Eau", 1.0, "L"),
            "4 grosses tomates" to Triple("Grosses tomates", 4.0, null), "2 sachets de levure" to Triple("Levure", 2.0, "sachet"), "1 citron" to Triple("Citron", 1.0, null), "2 lamelles de gingembre" to Triple("Lamelles de gingembre", 2.0, null),
        )
        for ((text, expected) in cases) assertWithMessage(text).that(WebRecipe.readIngredient(text).let { Triple(it.name, it.quantity, it.unit) }).isEqualTo(expected)
    }

    @Test
    fun rayon_devine() {
        val cases = mapOf("Lait de coco" to "Épicerie", "Lait entier" to "Crèmerie", "Pommes de terre" to "Fruits & légumes", "Blancs de poulet" to "Viande & poisson", "Épinards surgelés" to "Surgelés", "Papier cuisson" to "Divers", "Gousse d'ail" to "Fruits & légumes")
        for ((name, aisle) in cases) assertWithMessage(name).that(Aisles.guess(name)).isEqualTo(aisle)
    }
}
