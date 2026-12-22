package com.gabrielifrim.popote.domain

/** Découpe une préparation : une ligne non vide = une étape, sans la numérotation déjà tapée. */
object StepParser {
    // « 2-3 minutes de repos » et « 1.5 L d'eau » sont du texte, pas une numérotation.
    private val NUMBER = Regex("""^\d+$SPACE*(?:[.)](?!\d)|[-–](?!$SPACE*\d))$SPACE*""")

    fun parse(instructions: String?): List<String> = instructions.orEmpty().lines()
        .map { it.trim().replaceFirst(NUMBER, "") }
        .filter { it.isNotEmpty() }
}
