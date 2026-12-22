package com.gabrielifrim.popote.domain

/** Le rayon probable d'un ingrédient encore inconnu du catalogue. */
object Aisles {
    private val words: List<Pair<String, String>> = listOf(
        "Surgelés" to "surgelé, congelé, glace, glaçon",
        "Épicerie" to "lait de coco, crème de coco, huile, vinaigre, farine, sucre, sel, poivre, riz, pâtes, spaghetti, tagliatelle, lasagne, semoule, quinoa, boulgour, lentille, pois chiche, haricot rouge, haricot blanc, conserve, concentré, " +
            "coulis, bouillon, cube, épice, curry, cumin, paprika, cannelle, curcuma, muscade, moutarde, sauce, miel, sirop, confiture, chocolat, cacao, levure, maïzena, fécule, amande, noix, noisette, pignon, raisin sec, olive, câpre, " +
            "thon, sardine, anchois, café, thé, pain, chapelure, biscuit, vanille, flocon, sésame, tahin, ketchup, mayonnaise, gélatine, agar",
        "Crèmerie" to "œuf, lait, beurre, crème, yaourt, fromage, parmesan, gruyère, emmental, comté, mozzarella, feta, chèvre, ricotta, mascarpone, skyr, margarine, pâte brisée, pâte feuilletée, pâte sablée",
        "Viande & poisson" to "poulet, dinde, bœuf, veau, agneau, canard, viande, steak, lardon, jambon, saucisse, chorizo, merguez, poisson, saumon, cabillaud, colin, truite, crevette, moule, calamar, dorade, porc, blanc de poulet",
        "Fruits & légumes" to "tomate, oignon, ail, échalote, carotte, courgette, aubergine, poivron, pomme de terre, patate, champignon, salade, laitue, épinard, chou, brocoli, poireau, céleri, concombre, radis, betterave, navet, potiron, courge, " +
            "butternut, haricot vert, petit pois, avocat, citron, orange, pomme, poire, banane, fraise, framboise, pêche, abricot, mangue, ananas, basilic, persil, coriandre, menthe, thym, laurier, romarin, aneth, ciboulette, gingembre, piment, fenouil, asperge",
    ).flatMap { (aisle, list) -> list.split(", ").map { key(it) to aisle } }.sortedByDescending { it.first.length }

    private fun key(text: String) = fold(text).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.joinToString(" ", " ", " ") { if (it.length > 3) it.trimEnd('s', 'x') else it }

    /** Le mot le plus précis l'emporte : « lait de coco » est à l'épicerie, « lait » à la crèmerie. */
    fun guess(name: String): String = key(name).let { wanted -> words.firstOrNull { it.first in wanted }?.second } ?: RecipeVocabulary.DEFAULT_AISLE
}
