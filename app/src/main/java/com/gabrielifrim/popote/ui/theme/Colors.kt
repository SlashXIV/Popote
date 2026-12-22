package com.gabrielifrim.popote.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Les couleurs de Popote, par rôle. Safran ([highlight]) : l'action principale, une seule par écran.
 * Aubergine ([accent]) : sélection et actions secondaires. Les émaux de rayon codent une donnée :
 * jamais de décor. Seuils vérifiés par `PaletteTest`.
 */
@Immutable
data class PopoteColors(
    val night: Boolean,
    val background: Color,
    val surface: Color,
    val worktop: Color,
    val line: Color,
    val ink: Color,
    val mute: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val highlight: Color,
    val onHighlight: Color,
    val favorite: Color,
    val danger: Color,
    val scrim: Color,
    val aisles: Map<String, Color>,
    val otherAisle: Color,
) {
    /** Émail du bol d'un rayon ; le nom du rayon ou de l'ingrédient est toujours écrit à côté. */
    fun aisle(name: String?): Color = aisles[name] ?: otherAisle

    /** Les couvertures gardent la vaisselle du jour dans les deux thèmes. */
    val day: PopoteColors get() = Palettes.Day
}

object Palettes {
    val Day = PopoteColors(
        night = false,
        background = Color(0xFFFBF3E6), surface = Color(0xFFFFF9F0), worktop = Color(0xFFF7E6C8), line = Color(0xFFEAD8BC),
        ink = Color(0xFF2A1F2A), mute = Color(0xFF66575F),
        accent = Color(0xFF7A2F6B), onAccent = Color(0xFFFFF9F0), accentSoft = Color(0xFFF2DCEA),
        highlight = Color(0xFFF2A516), onHighlight = Color(0xFF2A1F2A),
        favorite = Color(0xFFA86A00), danger = Color(0xFFB0303A), scrim = Color(0x801E0818),
        aisles = mapOf(
            "Fruits & légumes" to Color(0xFF4A8F2A), "Crèmerie" to Color(0xFF7A5A10), "Épicerie" to Color(0xFF6E3A0C),
            "Viande & poisson" to Color(0xFF5A1A1E), "Surgelés" to Color(0xFF2477B5),
        ),
        otherAisle = Color(0xFF5C6463),
    )

    val Night = PopoteColors(
        night = true,
        background = Color(0xFF1C1620), surface = Color(0xFF261E2A), worktop = Color(0xFF2F2533), line = Color(0xFF40344A),
        ink = Color(0xFFF4ECEF), mute = Color(0xFFBCAAB7),
        accent = Color(0xFFE3A6D3), onAccent = Color(0xFF2A1626), accentSoft = Color(0xFF3D2939),
        highlight = Color(0xFFF5B53A), onHighlight = Color(0xFF241A10),
        favorite = Color(0xFFF5C04A), danger = Color(0xFFFF8E8E), scrim = Color(0x99120C14),
        aisles = mapOf(
            "Fruits & légumes" to Color(0xFF74A030), "Crèmerie" to Color(0xFFF2D35A), "Épicerie" to Color(0xFFEFA968),
            "Viande & poisson" to Color(0xFFF27482), "Surgelés" to Color(0xFF3DAEEF),
        ),
        otherAisle = Color(0xFFCADBD8),
    )
}
