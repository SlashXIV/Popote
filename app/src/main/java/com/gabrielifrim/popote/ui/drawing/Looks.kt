package com.gabrielifrim.popote.ui.drawing

import androidx.compose.ui.graphics.Color
import com.gabrielifrim.popote.domain.fold
import java.util.concurrent.ConcurrentHashMap

/** La forme d'un ingrédient dans son bol. */
enum class Shape { POWDER, LIQUID, GRAIN, BALL, LEAF, SPRIG, SLICE, CUBE, TOMATO, STRIP, RING, CLOVE, MUSHROOM, WEDGE, CITRUS, STICK, EGG, BLOCK, SHAVING, FILLET, SQUARE }

/**
 * L'aspect d'un ingrédient. [size] : taille d'un morceau, en part du bol. [skin] : peau ou bord.
 * [flat] : aplatissement d'un grain. [seed] : le nom qui fixe le hasard du dessin.
 */
data class Look(val seed: String, val shape: Shape, val color: Color, val size: Float = 0f, val skin: Color = color, val flat: Float = 0f)

private fun look(seed: String, shape: Shape, color: Long, size: Float = 0f, skin: Long = color, flat: Float = 0f) =
    Look(seed, shape, Color(0xFF000000 or color), size, Color(0xFF000000 or skin), flat)

