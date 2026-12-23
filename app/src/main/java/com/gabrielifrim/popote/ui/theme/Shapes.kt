package com.gabrielifrim.popote.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Trois formes, pas une de plus. Ce qui est tissu est droit (zones, bandes, couvertures : aucune forme à donner), ce qui se
 * touche est doux ([Soft]), ce qui contient est rond (`CircleShape` : bols, boutons sur une image).
 */
object PopoteShapes {
    val Soft = RoundedCornerShape(14.dp)

    /** Dans un contrôle [Soft], à trois points du bord : les deux arrondis restent parallèles. */
    val SoftInner = RoundedCornerShape(11.dp)

    /** Une case à cocher de 28 points : le même doux, à sa taille. */
    val Check = RoundedCornerShape(8.dp)

    /** Une feuille, posée sur le bas de l'écran. */
    val Sheet = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
}
