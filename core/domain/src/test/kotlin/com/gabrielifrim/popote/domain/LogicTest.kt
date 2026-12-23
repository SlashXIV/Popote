package com.gabrielifrim.popote.domain

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class LogicTest {
    @Test
    fun portions() {
        assertThat(scale(400.0, 2, 4)).isEqualTo(800.0)
        assertThat(scale(150.0, 3, 3)).isEqualTo(150.0)
        assertThat(scale(90.0, 2, 5)).isEqualTo(225.0)
        assertThat(scale(400.0, 0, 4)).isEqualTo(400.0) // pas de division par zéro
    }

    @Test
    fun etapes_sans_leur_numerotation() {
        assertThat(StepParser.parse("1. Mélanger\r\n2. Cuire\n3) Servir\n\n 4 - Ranger \n5.Laver")).containsExactly("Mélanger", "Cuire", "Servir", "Ranger", "Laver").inOrder()
        assertThat(StepParser.parse(null)).isEmpty()
    }

    @Test
    fun etapes_un_nombre_du_texte_reste() {
        for (step in listOf("2-3 minutes de repos", "10 – 15 min au four", "1.5 L d'eau à bouillir")) {
            assertWithMessage(step).that(StepParser.parse(step)).containsExactly(step)
            assertWithMessage(step).that(StepParser.parse("4. $step")).containsExactly(step)
        }
    }

    @Test
    fun quantites_affichees_et_lues() {
        val cases = listOf(
            Triple(4.0, "pièce", "4 pièces"), Triple(1.0, "pièce", "1 pièce"), Triple(1.5, "pièce", "1,5 pièce"), Triple(250.0, "g", "250 g"),
            Triple(2.0, "c. à soupe", "2 c. à soupe"), Triple(0.5, "L", "0,5 L"), Triple(3.0, null, "3"), Triple(1.0 / 3, "L", "0,33 L"), Triple(0.0, "g", ""),
        )
        for ((q, unit, expected) in cases) assertThat(QuantityFormat.label(q, unit)).isEqualTo(expected.replaceFirst(' ', '\u00A0'))
        assertThat(QuantityFormat.spokenLabel(200.0, "g")).isEqualTo("200 grammes")
        assertThat(QuantityFormat.spokenLabel(1.0, "g")).isEqualTo("1 gramme")
        assertThat(QuantityFormat.spokenLabel(2.0, "c. à soupe")).isEqualTo("2 cuillères à soupe")
        assertThat(QuantityFormat.spokenLabel(4.0, "pièce")).isEqualTo("4 pièces")
        assertThat(QuantityFormat.spokenLabel(3.0, null)).isEqualTo("3")
    }

    @Test
    fun decompte_garde_les_heures() {
        for ((s, text) in mapOf(299 to "04:59", 3599 to "59:59", 3600 to "1:00:00", 5400 to "1:30:00")) assertThat(QuantityFormat.countdown(s)).isEqualTo(text)
    }

    @Test
    fun recherche_sans_casse_ni_accents() {
        assertThat(matches("Tarte aux pommes", "tarte")).isTrue()
        assertThat(matches("Crêpes de la Chandeleur", "crepe")).isTrue()
        assertThat(matches("Œufs brouillés", "oeuf")).isTrue()
        assertThat(matches("Éclair au café", " ÉCLAIR ")).isTrue()
        assertThat(matches("Gratin", "tarte")).isFalse()
    }

    @Test
    fun ordre_du_dictionnaire_francais() {
        assertThat(listOf("Zeste", "abricot", "Éclair", "Tarte", "Crêpes").sortedWith(frenchOrder)).containsExactly("abricot", "Crêpes", "Éclair", "Tarte", "Zeste").inOrder()
    }

    private fun need(name: String, quantity: Double, unit: String?, aisle: String? = "Épicerie", origin: String = "Curry") = ShoppingNeed(name, aisle, quantity, unit, origin)

    @Test
    fun courses_additionnees_et_converties() {
        val lines = ShoppingList.build(
            listOf(
                need("Farine", 1.0, "kg", origin = "Pain"), need("Farine", 250.0, "g", origin = "Tarte"),
                need("Lait", 20.0, "cl"), need("Lait", 50.0, "ml"), need("Riz", 100.0, "g"), need("Riz", 150.0, "g"),
                need("Tomate", 2.0, "pièce"), need("Tomate", 200.0, "g"), need("Sel", 0.0, null, aisle = null),
            ),
        ).associateBy { it.name to it.unit }
        assertThat(lines.getValue("Farine" to "kg").quantity).isEqualTo(1.25)
        assertThat(lines.getValue("Farine" to "kg").origins).containsExactly("Pain", "Tarte").inOrder()
        assertThat(lines.getValue("Lait" to "ml").quantity).isEqualTo(250.0)
        assertThat(lines.getValue("Riz" to "g").quantity).isEqualTo(250.0)
        assertThat(lines.getValue("Tomate" to "pièce").quantity).isEqualTo(2.0) // unités incomparables : deux lignes
        assertThat(lines.getValue("Tomate" to "g").quantity).isEqualTo(200.0)
        assertThat(lines.getValue("Sel" to null).aisle).isEqualTo("Divers")
    }

    @Test
    fun courses_un_plat_prevu_deux_fois_compte_deux_fois_et_rayons_dans_l_ordre() {
        val lines = ShoppingList.build(listOf(need("Farine", 100.0, "g"), need("Farine", 100.0, "g"), need("Poire", 1.0, null, "Fruits & légumes"), need("Cacao", 1.0, "g")))
        assertThat(lines.map { it.name to it.quantity }).containsExactly("Cacao" to 1.0, "Farine" to 200.0, "Poire" to 1.0).inOrder()
    }

    @Test
    fun courses_les_plats_d_un_article_se_retrouvent() {
        fun recipe(title: String) = Recipe(title, 2, null, null, emptyList(), emptyList(), emptyList(), null)
        val curry = recipe("Curry"); val rice = recipe("Riz"); val riceAndPeas = recipe("Riz, pois et thym")
        val all = listOf(curry, rice, riceAndPeas)
        assertThat(ShoppingList.dishes("Riz, pois et thym, Curry, Riz", all)).containsExactly("Riz, pois et thym" to riceAndPeas, "Curry" to curry, "Riz" to rice).inOrder()
        assertThat(ShoppingList.dishes("Curry vert, Riz", all)).containsExactly("Curry vert" to null, "Riz" to rice).inOrder() // renommé depuis
        assertThat(ShoppingList.dishes("", all)).isEmpty()
    }

    @Test
    fun courses_un_plat_en_un_mot() {
        val cases = mapOf(
            "Curry de pois chiches" to "Curry", "Velouté d’asperges" to "Velouté", "Quiche lorraine" to "Quiche lorraine", "Poulet rôti au citron" to "Poulet rôti",
            "Pâtes à la carbonara" to "Pâtes", "Dessert" to "Dessert", "À la bonne soupe" to "À la bonne soupe",
        )
        for ((title, short) in cases) assertWithMessage(title).that(ShoppingList.shortTitle(title)).isEqualTo(short)
        val names = ShoppingList.shortTitles(listOf("Tarte aux pommes", "Curry de pois chiches", "Tarte au citron"))
        assertThat(names.values).containsExactly("Tarte aux pommes", "Curry", "Tarte au citron").inOrder() // deux tartes : le titre entier
    }

    @Test
    fun cuisiner_avec_la_plus_complete_d_abord() {
        fun recipe(title: String, vararg names: String) = Recipe(title, 2, null, null, emptyList(), names.map { IngredientLine(it, 1.0, null, "Divers") }, emptyList(), null)
        val all = listOf(recipe("Curry", "Tomates", "Riz", "Coco"), recipe("Salade", "Tomates"), recipe("Pain", "Farine"))
        val found = cookWith(all, setOf("tomates", "Riz"))
        assertThat(found.map { it.recipe.title to it.missing }).containsExactly("Salade" to emptyList<String>(), "Curry" to listOf("Coco")).inOrder()
        assertThat(cookWith(all, emptySet())).isEmpty()
    }

    @Test
    fun parcourir_recherche_filtre_et_tri() {
        fun recipe(title: String, minutes: Int?, at: Long, favorite: Boolean = false, tags: List<String> = emptyList(), ingredient: String = "Sel") =
            Recipe(title, 4, minutes, null, tags, listOf(IngredientLine(ingredient, 1.0, null, "Divers")), emptyList(), null, favorite, createdAt = at)
        val all = listOf(recipe("Éclair", 60, 1, tags = listOf("Dessert")), recipe("Zeste", null, 3), recipe("Dahl", 30, 2, favorite = true, ingredient = "Crème de coco"))
        fun titles(search: String = "", tags: Set<String> = emptySet(), sort: RecipeSort = RecipeSort.FAVORITES) = browse(all, search, tags, sort).map { it.title }

        assertThat(titles()).containsExactly("Dahl", "Zeste", "Éclair").inOrder()
        assertThat(titles(sort = RecipeSort.RECENT)).containsExactly("Zeste", "Dahl", "Éclair").inOrder()
        assertThat(titles(sort = RecipeSort.TITLE)).containsExactly("Dahl", "Éclair", "Zeste").inOrder()
        assertThat(titles(sort = RecipeSort.TIME)).containsExactly("Dahl", "Éclair", "Zeste").inOrder() // sans durée : en dernier
        assertThat(titles("creme")).containsExactly("Dahl")
        assertThat(titles(tags = setOf("Dessert"))).containsExactly("Éclair")
    }
}