object Looks {
    // Aspect → mots qui le désignent. Le mot le plus long l'emporte : « lait de coco » avant « lait », « pomme de terre » avant « pomme ».
    private val dictionary: List<Pair<Look, String>> = listOf(
        look("Farine", Shape.POWDER, 0xF1E7D3) to "farine, maïzena, fécule, levure, semoule, poudre d'amande, chapelure, lait en poudre",
        look("Sucre", Shape.POWDER, 0xFBF6EA) to "sucre, sucre glace, noix de coco râpée",
        look("Cassonade", Shape.POWDER, 0xC98F4E) to "cassonade, sucre roux, vergeoise",
        look("Sel", Shape.POWDER, 0xFFFFFF) to "sel, fleur de sel, bicarbonate",
        look("Cannelle", Shape.POWDER, 0xA5602C) to "cannelle, muscade, quatre-épices, ras el hanout, garam masala",
        look("Curry", Shape.POWDER, 0xDE9A1B) to "curry, curcuma, safran",
        look("Cumin", Shape.POWDER, 0xA8793A) to "cumin, coriandre moulue, gingembre moulu, épice",
        look("Paprika", Shape.POWDER, 0xB23A20) to "paprika, piment, harissa",
        look("Poivre", Shape.POWDER, 0x5B4C44) to "poivre",
        look("Cacao", Shape.POWDER, 0x5A3221) to "cacao, café",
        look("Riz", Shape.GRAIN, 0xF4ECDB, .085f, flat = .42f) to "riz, quinoa, boulgour, orge, ébly",
        look("Riz rond", Shape.GRAIN, 0xF4ECDB, .085f, flat = .62f) to "riz rond, riz arborio, flocon, avoine",
        look("Lentilles corail", Shape.GRAIN, 0xEC8A50, .075f, flat = .8f) to "lentille corail",
        look("Lentilles", Shape.GRAIN, 0x6F7347, .075f, flat = .8f) to "lentille, sésame, graine",
        look("Pois chiches", Shape.BALL, 0xDDB26F, .125f) to "pois chiche, noisette, fève",
        look("Haricots rouges", Shape.BALL, 0x7A2B2B, .13f) to "haricot rouge, haricot noir, raisin sec, cranberry",
        look("Haricots blancs", Shape.BALL, 0xF0E4CB, .13f) to "haricot blanc, coco de paimpol, gnocchi",
        look("Petits pois", Shape.BALL, 0x7DB343, .12f) to "petit pois, edamame",
        look("Olives", Shape.BALL, 0x43324A, .15f, skin = 0x1E1420) to "olive, câpre",
        look("Myrtilles", Shape.BALL, 0x3F4A86, .15f) to "myrtille, mûre, cassis, raisin, cerise",
        look("Fraises", Shape.BALL, 0xD8324A, .19f) to "fraise, framboise, groseille, fruit rouge",
        look("Lait", Shape.LIQUID, 0xFCF8EF) to "lait, yaourt, fromage blanc, skyr, lait d'amande",
        look("Lait de coco", Shape.LIQUID, 0xFBF8F0) to "lait de coco, crème de coco",
        look("Crème", Shape.LIQUID, 0xFAEFDA) to "crème, mascarpone, ricotta, mayonnaise, béchamel, tahin",
        look("Huile d’olive", Shape.LIQUID, 0xCFAE2B) to "huile, huile d'olive",
        look("Bouillon", Shape.LIQUID, 0xCF9240) to "bouillon, fond de veau, cidre, jus de pomme, thé",
        look("Miel", Shape.LIQUID, 0xDB9017) to "miel, sirop, caramel, confiture d'abricot",
        look("Eau", Shape.LIQUID, 0xCFE3EA) to "eau",
        look("Vinaigre", Shape.LIQUID, 0x7C3A2C) to "vinaigre, sauce soja, sauce nuoc-mâm, balsamique, vanille",
        look("Coulis", Shape.LIQUID, 0xC7402B) to "coulis, sauce tomate, concentré de tomate, purée de tomate, passata, ketchup, tomate concassée",
        look("Moutarde", Shape.LIQUID, 0xD9AE2F) to "moutarde",
        look("Jus de citron", Shape.LIQUID, 0xF3E08A) to "jus de citron, jus d'orange",
        look("Coriandre", Shape.LEAF, 0x4F9433, .19f) to "coriandre, persil, menthe, cerfeuil",
        look("Basilic", Shape.LEAF, 0x3F8A34, .24f) to "basilic, laurier, sauge, estragon",
        look("Épinards", Shape.LEAF, 0x397A33, .30f) to "épinard, blette, chou kale, brocoli",
        look("Laitue", Shape.LEAF, 0x8DBB45, .36f) to "laitue, salade, roquette, mâche, chou, endive, poireau, céleri, fenouil",
        look("Thym", Shape.SPRIG, 0x6F8F4E, .42f) to "thym, romarin, bouquet garni, origan, herbe",
        look("Aneth", Shape.SPRIG, 0x5B9A3F, .46f) to "aneth, ciboulette",
        look("Courgette", Shape.SLICE, 0xE3E9B0, .27f, skin = 0x4F8130) to "courgette, concombre, cornichon, kiwi",
        look("Carotte", Shape.SLICE, 0xF29436, .22f, skin = 0xD9731D) to "carotte, patate douce, potiron, potimarron, butternut",
        look("Radis", Shape.SLICE, 0xFBF3F0, .20f, skin = 0xC93A5B) to "radis, navet, betterave",
        look("Banane", Shape.SLICE, 0xF8EBC0, .24f, skin = 0xE8C74A) to "banane, ananas",
        look("Saucisse", Shape.SLICE, 0xC96A52, .22f, skin = 0x9A4433) to "saucisse, chorizo, merguez, saucisson",
        look("Aubergine", Shape.CUBE, 0xEDE0BB, .20f, skin = 0x4B1F45) to "aubergine",
        look("Pommes de terre", Shape.CUBE, 0xF0D182, .20f, skin = 0xC79A48) to "pomme de terre, patate, gingembre",
        look("Poulet", Shape.CUBE, 0xEFCB9E, .23f, skin = 0xD9A765) to "poulet, dinde, volaille, tofu, veau, seitan",
        look("Bœuf", Shape.CUBE, 0x9C4437, .23f, skin = 0x7A2F27) to "bœuf, viande, agneau, canard, steak, kefta, lapin",
        look("Lardons", Shape.CUBE, 0xE59A86, .15f, skin = 0xF7DDCB) to "lardon, jambon, bacon, porc, allumette",
        look("Feta", Shape.CUBE, 0xFCF8EE, .20f, skin = 0xEDE3CF) to "feta, mozzarella, chèvre, halloumi, fromage frais",
        look("Avocat", Shape.CUBE, 0xBFD07A, .22f, skin = 0x5E7F35) to "avocat, mangue, melon",
        look("Pain", Shape.CUBE, 0xE2B777, .22f, skin = 0xA8703A) to "pain, croûton, brioche, biscuit, pâte brisée, pâte feuilletée, pâte sablée",
        look("Tomate", Shape.TOMATO, 0xD9412E, .36f) to "tomate, tomate cerise",
        look("Poivron", Shape.STRIP, 0xE2582C, .30f) to "poivron",
        look("Pâtes", Shape.STRIP, 0xEBC777, .34f) to "pâte, spaghetti, tagliatelle, nouille, vermicelle, lasagne, penne, macaroni, coquillette",
        look("Crevettes", Shape.STRIP, 0xF09A7C, .34f) to "crevette, gambas",
        look("Oignon", Shape.RING, 0xF5E9EE, .30f, skin = 0xA8537F) to "oignon, échalote",
        look("Oignon jaune", Shape.RING, 0xFBF4E1, .30f, skin = 0xC99C4B) to "oignon jaune, oignon blanc, oignon nouveau, calamar",
        look("Ail", Shape.CLOVE, 0xF6EDDD, .24f) to "ail, amande, noix, noix de cajou, pignon, cacahuète, pistache, moule",
        look("Champignons", Shape.MUSHROOM, 0xEADBC4, .27f) to "champignon, cèpe, girolle, shiitake, pleurote",
        look("Pommes", Shape.WEDGE, 0xF8EBBF, .32f, skin = 0xC5382F) to "pomme, pêche, abricot, nectarine, figue",
        look("Poires", Shape.WEDGE, 0xF8F0CE, .32f, skin = 0xA9B24A) to "poire, coing",
        look("Citron", Shape.CITRUS, 0xF5D142, .42f) to "citron, citron jaune",
        look("Citron vert", Shape.CITRUS, 0x9CC24A, .42f) to "citron vert, lime",
        look("Orange", Shape.CITRUS, 0xF2963A, .42f) to "orange, clémentine, mandarine, pamplemousse",
        look("Haricots verts", Shape.STICK, 0x5F9E3B, .42f) to "haricot vert, asperge",
        look("Œufs", Shape.EGG, 0xE7C39B, .34f) to "œuf, jaune d'œuf, blanc d'œuf",
        look("Beurre", Shape.BLOCK, 0xF8DD78, .40f) to "beurre, margarine, pâte d'amande",
        look("Parmesan", Shape.SHAVING, 0xF3DFA0, .26f) to "parmesan, gruyère, emmental, comté, fromage, cheddar, pecorino, raclette, reblochon",
        look("Thon", Shape.SHAVING, 0xCC9381, .27f) to "thon, sardine, anchois, maquereau",
        look("Saumon", Shape.FILLET, 0xF28A60, .62f) to "saumon, truite",
        look("Cabillaud", Shape.FILLET, 0xF3E6D8, .62f) to "cabillaud, poisson, colin, lieu, dorade, bar, merlu",
        look("Chocolat", Shape.SQUARE, 0x4C2B1C, .24f) to "chocolat, chocolat noir, pépite",
    ).flatMap { (look, words) -> words.split(", ").map { look to key(it) } }.sortedByDescending { it.second.length }

