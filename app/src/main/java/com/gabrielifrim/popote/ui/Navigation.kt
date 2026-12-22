package com.gabrielifrim.popote.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gabrielifrim.popote.OpenCooking
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.MessageHost
import com.gabrielifrim.popote.ui.component.Messages
import com.gabrielifrim.popote.ui.component.Tab
import com.gabrielifrim.popote.ui.cook.CookScreen
import com.gabrielifrim.popote.ui.cookwith.CookWithScreen
import com.gabrielifrim.popote.ui.edit.EditScreen
import com.gabrielifrim.popote.ui.home.HomeScreen
import com.gabrielifrim.popote.ui.imports.ImportScreen
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.recipe.RecipeScreen
import com.gabrielifrim.popote.ui.settings.SettingsScreen
import com.gabrielifrim.popote.ui.shopping.ShoppingScreen
import com.gabrielifrim.popote.ui.week.WeekScreen
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalShared = compositionLocalOf<SharedTransitionScope?> { null }
private val LocalScreen = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** La couverture d'une recette, la même de la liste à la fiche : elle vole de l'une à l'autre. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCover(recipeId: Long): Modifier {
    val shared = LocalShared.current ?: return this
    val screen = LocalScreen.current ?: return this
    if (!LocalMotionLevel.current.decorative) return this
    return with(shared) {
        this@sharedCover.sharedBounds(
            rememberSharedContentState("couverture-$recipeId"), screen,
            boundsTransform = { _, _ -> tween(Motion.TRANSITION_MS, easing = Motion.Transition) },
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(18.dp)),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PopoteNavigation(app: PopoteApp, opened: MutableStateFlow<OpenCooking?>) {
    val nav = rememberNavController()
    val open by opened.collectAsStateWithLifecycle()
    val level = LocalMotionLevel.current
    val fade = if (level.animates) (if (level.decorative) Motion.TRANSITION_MS else Motion.CALM_MS) else 0
    val messages = remember { Messages(app.scope) }
    SharedTransitionLayout {
        val shared = this
        Box(Modifier.fillMaxSize()) { CompositionLocalProvider(LocalShared provides shared, LocalMessages provides messages) {
            NavHost(nav, startDestination = "home", enterTransition = { fadeIn(tween(fade)) }, exitTransition = { fadeOut(tween(fade)) }) {
                val recipe: (Long) -> Unit = { nav.navigate("recipe/$it") }
                val back: () -> Unit = { nav.popBackStack() }
                val cook: (Long, Int) -> Unit = { id, servings -> nav.navigate("cook/$id/$servings/0") }
                // Les onglets ne s'empilent pas : retour depuis Semaine ou Courses mène aux recettes.
                val tab: (Tab) -> Unit = { nav.navigate(it.route) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } }
                composable(Tab.RECIPES.route) {
                    CompositionLocalProvider(LocalScreen provides this) { HomeScreen(app, tab, recipe, cook, open = { nav.navigate(it) }) }
                }
                composable(Tab.WEEK.route) { WeekScreen(app, tab, recipe) }
                composable(Tab.SHOPPING.route) { ShoppingScreen(app, tab) }
                composable("cookwith") { CompositionLocalProvider(LocalScreen provides this) { CookWithScreen(app, back, recipe) } }
                composable("settings") { SettingsScreen(app, back, openImport = { nav.navigate("import") }) }
                composable("import") { ImportScreen(app, back) }
                composable("edit/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry -> EditScreen(app, entry.arguments!!.getLong("id"), back) }
                composable("cook/{id}/{servings}/{step}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("servings") { type = NavType.IntType }, navArgument("step") { type = NavType.IntType })) { entry ->
                    val args = entry.arguments!!
                    CookScreen(app, args.getLong("id"), args.getInt("servings"), args.getInt("step"), onExit = back, onServed = back)
                }
                composable("recipe/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    CompositionLocalProvider(LocalScreen provides this) { val id = entry.arguments!!.getLong("id")
                        RecipeScreen(app, id, back, onEdit = { nav.navigate("edit/$id") }, onCook = { cook(id, it) })
                    }
                }
            }
            // Le graphe existe à partir d'ici : une notification de minuteur peut ouvrir son étape.
            LaunchedEffect(open) { open?.let { nav.navigate("cook/${it.recipeId}/${it.servings}/${it.step}") { launchSingleTop = true }; opened.value = null } }
            // Au-dessus des onglets et des boutons du bas.
            MessageHost(messages, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 72.dp))
        } }
    }
}
