package com.gabrielifrim.popote.domain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.random.Random
import org.junit.Test

class SchedulerTest {
    private fun recipe(prep: Int?, cook: Int?, vararg steps: String) = Recipe("T", 4, prep, cook, emptyList(), emptyList(), steps.toList(), null)

    @Test
    fun durees_lues_ou_deduites() {
        val steps = Scheduler.time(recipe(20, 35, "Étaler la pâte.", "Couper les pommes.", "Faire dorer 5 minutes en remuant.", "Enfourner."))
        assertThat(steps.map { Triple(it.minutes, it.handsOn, it.estimated) }).containsExactly(Triple(7, true, true), Triple(7, true, true), Triple(5, true, false), Triple(35, false, true)).inOrder()
        val rest = Scheduler.time(recipe(null, null, "Mélanger.", "Laisser reposer 1 h au frais.", "Servir."))
        assertThat(rest.map { it.minutes to it.handsOn }).containsExactly(3 to true, 60 to false, 3 to true).inOrder()
    }

    @Test
    fun prechauffer_ne_retarde_pas_la_suite() {
        assertThat(Scheduler.time(recipe(10, 15, "Préchauffer le four à 200 °C.", "Couper.", "Cuire 15 minutes.")).map { it.minutes to it.handsOn }).containsExactly(1 to true, 9 to true, 15 to false).inOrder()
    }

    private fun step(minutes: Int, handsOn: Boolean, index: Int = 0) = TimedStep(index, "", minutes, handsOn, false)

    @Test
    fun les_plats_sont_prets_ensemble_sans_deux_taches_a_la_fois() {
        val curry = listOf(step(10, true, 0), step(20, false, 1), step(2, true, 2))
        val rice = listOf(step(2, true, 0), step(12, false, 1))
        val slots = Scheduler.plan(listOf(curry, rice), serveAt = 1200)
        assertThat(slots.maxOf { it.end }).isEqualTo(1200)
        assertThat(Scheduler.length(listOf(curry, rice))).isEqualTo(32)
        assertThat(slots.map { listOf(it.dish, it.step.step, it.start, it.end) }).containsExactly(
            listOf(0, 0, 1168, 1178), listOf(0, 1, 1178, 1198), listOf(1, 0, 1186, 1188), listOf(1, 1, 1188, 1200), listOf(0, 2, 1198, 1200),
        ).inOrder()
    }

    @Test
    fun regles_tenues_sur_des_menus_au_hasard() {
        repeat(300) { seed ->
            val random = Random(seed)
            val dishes = List(random.nextInt(1, 5)) { List(random.nextInt(1, 7)) { i -> step(random.nextInt(1, 40), random.nextBoolean(), i) } }
            val slots = Scheduler.plan(dishes, 1200)
            assertWithMessage("$seed").that(slots).hasSize(dishes.sumOf { it.size })
            val hands = slots.filter { it.step.handsOn }.sortedBy { it.start }
            hands.zipWithNext { a, b -> assertWithMessage("$seed : une seule tâche à la fois").that(a.end).isAtMost(b.start) }
            for (dish in dishes.indices) {
                val own = slots.filter { it.dish == dish }.sortedBy { it.step.step }
                own.zipWithNext { a, b -> assertWithMessage("$seed : étapes dans l'ordre").that(a.end).isAtMost(b.start) }
                assertThat(own.last().end).isAtMost(1200)
            }
        }
    }
}
