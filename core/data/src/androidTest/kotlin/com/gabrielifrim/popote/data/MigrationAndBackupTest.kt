package com.gabrielifrim.popote.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.Recipe
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Les recettes n'existent qu'ici : ni la mise à jour depuis la 1.5 ni une restauration ne doivent en perdre. */
@RunWith(AndroidJUnit4::class)
class MigrationAndBackupTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val photos = context.filesDir
    private val old = File(context.filesDir, Popote1Import.OLD_NAME)
    private lateinit var db: PopoteDatabase
    private lateinit var repository: RecipeRepository
    private lateinit var backup: BackupArchive

    @Before
    fun open() {
        clean()
        db = PopoteDatabase.open(context)
        repository = RecipeRepository(db, photos)
        backup = BackupArchive(context, db, photos)
    }

    @After
    fun close() {
        db.close()
        clean()
    }

    private fun clean() {
        context.deleteDatabase(PopoteDatabase.NAME)
        context.filesDir.listFiles()?.filter { it.isFile }?.forEach { it.delete() }
        context.getSharedPreferences("popote1", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun SQLiteDatabase.put(table: String, vararg values: Pair<String, Any?>) = insertOrThrow(
        table, null, ContentValues().apply { values.forEach { (k, v) -> when (v) { null -> putNull(k); is String -> put(k, v); is Int -> put(k, v); is Double -> put(k, v) } } },
    )

    /** Une base 1.5 comme sur le téléphone : photo présente ou disparue, œ, repas en double, articles cochés. */
    private fun popote15(file: File = old, wal: Boolean = false, keepOpen: Boolean = false): SQLiteDatabase {
        val sqlite = SQLiteDatabase.openOrCreateDatabase(file, null)
        if (wal) sqlite.enableWriteAheadLogging()
        instrumentation.context.assets.open("popote-1.5.sql").bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("--") }.forEach(sqlite::execSQL)
        sqlite.put("Ingredients", "Id" to 1, "Name" to "Farine", "Aisle" to "Épicerie")
        sqlite.put("Ingredients", "Id" to 2, "Name" to "Œufs", "Aisle" to "Crèmerie")
        sqlite.put("Ingredients", "Id" to 3, "Name" to "Safran", "Aisle" to null) // plus utilisé par aucune recette
        sqlite.put("Ingredients", "Id" to 4, "Name" to "Oeufs", "Aisle" to "Divers") // le même, tapé sans la ligature
        sqlite.put("Tags", "Id" to 1, "Name" to "Été")
        sqlite.put("Tags", "Id" to 2, "Name" to "Rapide")
        sqlite.put(
            "Recipes", "Id" to 7, "Title" to "Tarte d'été", "Instructions" to "1. Étaler la pâte\n2-3 minutes de repos\n\nCuire", "Servings" to 6, "PrepMinutes" to 15, "CookMinutes" to null,
            "PhotoPath" to "/data/user/0/onl.nci.popote/files/recipe_abc.heic", "CreatedAt" to "2026-10-21 13:11:47.5494057", "IsFavorite" to 1, "Notes" to "Moins de sucre",
        )
        sqlite.put("Recipes", "Id" to 9, "Title" to "Omelette", "Instructions" to null, "Servings" to 2, "PhotoPath" to "/data/x/recipe_disparue.jpg", "CreatedAt" to "2026-07-04 08:00:00")
        sqlite.put("RecipeIngredients", "RecipeId" to 7, "IngredientId" to 2, "Quantity" to 3.0, "Unit" to null)
        sqlite.put("RecipeIngredients", "RecipeId" to 7, "IngredientId" to 1, "Quantity" to 0.25, "Unit" to "kg")
        sqlite.put("RecipeIngredients", "RecipeId" to 9, "IngredientId" to 4, "Quantity" to 4.0, "Unit" to "pièce")
        sqlite.put("RecipeTags", "RecipeId" to 7, "TagId" to 2)
        sqlite.put("RecipeTags", "RecipeId" to 7, "TagId" to 1)
        for (day in listOf("2026-12-22", "2026-12-24")) sqlite.put("PlannedMeals", "Date" to "$day 00:00:00", "RecipeId" to 7)
        sqlite.put("ShoppingListItems", "Name" to "Éponges", "Aisle" to "Divers", "Quantity" to 0.0, "IsChecked" to 1, "IsManual" to 1)
        if (!keepOpen) { sqlite.close(); File(file.path + "-journal").delete() }
        return sqlite
    }

    private suspend fun assertPopote15Imported(base: PopoteDatabase) {
        val recipes = base.recipes().all().first().map { it.toRecipe() }.associateBy { it.id }
        assertThat(recipes.keys).containsExactly(7L, 9L)
        assertThat(recipes[7]).isEqualTo(
            Recipe(
                "Tarte d'été", 6, 15, null, listOf("Été", "Rapide"),
                listOf(IngredientLine("Œufs", 3.0, null, "Crèmerie"), IngredientLine("Farine", 0.25, "kg", "Épicerie")),
                listOf("Étaler la pâte", "2-3 minutes de repos", "Cuire"), "Moins de sucre", favorite = true, photo = "recipe_abc.heic",
                createdAt = Instant.parse("2026-10-21T13:11:47.549Z").toEpochMilli(), id = 7,
            ),
        )
        assertThat(recipes.getValue(9).photo).isNull() // fichier disparu
        assertThat(recipes.getValue(9).ingredients).containsExactly(IngredientLine("Œufs", 4.0, "pièce", "Crèmerie"))
        assertThat(base.recipes().ingredientsNow().map { it.name to it.aisle }).containsExactly("Farine" to "Épicerie", "Œufs" to "Crèmerie", "Safran" to "Divers")
        assertThat(base.planning().meals(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27)).first().map { Triple(it.date.dayOfMonth, it.recipeId, it.servings) })
            .containsExactly(Triple(22, 7L, 6), Triple(24, 7L, 6)).inOrder()
        assertThat(base.shopping().all().first().map { Triple(it.name, it.checked, it.manual) }).containsExactly(Triple("Éponges", true, true))
    }

    @Test
    fun mise_a_jour_depuis_la_1_5_reprend_tout_sans_toucher_a_l_ancienne_base() = runTest {
        File(photos, "recipe_abc.heic").writeBytes(byteArrayOf(1, 2, 3))
        popote15()
        val before = old.readBytes()

        Popote1Import(context, db, photos).runOnce()

        assertPopote15Imported(db)
        assertThat(old.readBytes()).isEqualTo(before)
        assertThat(photos.list()!!.toList()).containsExactly("recipe_abc.heic", Popote1Import.OLD_NAME)
    }

    @Test
    fun les_dernieres_recettes_du_journal_wal_sont_reprises() = runTest {
        File(photos, "recipe_abc.heic").writeBytes(byteArrayOf(1))
        val live = popote15(wal = true, keepOpen = true) // jamais fermée : comme une app tuée
        assertThat(File(old.path + "-wal").length()).isGreaterThan(0)
        Popote1Import(context, db, photos).runOnce()
        live.close()
        assertPopote15Imported(db)
    }

    @Test
    fun la_reprise_ne_se_rejoue_pas() = runTest {
        popote15()
        Popote1Import(context, db, photos).runOnce()
        for (id in listOf(7L, 9L)) repository.delete(repository.recipe(id).first()!!)
        Popote1Import(context, db, photos).runOnce()
        assertThat(db.recipes().count()).isEqualTo(0) // supprimées exprès : elles ne reviennent pas
    }

    @Test
    fun une_ancienne_base_illisible_laisse_la_nouvelle_vide_et_reessaiera() = runTest {
        old.writeText("pas une base")
        assertThat(runCatching { Popote1Import(context, db, photos).runOnce() }.isFailure).isTrue()
        assertThat(db.recipes().count()).isEqualTo(0)
        assertThat(old.readText()).isEqualTo("pas une base")
        old.delete(); popote15()
        Popote1Import(context, db, photos).runOnce()
        assertThat(db.recipes().count()).isEqualTo(2)
    }

    private suspend fun reopened(check: suspend (PopoteDatabase) -> Unit) {
        db.close()
        db = PopoteDatabase.open(context)
        check(db)
    }

    @Test
    fun sauvegarde_2_0_aller_retour_avec_photo() = runTest {
        File(photos, "recipe_abc.heic").writeBytes(byteArrayOf(1, 2, 3))
        popote15()
        Popote1Import(context, db, photos).runOnce()
        val archive = ByteArrayOutputStream().also { backup.write(it) }.toByteArray()

        repository.delete(repository.recipe(7).first()!!)
        File(photos, "recipe_abc.heic").delete()
        assertThat(backup.inspect(ByteArrayInputStream(archive))).isEqualTo(BackupCheck.Ready(recipes = 2, photos = 1))
        assertThat(db.recipes().count()).isEqualTo(1) // vérifier ne change rien
        backup.replace()

        reopened { assertPopote15Imported(it) }
        assertThat(File(photos, "recipe_abc.heic").readBytes()).isEqualTo(byteArrayOf(1, 2, 3))
        assertThat(File(photos, BackupArchive.PREVIOUS).exists()).isTrue()
    }

    private fun zip(vararg entries: Pair<String, ByteArray>) = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip -> for ((name, bytes) in entries) { zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry() } }
    }.toByteArray()

    @Test
    fun sauvegardes_1_x_zip_et_db3_restaurees() = runTest {
        val file = File(context.cacheDir, "ancienne.db3").apply { delete() }
        popote15(file)
        val bytes = file.readBytes()
        file.delete()

        assertThat(backup.inspect(ByteArrayInputStream(bytes))).isEqualTo(BackupCheck.Ready(recipes = 2, photos = 0))
        val archive = zip(Popote1Import.OLD_NAME to bytes, "recipe_abc.heic" to byteArrayOf(1), "script.sh" to byteArrayOf(9), "sous/recipe_x.jpg" to byteArrayOf(9))
        assertThat(backup.inspect(ByteArrayInputStream(archive))).isEqualTo(BackupCheck.Ready(recipes = 2, photos = 1))
        backup.replace()

        reopened { assertPopote15Imported(it) }
        assertThat(photos.list()!!.toList()).containsExactly("recipe_abc.heic", BackupArchive.PREVIOUS)
    }

    @Test
    fun fichiers_refuses_sans_rien_changer() = runTest {
        repository.save(Recipe("Soupe", 2, null, null, emptyList(), emptyList(), listOf("Cuire"), null))
        val archive = ByteArrayOutputStream().also { backup.write(it) }.toByteArray()
        val foreign = File(context.cacheDir, "autre.db").apply { delete() }
        SQLiteDatabase.openOrCreateDatabase(foreign, null).use { it.execSQL("CREATE TABLE reglages (id INTEGER)"); it.version = 1 }
        val newer = File(context.cacheDir, "futur.db").apply { delete() }
        SQLiteDatabase.openOrCreateDatabase(newer, null).use { it.execSQL("CREATE TABLE recipe (id INTEGER)"); it.version = 99 }

        val refused = mapOf(
            "texte" to "pas une base".toByteArray(), "vide" to ByteArray(0), "zip sans base" to zip("note.txt" to byteArrayOf(1)),
            "archive tronquée" to archive.copyOf(archive.size / 2), "base d'une autre app" to foreign.readBytes(), "autre app dans un zip" to zip(PopoteDatabase.NAME to foreign.readBytes()),
            // Android 14 et plus refuse l'archive entière ; avant, seule l'entrée est ignorée.
            "chemin qui sort de l'app" to zip(PopoteDatabase.NAME to archive, "../recipe_evasion.jpg" to byteArrayOf(9)),
        )
        for ((name, bytes) in refused) assertWithMessage(name).that(backup.inspect(ByteArrayInputStream(bytes))).isEqualTo(BackupCheck.NotPopote)
        assertThat(backup.inspect(ByteArrayInputStream(zip(PopoteDatabase.NAME to newer.readBytes())))).isEqualTo(BackupCheck.TooNew)
        assertThat(db.recipes().count()).isEqualTo(1)
        foreign.delete(); newer.delete()
    }

    @Test
    fun enregistrer_reutilise_le_catalogue_et_garde_l_ordre() = runTest {
        fun recipe(vararg names: String, id: Long = 0) = Recipe("T", 2, null, null, listOf("Rapide", "rapide "), names.map { IngredientLine(it, 1.0, "g", "Épicerie") }, listOf("Cuire"), " ", id = id)
        val id = repository.save(recipe("creme", "Sucre", "Crème", " "))
        val saved = repository.recipe(id).first()!!
        assertThat(saved.ingredients.map { it.name }).containsExactly("Crème", "Sucre", "Crème").inOrder()
        assertThat(saved.tags).containsExactly("Rapide")
        assertThat(saved.notes).isNull()

        assertThat(repository.save(recipe("CREME", id = id).copy(createdAt = saved.createdAt))).isEqualTo(id)
        assertThat(db.recipes().count()).isEqualTo(1)
        assertThat(repository.recipe(id).first()!!.ingredients.map { it.name }).containsExactly("Crème") // l'accent n'est pas perdu
    }

    private fun dish(title: String, vararg lines: IngredientLine) = Recipe(title, 2, null, null, emptyList(), lines.toList(), emptyList(), null)

    @Test
    fun courses_ajouter_un_plat_garde_les_coches_sauf_s_il_en_faut_plus() = runTest {
        val shopping = ShoppingRepository(db)
        val farine = { q: Double, unit: String -> IngredientLine("Farine", q, unit, "Épicerie") }
        val pain = repository.save(dish("Pain", farine(500.0, "g"), IngredientLine("Sel", 0.0, null, "Épicerie")))
        val tarte = repository.save(dish("Tarte", farine(1.0, "kg"), IngredientLine("Poires", 3.0, null, "Fruits & légumes")))
        suspend fun list() = shopping.items.first().associate { it.name to Triple(it.quantity, it.unit, it.checked) }
        suspend fun take(name: String) = shopping.setChecked(shopping.items.first().single { it.name == name }.id, true)

        shopping.addManual("éponges")
        shopping.setDish(pain, 2)
        take("Farine"); take("Sel"); take("Éponges")
        shopping.setDish(tarte, 4)
        assertThat(list()).containsExactly(
            "Farine", Triple(2.5, "kg", false), // il en faut plus : à reprendre
            "Sel", Triple(0.0, null, true), "Éponges", Triple(0.0, null, true), "Poires", Triple(6.0, null, false),
        )
        shopping.setDish(tarte, 4) // le même plat, pas deux fois
        assertThat(list().getValue("Farine").first).isEqualTo(2.5)
        shopping.removeDish(tarte)
        assertThat(list().keys).containsExactly("Farine", "Sel", "Éponges")
        assertThat(list().getValue("Farine")).isEqualTo(Triple(500.0, "g", false))

        val before = shopping.clear()
        assertThat(list()).isEmpty()
        shopping.restore(before)
        assertThat(list().keys).containsExactly("Farine", "Sel", "Éponges")
    }

    @Test
    fun courses_de_la_semaine_chaque_repas_compte_et_se_met_a_jour() = runTest {
        val shopping = ShoppingRepository(db)
        val planning = PlanningRepository(db)
        val pain = repository.save(dish("Pain", IngredientLine("Farine", 500.0, "g", "Épicerie")))
        val monday = LocalDate.of(2026, 12, 21)
        suspend fun flour() = shopping.items.first().singleOrNull()?.let { it.quantity to it.unit }
        planning.add(monday, pain, 2); planning.add(monday.plusDays(1), pain, 2)
        shopping.addMeals(planning.meals(monday, monday.plusDays(6)).first())
        assertThat(flour()).isEqualTo(1.0 to "kg")
        planning.setServings(planning.meals(monday, monday).first().single().id, 6)
        shopping.addMeals(planning.meals(monday, monday.plusDays(6)).first()) // même semaine : remplacée, pas ajoutée
        assertThat(flour()).isEqualTo(2.0 to "kg")
    }

    @Test
    fun annuler_une_suppression_remet_la_recette_et_ses_repas() = runTest {
        val planning = PlanningRepository(db)
        val day = LocalDate.of(2026, 12, 23)
        val id = repository.save(dish("Pain", IngredientLine("Farine", 500.0, "g", "Épicerie")).copy(favorite = true))
        planning.add(day, id, 3)
        db.journal().upsert(listOf(CookedEntity(recipeId = id, at = 5, servings = 3, note = "Bon", photo = "recipe_c.jpg")))
        val recipe = repository.recipe(id).first()!!
        val deleted = repository.delete(recipe)
        assertThat(planning.meals(day, day).first()).isEmpty()
        repository.restore(deleted)
        assertThat(repository.recipe(id).first()).isEqualTo(recipe)
        assertThat(planning.meals(day, day).first().single().servings).isEqualTo(3)
        assertThat(db.journal().of(id).first().single().note).isEqualTo("Bon")
        assertThat(db.recipes().photos()).containsExactly("recipe_c.jpg") // la photo du carnet n'est pas orpheline
    }

    @Test
    fun seules_les_photos_orphelines_sont_effacees() = runTest {
        for (name in listOf("recipe_a.jpg", "recipe_b.jpg", "recipe_a.min.jpg", "autre.txt", "recipe_brouillon.jpg")) File(photos, name).writeBytes(byteArrayOf(1))
        for (file in photos.listFiles()!!) if (file.name != "recipe_brouillon.jpg") file.setLastModified(System.currentTimeMillis() - 2 * 24 * 3_600_000L)
        repository.save(Recipe("Soupe", 2, null, null, emptyList(), emptyList(), emptyList(), null, photo = "recipe_a.jpg"))
        repository.deleteOrphanPhotos()
        assertThat(photos.list()!!.toList()).containsExactly("recipe_a.jpg", "autre.txt", "recipe_brouillon.jpg")
    }
}
