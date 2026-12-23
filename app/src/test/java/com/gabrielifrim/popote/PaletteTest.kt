package com.gabrielifrim.popote

import androidx.compose.ui.graphics.Color
import com.gabrielifrim.popote.ui.theme.Palettes
import com.gabrielifrim.popote.ui.theme.PopoteColors
import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt
import org.junit.Test

/** Seuils de l'atelier (DESIGN.md §4) : texte 7:1, secondaire et accents 4,5:1, graphiques 3:1, émaux distincts pour les daltoniens. */
class PaletteTest {
    private val palettes = listOf("clair" to Palettes.Day, "sombre" to Palettes.Night)
    private fun PopoteColors.grounds() = mapOf("lin" to background, "lin clair" to surface, "torchon" to cloth)
    private fun PopoteColors.glazes() = aisles + ("Divers" to otherAisle)

    @Test
    fun textes_et_accents_lisibles() = palettes.forEach { (name, c) ->
        for ((ground, bg) in c.grounds()) {
            contrast("$name encre/$ground", c.ink, bg, 7.0)
            for ((role, color) in mapOf("secondaire" to c.mute, "accent" to c.accent, "alerte" to c.danger)) contrast("$name $role/$ground", color, bg, 4.5)
            for ((part, color) in c.glazes() + ("contour" to c.edge)) contrast("$name $part/$ground", color, bg, 3.0)
        }
        contrast("$name bouton principal", c.onHighlight, c.highlight, 7.0)
        contrast("$name bouton secondaire", c.ink, c.accentSoft, 7.0)
        contrast("$name sélection", c.onAccent, c.accent, 4.5)
        contrast("$name titre sur zone", c.onZone, c.zone, 7.0)
        contrast("$name précision sur zone", c.zoneMute, c.zone, 4.5)
        contrast("$name action sur zone", c.highlight, c.zone, 3.0)
        contrast("$name message", c.background, c.ink, 7.0)
        contrast("$name action du message", if (c.night) c.zone else c.highlight, c.ink, 4.5)
    }

    @Test
    fun emaux_de_rayon_distincts_pour_les_daltoniens() = palettes.forEach { (name, c) ->
        val glazes = c.glazes().toList()
        for ((kind, matrix) in mapOf("normale" to IDENTITY, "protan" to PROTAN, "deutan" to DEUTAN)) for (i in glazes.indices) for (j in 0 until i) {
            val delta = deltaE(simulate(glazes[i].second, matrix), simulate(glazes[j].second, matrix))
            assertWithMessage("$name, vision $kind : ${glazes[i].first} / ${glazes[j].first}").that(delta).isAtLeast(8.0)
        }
    }

    private fun contrast(what: String, a: Color, b: Color, min: Double) {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        assertWithMessage(what).that((hi + .05) / (lo + .05)).isAtLeast(min)
    }

    private fun linear(v: Float): Double = if (v <= .04045f) v / 12.92 else ((v + .055) / 1.055).pow(2.4)
    private fun luminance(c: Color) = .2126 * linear(c.red) + .7152 * linear(c.green) + .0722 * linear(c.blue)

    private fun simulate(c: Color, m: Array<DoubleArray>): List<Double> {
        val rgb = doubleArrayOf(linear(c.red), linear(c.green), linear(c.blue))
        val (r, g, b) = m.map { row -> row.indices.sumOf { row[it] * rgb[it] }.coerceIn(0.0, 1.0) }
        val l = cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b)
        val n = cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b)
        val s = cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b)
        return listOf(.2104542553 * l + .7936177850 * n - .0040720468 * s, 1.9779984951 * l - 2.4285922050 * n + .4505937099 * s, .0259040371 * l + .7827717662 * n - .8086757660 * s)
    }

    private fun deltaE(a: List<Double>, b: List<Double>) = 100 * sqrt(a.indices.sumOf { (a[it] - b[it]).pow(2) })

    private companion object {
        val IDENTITY = arrayOf(doubleArrayOf(1.0, .0, .0), doubleArrayOf(.0, 1.0, .0), doubleArrayOf(.0, .0, 1.0))

        // Machado 2009, sévérité 1.
        val PROTAN = arrayOf(doubleArrayOf(.152286, 1.052583, -.204868), doubleArrayOf(.114503, .786281, .099216), doubleArrayOf(-.003882, -.048116, 1.051998))
        val DEUTAN = arrayOf(doubleArrayOf(.367322, .860646, -.227968), doubleArrayOf(.280085, .672501, .047413), doubleArrayOf(-.011820, .042940, .968881))
    }
}
