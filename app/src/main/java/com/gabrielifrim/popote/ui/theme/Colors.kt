package com.gabrielifrim.popote.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Les couleurs de Popote, par rôle. Aubergine en grande surface ([zone]) : titres, plat du soir, minuteur. Safran
 * ([highlight]) : l'action principale, une seule par écran. [accent] : choix allumé et liens. Les émaux de rayon codent
 * une donnée : jamais de décor. Seuils vérifiés par `PaletteTest`.
 */
@Immutable
data class PopoteColors(
    val night: Boolean,
    /** Le lin : la page. */
    val background: Color,
    /** Le lin clair : aujourd'hui, champs, onglets, feuilles. */
    val surface: Color,
    /** Le torchon sous les bols. */
    val cloth: Color,
    /** Le fond des rayures : écru dans les deux thèmes, elles gardent leurs couleurs. */
    val linen: Color,
    val zone: Color,
    val onZone: Color,
    val zoneMute: Color,
    val line: Color,
    /** Contour d'un champ, d'un choix, d'un pan à tisser : visible (3:1), contrairement à [line]. */
    val edge: Color,
    val ink: Color,
    val mute: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val highlight: Color,
    val onHighlight: Color,
    val danger: Color,
    val scrim: Color,
    val aisles: Map<String, Color>,
    val otherAisle: Color,
) {
    /** Émail du bol d'un rayon ; le nom du rayon ou de l'ingrédient est toujours écrit à côté. */
    fun aisle(name: String?): Color = aisles[name] ?: otherAisle

    /** Les couvertures gardent la vaisselle du jour dans les deux thèmes. */
    val day: PopoteColors get() = Palettes.Day

    /** Les mêmes rôles, vus depuis une zone aubergine : un titre ou une icône n'a pas à savoir où il est posé. */
    internal fun onZone() = copy(background = zone, surface = zone, ink = onZone, mute = zoneMute, accent = onZone, onAccent = zone, line = zoneMute, edge = zoneMute)
}

object Palettes {
    val Day = PopoteColors(
        night = false,
        background = Color(0xFFF6EDDF), surface = Color(0xFFFFF9EC), cloth = Color(0xFFFBF3E2), linen = Color(0xFFF6EBD6),
        zone = Color(0xFF4B1F45), onZone = Color(0xFFFCF0DA), zoneMute = Color(0xFFDDBFD3),
        line = Color(0xFFD8C6B4), edge = Color(0xFF947E8E), ink = Color(0xFF2A1228), mute = Color(0xFF695065),
        accent = Color(0xFF7A2F6B), onAccent = Color(0xFFFFF9EC), accentSoft = Color(0xFFEFDCE8),
        highlight = Color(0xFFF2A516), onHighlight = Color(0xFF2A1228), danger = Color(0xFFA32A33), scrim = Color(0x991E0818),
        aisles = mapOf(
            "Fruits & légumes" to Color(0xFF4A8F2A), "Crèmerie" to Color(0xFF7A5A10), "Épicerie" to Color(0xFF6E3A0C),
            "Viande & poisson" to Color(0xFF5A1A1E), "Surgelés" to Color(0xFF2477B5),
        ),
        otherAisle = Color(0xFF5C6463),
    )

    val Night = PopoteColors(
        night = true,
        background = Color(0xFF170E18), surface = Color(0xFF251728), cloth = Color(0xFF3A2A33), linen = Color(0xFFD8C7AE),
        zone = Color(0xFF5C2955), onZone = Color(0xFFFCF0DA), zoneMute = Color(0xFFE2C4D8),
        line = Color(0xFF49344C), edge = Color(0xFF8B7490), ink = Color(0xFFF6EAF0), mute = Color(0xFFBFA8BB),
        accent = Color(0xFFE7AFD9), onAccent = Color(0xFF251728), accentSoft = Color(0xFF3D2939),
        highlight = Color(0xFFF5B53A), onHighlight = Color(0xFF241A10), danger = Color(0xFFFF9A9A), scrim = Color(0xB3120C14),
        aisles = mapOf(
            "Fruits & légumes" to Color(0xFF74A030), "Crèmerie" to Color(0xFFF2D35A), "Épicerie" to Color(0xFFEFA968),
            "Viande & poisson" to Color(0xFFF27482), "Surgelés" to Color(0xFF3DAEEF),
        ),
        otherAisle = Color(0xFFCADBD8),
    )
}
