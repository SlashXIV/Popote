package com.gabrielifrim.popote.domain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class RecipeTextFormatTest {
    private val crepes = """
        # Crêpes de la Chandeleur
        Portions : 4
        Préparation : 10 min
        Cuisson : 20 min
        Tags : Dessert, Rapide
        ## Ingrédients
        - 250 g | Farine | Épicerie
        - 4 pièce | Œufs | Crèmerie
        ## Étapes
        1. Verser la farine dans un saladier.
        2. Ajouter les œufs.
        ## Notes
        Moins de sucre la prochaine fois.
    """.trimIndent()

    private fun withIngredient(line: String) = RecipeTextFormat.parse("# T\nPortions : 2\n## Ingrédients\n- $line\n## Étapes\nCuire")

    @Test
    fun format_complet_sans_avertissement() {
        val (r, warnings) = RecipeTextFormat.parse(crepes)
        assertThat(warnings).isEmpty()
        assertThat(r).isEqualTo(
            Recipe(
                "Crêpes de la Chandeleur", 4, 10, 20, listOf("Dessert", "Rapide"),
                listOf(IngredientLine("Farine", 250.0, "g", "Épicerie"), IngredientLine("Œufs", 4.0, "pièce", "Crèmerie")),
                listOf("Verser la farine dans un saladier.", "Ajouter les œufs."), "Moins de sucre la prochaine fois.",
            ),
        )
    }

    @Test
    fun champs_manquants_valeurs_par_defaut_et_avertissements() {
        val (r, warnings) = RecipeTextFormat.parse("Voici ta recette :\n## Ingrédients\n- Sel")
        assertThat(r).isEqualTo(Recipe("", RecipeTextFormat.DEFAULT_SERVINGS, null, null, emptyList(), listOf(IngredientLine("Sel", 0.0, null, "Divers")), emptyList(), null))
        assertThat(warnings.map { it.kind }).containsExactly(ImportWarningKind.MISSING_TITLE, ImportWarningKind.MISSING_SERVINGS, ImportWarningKind.NO_STEPS).inOrder()
    }

    @Test
    fun quantites_et_unites_synonymes() {
        val cases = listOf(
            Triple("250 gr", 250.0, "g"), Triple("1 kilo", 1.0, "kg"), Triple("2 cs", 2.0, "c. à soupe"), Triple("1 càc", 1.0, "c. à café"),
            Triple("3 cuillères à soupe", 3.0, "c. à soupe"), Triple("4 pièces", 4.0, "pièce"), Triple("2 gousses", 2.0, "gousse"), Triple("50 cl", 50.0, "cl"),
            Triple("1 litre", 1.0, "L"), Triple("1,5 kg", 1.5, "kg"), Triple("1.5 kg", 1.5, "kg"), Triple("½ L", 0.5, "L"), Triple("1 ½ c. à soupe", 1.5, "c. à soupe"),
            Triple("1½", 1.5, null), Triple("3/4 L", 0.75, "L"), Triple("1 000 g", 1000.0, "g"), Triple("1\u202F500 g", 1500.0, "g"),
            Triple("250\u00A0g", 250.0, "g"), Triple("pincée", 0.0, "pincée"), Triple("", 0.0, null),
        )
        for ((amount, quantity, unit) in cases) {
            val (r, warnings) = withIngredient("$amount | Farine | Épicerie")
            assertWithMessage(amount).that(r.ingredients).containsExactly(IngredientLine("Farine", quantity, unit, "Épicerie"))
            assertWithMessage(amount).that(warnings).isEmpty()
        }
    }

    @Test
    fun quantite_illisible_signalee() {
        for (text in listOf("deux", "1/0", "abc", "1/2/3", "-2", "")) assertWithMessage(text).that(RecipeTextFormat.readNumber(text)).isNull()
        assertThat(withIngredient("1/0 g | Farine | Épicerie").warnings.single().kind).isEqualTo(ImportWarningKind.BAD_QUANTITY)
    }

    @Test
    fun unite_inconnue_gardee_avec_avertissement() {
        val (r, warnings) = withIngredient("2 boîtes | Tomates | Épicerie")
        assertThat(r.ingredients.single().unit).isEqualTo("boîtes")
        assertThat(warnings).containsExactly(ImportWarning(ImportWarningKind.UNKNOWN_UNIT, 4, "boîtes"))
    }

    @Test
    fun rayons_synonymes_et_rayon_inconnu() {
        val cases = mapOf("Fruits et légumes" to "Fruits & légumes", "crèmerie" to "Crèmerie", "Epicerie" to "Épicerie", "Boucherie" to "Viande & poisson")
        for ((aisle, expected) in cases) {
            val (r, warnings) = withIngredient("1 | Truc | $aisle")
            assertWithMessage(aisle).that(r.ingredients.single().aisle).isEqualTo(expected)
            assertThat(warnings).isEmpty()
        }
        val (r, warnings) = withIngredient("1 | Truc | Rayon bio")
        assertThat(r.ingredients.single().aisle).isEqualTo("Divers")
        assertThat(warnings.single().kind).isEqualTo(ImportWarningKind.UNKNOWN_AISLE)
    }

    @Test
    fun durees() {
        for ((value, minutes) in mapOf("10 min" to 10, "1 h 30" to 90, "1h30" to 90, "2 heures" to 120, "45" to 45, "1 h 15 min" to 75, "99999999999999 min" to null)) {
            assertWithMessage(value).that(RecipeTextFormat.parse("# T\nPréparation : $value").recipe.prepMinutes).isEqualTo(minutes)
        }
        val (r, warnings) = RecipeTextFormat.parse("# T\nPortions : 2\nCuisson : longtemps\n## Ingrédients\n- Sel\n## Étapes\nCuire")
        assertThat(r.cookMinutes).isNull()
        assertThat(warnings).containsExactly(ImportWarning(ImportWarningKind.BAD_DURATION, 3, "longtemps"))
    }

    @Test
    fun portions_demesurees_signalees_sans_plantage() {
        assertThat(RecipeTextFormat.parse("# T\nPortions : 99999999999").warnings.first().kind).isEqualTo(ImportWarningKind.BAD_SERVINGS)
    }

    @Test
    fun reponse_d_ia_bloc_de_code_et_titres_toleres() {
        val (r, _) = RecipeTextFormat.parse("Voici la recette :\n```\n# Soupe\nPersonnes : 6\nIngrédients :\n* 1 | Poireau | Légumes\nPréparation :\n- Couper.\n- Cuire.\n## Astuces\nServir chaud.\n```\nBon appétit !")
        assertThat(r.title).isEqualTo("Soupe")
        assertThat(r.servings).isEqualTo(6)
        assertThat(r.ingredients.single().aisle).isEqualTo("Fruits & légumes")
        assertThat(r.steps).containsExactly("Couper.", "Cuire.").inOrder()
        assertThat(r.notes).isEqualTo("Astuces\nServir chaud.\nBon appétit !")
    }

    @Test
    fun ecrire_puis_lire_rend_la_meme_recette() {
        val recipe = Recipe(
            "Tarte", 6, 20, 45, listOf("Dessert"),
            listOf(
                IngredientLine("Pommes", 1.5, "kg", "Fruits & légumes"), IngredientLine("Sel", 0.0, "pincée", "Épicerie"),
                IngredientLine("Beurre", 0.0, null, "Crèmerie"), IngredientLine("Cannelle", 2.0, "c. à café", "Épicerie"),
            ),
            listOf("Éplucher.", "2-3 minutes de repos.", "Cuire 45 min."), "Ligne 1\nLigne 2",
        )
        assertThat(RecipeTextFormat.parse(RecipeTextFormat.write(recipe))).isEqualTo(TextImport(recipe, emptyList()))
    }

    @Test
    fun plusieurs_recettes_a_la_suite() {
        for (text in listOf("", "Voici tes recettes, bonne lecture !")) assertThat(RecipeTextFormat.parseMany(text)).isEmpty()
        assertThat(RecipeTextFormat.parseMany(crepes)).containsExactly(RecipeTextFormat.parse(crepes))

        val soup = "# Soupe\nPortions : 2\n## Ingrédients\n- 1 poignée | Poireaux | Fruits & légumes\n## Étapes\n1. Cuire.\n"
        val toast = "# Pain perdu\n## Ingrédients\n- 2 | Œufs | Crèmerie\n## Étapes\nTremper, dorer."
        val all = RecipeTextFormat.parseMany("Voici tes 3 recettes :\n```\n$crepes\n\n$soup\n$toast\n```")
        assertThat(all.map { it.recipe.title }).containsExactly("Crêpes de la Chandeleur", "Soupe", "Pain perdu").inOrder()
        assertThat(all[0].warnings).isEmpty()
        assertThat(all[1].warnings).containsExactly(ImportWarning(ImportWarningKind.UNKNOWN_UNIT, 20, "poignée")) // ligne du texte entier
        assertThat(all[2].warnings.single().kind).isEqualTo(ImportWarningKind.MISSING_SERVINGS)
        assertThat(all[2].recipe.steps).containsExactly("Tremper, dorer.")

        val (a, b) = RecipeTextFormat.parse(crepes).recipe.let { it to it.copy(title = "Crêpes salées", tags = listOf("Plat")) }
        assertThat(RecipeTextFormat.parseMany(RecipeTextFormat.write(a) + "\n" + RecipeTextFormat.write(b)).map { it.recipe }).containsExactly(a, b).inOrder()
    }
}
