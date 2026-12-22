package com.gabrielifrim.popote.domain

import java.text.Collator
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale

// `\s` ne couvre pas les espaces insécables sur la JVM, et `(?U)` n'existe pas sur Android.
internal const val SPACE = """[\s\u00A0\u2009\u202F]"""

private val MARKS = Regex("""\p{Mn}+""")

/** Texte ramené à l'essentiel pour comparer : minuscules, sans accents, « œ » = « oe ». */
fun fold(text: String): String = Normalizer.normalize(text.trim().lowercase(Locale.FRANCE), Normalizer.Form.NFD)
    .replace(MARKS, "")
    .replace("œ", "oe")
    .replace("æ", "ae")
    .replace('’', '\'')

/** « crepe » trouve « Crêpes » ; une recherche vide trouve tout. */
fun matches(title: String, search: String): Boolean = fold(search) in fold(title)

/** Ordre du dictionnaire français : « Épicerie » se range à E, pas après Z. */
val frenchOrder: Comparator<String> = Collator.getInstance(Locale.FRANCE).apply { strength = Collator.SECONDARY }
    .let { collator -> Comparator { a, b -> collator.compare(a, b) } }

fun capitalizeFirst(text: String): String = text.trim().replaceFirstChar { it.titlecase(Locale.FRANCE) }

internal fun formatNumber(value: Double): String =
    DecimalFormat("0.##", DecimalFormatSymbols(Locale.FRANCE)).apply { roundingMode = RoundingMode.HALF_UP }.format(value)
