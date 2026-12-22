package com.gabrielifrim.popote.domain

/** 400 g pour 2 portions → 1 000 g pour 5. Portions de base inconnues : quantité inchangée. */
fun scale(quantity: Double, baseServings: Int, targetServings: Int): Double =
    if (baseServings <= 0) quantity else quantity * targetServings / baseServings