    // Ingrédient inconnu : l'aspect de son rayon.
    private val fallback = mapOf(
        "Fruits & légumes" to look("", Shape.CUBE, 0x8DB255, .20f, skin = 0x5F8A34), "Crèmerie" to look("", Shape.LIQUID, 0xFAEFDA),
        "Épicerie" to look("", Shape.POWDER, 0xD9B378), "Viande & poisson" to look("", Shape.CUBE, 0xD98A7A, .22f, skin = 0xB85F52),
        "Surgelés" to look("", Shape.CUBE, 0x9CC3DE, .20f, skin = 0x6E9FC2),
    )
    private val unknown = look("", Shape.POWDER, 0xC9C3B6)

    /** Mots sans accents ni pluriel, entourés d'espaces : « ail » ne se trouve pas dans « volaille ». */
    private fun key(text: String): String =
        fold(text).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.joinToString(" ", " ", " ") { if (it.length > 3) it.trimEnd('s', 'x') else it }

    private val known = ConcurrentHashMap<Pair<String, String?>, Look>()

    /** Gardé en mémoire : une recette demande l'aspect de ses ingrédients pour ses bols, sa couverture et chacune de ses bandes. */
    fun of(name: String, aisle: String?): Look = known.getOrPut(name to aisle) {
        val wanted = key(name)
        dictionary.firstOrNull { (_, word) -> word in wanted }?.first ?: (fallback[aisle] ?: unknown).copy(seed = name)
    }
}
