package com.gabrielifrim.popote

import android.app.Application
import android.util.Log
import com.gabrielifrim.popote.data.BackupArchive
import com.gabrielifrim.popote.data.PlanningRepository
import com.gabrielifrim.popote.data.Popote1Import
import com.gabrielifrim.popote.data.PopoteDatabase
import com.gabrielifrim.popote.data.RecipeRepository
import com.gabrielifrim.popote.data.ShoppingRepository
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.plan.MealPlans
import com.gabrielifrim.popote.timer.Timers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class Startup { LOADING, READY, FAILED }

/** Tient ce que toute l'app partage : la base, les recettes, les réglages. */
class PopoteApp : Application() {
    val database by lazy { PopoteDatabase.open(this) }
    val recipes by lazy { RecipeRepository(database, filesDir) }
    val planning by lazy { PlanningRepository(database) }
    val shopping by lazy { ShoppingRepository(database) }
    val backup by lazy { BackupArchive(this, database, filesDir) }
    val photos by lazy { PhotoStore(this) }
    val journal by lazy { database.journal() }
    val timers by lazy { Timers(this) }
    val plans by lazy { MealPlans(this) }

    /** Recette lue sur une page, en route vers le formulaire. */
    var draft: Recipe? = null

    /** Texte partagé vers Popote, en route vers l'import. */
    var sharedText: String? = null
    val settings by lazy { SettingsStore(this) }

    /** Pour ce qui doit finir même si l'écran se ferme. */
    val scope = MainScope()
    private val state = MutableStateFlow(Startup.LOADING)
    val startup: StateFlow<Startup> = state

    override fun onCreate() {
        super.onCreate()
        start()
    }

    /** Reprend les recettes de la 1.x avant d'ouvrir l'app. En cas d'échec, l'ancienne base reste intacte et on peut réessayer. */
    fun start() {
        state.value = Startup.LOADING
        scope.launch(Dispatchers.IO) {
            state.value = runCatching { Popote1Import(this@PopoteApp, database, filesDir).runOnce() }
                .onFailure { Log.e("Popote", "Reprise de la 1.x impossible", it) }
                .fold({ Startup.READY }, { Startup.FAILED })
            // Seulement une fois les recettes reprises : avant, toutes les photos sembleraient orphelines.
            if (state.value == Startup.READY) recipes.deleteOrphanPhotos()
        }
    }
}
