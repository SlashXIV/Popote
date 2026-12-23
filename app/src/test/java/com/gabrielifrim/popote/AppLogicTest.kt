package com.gabrielifrim.popote

import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.plan.Cue
import com.gabrielifrim.popote.plan.due
import com.gabrielifrim.popote.timer.KitchenTimer
import com.gabrielifrim.popote.timer.decodeTimer
import com.gabrielifrim.popote.timer.encode
import com.gabrielifrim.popote.ui.drawing.Looks
import com.gabrielifrim.popote.ui.drawing.Shape
import com.gabrielifrim.popote.ui.drawing.spans
import com.gabrielifrim.popote.ui.drawing.stripesOf
import com.gabrielifrim.popote.ui.edit.Draft
import com.gabrielifrim.popote.ui.motion.MotionLevel
import com.gabrielifrim.popote.ui.motion.motionLevelOf
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import org.junit.Test

class AppLogicTest {
    @Test
    fun un_minuteur_se_relit_apres_un_redemarrage() {
        val timer = KitchenTimer(3, "Tarte | four\nbas", endsAt = 100_000, totalSeconds = 90, recipeId = 7, servings = 4, step = 2)
        assertThat(decodeTimer(timer.encode())).isEqualTo(timer.copy(label = "Tarte | four bas"))
        for (broken in listOf("", "1|2", "a|b|c|d|e|f|g")) assertThat(decodeTimer(broken)).isNull()
    }

    @Test
    fun le_temps_restant_suit_l_heure_de_fin() {
        val timer = KitchenTimer(1, "", endsAt = 100_000, totalSeconds = 90, recipeId = 1, servings = 1, step = 0)
        assertThat(listOf(10_000L, 10_001L, 99_001L, 100_000L, 500_000L).map(timer::remaining)).containsExactly(90, 90, 1, 0, 0).inOrder()
    }

    @Test
    fun deux_gestes_a_la_meme_minute_sont_annonces_ensemble() {
        fun cue(at: Long, text: String) = Cue(at, "Tarte", text, 1, 4, 0)
        val cues = listOf(cue(0, "Étaler"), cue(3_600_000, "Enfourner"), cue(3_600_000, "Émincer"), cue(4_000_000, "Servir"))
        assertThat(due(cues, 3_600_500).map { it.text }).containsExactly("Enfourner", "Émincer").inOrder()
        assertThat(due(cues, 3_000_000)).isEmpty() // un rappel vieux de plus de dix minutes ne sert plus
    }

    @Test
    fun un_brouillon_survit_a_l_arret_de_l_app() {
        val draft = Draft("Tarte", 6, "20", "35", setOf("Dessert"), listOf(IngredientLine("Pommes", 4.0, null, "Fruits & légumes")).map { it.copy() }, "Couper.\nEnfourner.", "", "recipe_a.jpg")
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(draft) }.toByteArray()
        assertThat(ObjectInputStream(ByteArrayInputStream(bytes)).readObject()).isEqualTo(draft)
    }

    @Test
    fun supprimer_les_animations_gagne_toujours() {
        assertThat(motionLevelOf(0f, calm = false)).isEqualTo(MotionLevel.NONE)
        assertThat(motionLevelOf(0f, calm = true)).isEqualTo(MotionLevel.NONE)
        assertThat(motionLevelOf(1f, calm = true)).isEqualTo(MotionLevel.REDUCED)
        assertThat(motionLevelOf(1f, calm = false)).isEqualTo(MotionLevel.FULL)
    }

    @Test
    fun chaque_ingredient_a_son_aspect() {
        val cases = mapOf(
            "Lait de coco (boîte)" to "Lait de coco", "Pommes de terre" to "Pommes de terre", "Pomme" to "Pommes", "2 tomates cerises" to "Tomate", "Blancs de poulet" to "Poulet",
            "Volaille" to "Poulet", "Ail" to "Ail", "Œufs" to "Œufs", "Oeuf" to "Œufs", "Riz arborio" to "Riz rond", "Haricots verts" to "Haricots verts", "Sucre roux" to "Cassonade", "Pavé de saumon" to "Saumon", "Pâte brisée" to "Pain",
        )
        for ((name, look) in cases) assertWithMessage(name).that(Looks.of(name, null).seed).isEqualTo(look)
        // Inconnu : l'aspect de son rayon, avec son propre nom pour graine.
        assertThat(Looks.of("Zorglub", "Crèmerie").shape).isEqualTo(Shape.LIQUID)
        assertThat(Looks.of("Zorglub", "Crèmerie").seed).isEqualTo("Zorglub")
    }

    private fun lines(vararg names: String) = names.map { IngredientLine(it, 1.0, null, "Épicerie") }

    @Test
    fun une_recette_a_toujours_les_memes_rayures() {
        val stripes = stripesOf(lines("Tomate", "Curry", "Oignon", "Riz", "Tomates"))
        assertThat(stripes).isEqualTo(stripesOf(lines("Tomate", "Curry", "Oignon", "Riz", "Tomates")))
        // Une par ingrédient, dans l'ordre : « Tomate » et « Tomates » n'en font qu'une.
        assertThat(stripes.map { it.wide }).containsExactly(true, false, true, true).inOrder()
        // L'oignon prend la couleur de sa peau ; le riz, pâle jusqu'au bout, un liseré.
        assertThat(stripes[2].color).isEqualTo(Looks.of("Oignon", null).skin)
        assertThat(stripes.map { it.edge != null }).containsExactly(false, false, false, true).inOrder()
    }

    @Test
    fun les_rayures_tiennent_dans_la_bande() {
        val many = List(30) { "Zorglub $it" }.toTypedArray()
        for (stripes in listOf(stripesOf(emptyList()), stripesOf(lines("Riz")), stripesOf(lines(*many)))) for (mirror in listOf(true, false)) {
            val spans = spans(stripes, mirror)
            assertThat(spans).hasSize(if (mirror && stripes.isNotEmpty()) 2 * stripes.size - 1 else stripes.size)
            if (mirror) assertThat(spans.map { it.stripe }).isEqualTo(spans.map { it.stripe }.reversed())
            var end = 0f
            for (span in spans) { assertThat(span.start).isGreaterThan(end); assertThat(span.width).isGreaterThan(0f); end = span.start + span.width }
            assertThat(end).isLessThan(1f)
        }
    }
}
