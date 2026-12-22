package com.gabrielifrim.popote.domain

/**
 * Une étape sur l'horloge. [handsOn] : elle occupe le cuisinier ; sinon ça cuit ou ça repose tout seul.
 * [estimated] : la recette ne donne pas la durée, elle est déduite de son temps de préparation.
 */
data class TimedStep(val step: Int, val text: String, val minutes: Int, val handsOn: Boolean, val estimated: Boolean)

/** Une tâche placée : [start] et [end] en minutes, sur la même échelle que l'heure du repas. */
data class Slot(val dish: Int, val step: TimedStep, val start: Int, val end: Int)

object Scheduler {
    // Mots entiers, sur un texte sans accents : « bouillon », « tournesol » et « enlever » ne disent rien de l'attente.
    private val ALONE = Regex("""\b(four|enfourn\w*|repos\w*|refriger\w*|frigo|au frais|refroid\w*|congel\w*|marin(er|ez)|macer\w*|lever|pousser|infus\w*|tremp(er|ez))\b""")
    private val BUSY = Regex("""\b(remuant|melang\w*|fouett\w*|petri\w*|revenir|dorer|saisir|batt\w*|tourn(er|ez|ant)|surveill\w*)\b""")
    private val SIMMER = Regex("""\b(mijot\w*|bouill(ir|ant|ante)|laiss\w*|cuire|cuisez|cuisson|feu doux|couvert)\b""")
    private val UNTIMED_WAIT = Regex("""\b(four|enfourn\w*|mijot\w*)\b""")
    private val PREHEAT = Regex("""prechauff|(allumer|chauffer) le four""")
    private val OUT_OF_OVEN = Regex("""\b(sort|retir)\w*( \w+){0,3} du four\b""")
    private val CLAUSE_END = Regex("""[,;:.](?!\s*en\b)|\bpuis\b""")
    private const val DEFAULT_MINUTES = 3

    /** Les étapes d'une recette avec leur durée : lue dans le texte, sinon déduite des temps de la recette. */
    fun time(recipe: Recipe): List<TimedStep> {
        class Raw(val text: String, val minutes: Int?, val waiting: Boolean)
        val raw = recipe.steps.map { text ->
            val minutes = StepReader.durations(text).sumOf { it.seconds }.takeIf { it > 0 }?.let { (it + 59) / 60 }
            val plain = plain(text)
            // Allumer le four ne prend qu'une minute, et il chauffe pendant la suite.
            if (PREHEAT in plain && "enfourn" !in plain) Raw(text, 1, waiting = false)
            else Raw(text, minutes, waiting = waits(text) && (minutes != null || UNTIMED_WAIT in plain))
        }
        fun share(waiting: Boolean, total: Int?): Int {
            val unknown = raw.count { it.waiting == waiting && it.minutes == null }.takeIf { it > 0 } ?: return 0
            val left = (total ?: 0) - raw.filter { it.waiting == waiting }.sumOf { it.minutes ?: 0 }
            return if (total == null) (if (waiting) 20 else DEFAULT_MINUTES) else (left / unknown).coerceAtLeast(1)
        }
        val busyShare = share(waiting = false, recipe.prepMinutes)
        val waitShare = share(waiting = true, recipe.cookMinutes)
        return raw.mapIndexed { i, r -> TimedStep(i, r.text, r.minutes ?: if (r.waiting) waitShare else busyShare, handsOn = !r.waiting, estimated = r.minutes == null) }
    }

    private fun plain(text: String) = fold(text).replace(OUT_OF_OVEN, "")

    /**
     * L'étape se passe-t-elle du cuisinier ? Le bout de phrase qui porte la plus longue durée décide : « Mélanger, puis
     * enfourner 40 min » cuit tout seul.
     *
     * shortcut: une étape à deux durées reçoit un seul verdict, à découper si « pétrir 10 min, laisser lever 1 h » gêne.
     */
    private fun waits(text: String): Boolean {
        fun verdict(part: String) = plain(part).let { if (ALONE in it) true else if (BUSY in it) false else if (SIMMER in it) true else null }
        val longest = StepReader.durations(text).maxByOrNull { it.seconds }?.range ?: return verdict(text) ?: false
        val start = CLAUSE_END.findAll(text).lastOrNull { it.range.last < longest.first }?.let { it.range.last + 1 } ?: 0
        val end = CLAUSE_END.find(text, longest.last + 1)?.range?.first ?: text.length
        return verdict(text.substring(start, end)) ?: verdict(text) ?: false
    }

    /**
     * Place les étapes de tous les plats à rebours depuis [serveAt], pour qu'ils soient prêts ensemble. Le cuisinier ne
     * fait qu'une chose à la fois ; les cuissons et les repos se chevauchent.
     *
     * shortcut: un seul four ou quatre feux ne sont pas pris en compte, à ajouter si deux plats se les disputent souvent.
     */
    fun plan(dishes: List<List<TimedStep>>, serveAt: Int): List<Slot> {
        val busy = mutableListOf<Slot>()
        val placed = mutableListOf<Slot>()
        val next = IntArray(dishes.size) { dishes[it].lastIndex } // la prochaine étape à placer, en remontant
        val ready = IntArray(dishes.size) { serveAt } // l'heure à laquelle cette étape doit être finie
        while (true) {
            val candidates = dishes.indices.filter { next[it] >= 0 }.map { dish ->
                val step = dishes[dish][next[dish]]
                val end = if (step.handsOn) latestEnd(ready[dish], step.minutes, busy) else ready[dish]
                Slot(dish, step, end - step.minutes, end)
            }
            // La tâche qui peut finir le plus tard d'abord : on ne commence rien plus tôt que nécessaire.
            val slot = candidates.maxWithOrNull(compareBy<Slot> { it.end }.thenBy { it.start }) ?: break
            placed += slot
            if (slot.step.handsOn) busy += slot
            next[slot.dish]--
            ready[slot.dish] = slot.start
        }
        return placed.sortedWith(compareBy(Slot::start, Slot::end))
    }

    /** Le temps qu'il faut, du premier geste au service. */
    fun length(dishes: List<List<TimedStep>>): Int = -(plan(dishes, 0).minOfOrNull { it.start } ?: 0)

    /** La fin la plus tardive, avant [limit], d'une tâche de [minutes] qui ne chevauche aucune autre. */
    private fun latestEnd(limit: Int, minutes: Int, busy: List<Slot>): Int {
        var end = limit
        while (true) end = busy.filter { it.start < end && it.end > end - minutes }.minOfOrNull { it.start } ?: return end
    }
}
