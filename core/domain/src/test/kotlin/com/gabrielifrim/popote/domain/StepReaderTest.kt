package com.gabrielifrim.popote.domain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class StepReaderTest {
    private fun recipe(names: List<String>, vararg steps: String) = Recipe("T", 4, null, null, emptyList(), names.map { IngredientLine(it, 2.0, null, "Divers") }, steps.toList(), null)
    private fun cited(names: List<String>, step: String) = StepReader.read(recipe(names, step)).single().ingredients.map { it.line.name }

    @Test
    fun une_etape_montre_ses_ingredients_aux_bonnes_portions() {
        val curry = recipe(
            listOf("Pois chiches", "Lait de coco", "Oignons", "Ail", "Curry", "Huile d'olive", "Coriandre"),
            "Émincer les oignons, hacher l'ail.", "Faire revenir l'oignon et l’ail 5 minutes dans l'huile, puis ajouter le curry.", "Verser les pois chiches et le lait de coco.", "Servir.",
        )
        val steps = StepReader.read(curry, servings = 8)
        assertThat(steps.map { step -> step.ingredients.map { it.line.name to it.shared } }).containsExactly(
            listOf("Oignons" to true, "Ail" to true),
            listOf("Oignons" to true, "Ail" to true, "Curry" to false, "Huile d'olive" to false),
            listOf("Pois chiches" to false, "Lait de coco" to false),
            emptyList<Pair<String, Boolean>>(),
        ).inOrder()
        assertThat(steps[2].ingredients.first().line.quantity).isEqualTo(4.0)
        assertThat(StepReader.uncited(curry).map { it.name }).containsExactly("Coriandre")
    }

    @Test
    fun les_noms_proches_ne_se_melangent_pas() {
        assertThat(cited(listOf("Crème", "Crème de coco"), "Verser la crème de coco.")).containsExactly("Crème de coco")
        assertThat(cited(listOf("Crème", "Crème de coco"), "Verser la crème.")).containsExactly("Crème")
        assertThat(cited(listOf("Ail"), "Couper la volaille.")).isEmpty()
        assertThat(cited(listOf("Tomates cerises", "Pommes de terre"), "Couper les tomates.")).containsExactly("Tomates cerises")
        assertThat(cited(listOf("Sucre glace", "Sucre roux"), "Ajouter le sucre.")).isEmpty() // lequel ? mieux vaut ne rien dire
        assertThat(cited(listOf("Œufs", "Pâte brisée"), "Battre les oeufs, étaler la pâte.")).containsExactly("Œufs", "Pâte brisée").inOrder()
    }

    @Test
    fun les_mots_reconnus_se_montrent_a_leur_place() {
        val text = "Émincer l'oignon.\nVerser le lait de coco, puis les œufs et l’oignon."
        assertThat(StepReader.citations(text, listOf("Oignons", "Œufs", "Lait de coco")).map { text.substring(it) }).containsExactly("oignon", "oignon", "œufs", "lait de coco").inOrder()
        assertThat(StepReader.citations(text, emptyList())).isEmpty()
    }

    @Test
    fun durees_dans_le_texte() {
        val cases = mapOf(
            "Cuire 5 minutes." to 300, "Mijoter 20 min à feu doux" to 1200, "Repos : 1 h 30" to 5400, "Laisser 1h" to 3600, "Cuire 1 heure et demie." to 5400, "2 heures au frais" to 7200,
            "10 à 15 min au four" to 600, "2-3 minutes" to 120, "Mixer 30 secondes" to 30, "Cuire 25 mn" to 1500, "1 h 15 min" to 4500, "3 heures et quart" to 11700,
        )
        for ((text, seconds) in cases) assertWithMessage(text).that(StepReader.durations(text).map { it.seconds }).containsExactly(seconds)
        for (text in listOf("Four à 180 °C", "Couper en 4 morceaux", "Ajouter 2 minis poivrons", "Verser 30 cl", "Garder 3 saucisses")) assertWithMessage(text).that(StepReader.durations(text)).isEmpty()
        val step = "Cuire 5 minutes, puis 10 min à couvert."
        assertThat(StepReader.durations(step).map { step.substring(it.range) }).containsExactly("5 minutes", "10 min").inOrder()
    }
}
