package com.gabrielifrim.popote.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gabrielifrim.popote.OpenCooking
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.WebImporter
import com.gabrielifrim.popote.domain.RecipeTextFormat
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.MessageHost
import com.gabrielifrim.popote.ui.component.Messages
import com.gabrielifrim.popote.ui.component.Tab
import com.gabrielifrim.popote.ui.cook.CookScreen
import com.gabrielifrim.popote.ui.cookwith.CookWithScreen
import com.gabrielifrim.popote.ui.drawing.unveiled
import com.gabrielifrim.popote.ui.edit.EditScreen
import com.gabrielifrim.popote.ui.home.HomeScreen
import com.gabrielifrim.popote.ui.imports.ImportScreen
import com.gabrielifrim.popote.ui.journal.JournalScreen
import com.gabrielifrim.popote.ui.journal.ServedScreen
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.recipe.RecipeScreen
import com.gabrielifrim.popote.ui.settings.SettingsScreen
import com.gabrielifrim.popote.ui.shopping.ShoppingScreen
import com.gabrielifrim.popote.ui.table.AtTableScreen
import com.gabrielifrim.popote.ui.web.WebImportScreen
import com.gabrielifrim.popote.ui.week.WeekScreen
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalShared = compositionLocalOf<SharedTransitionScope?> { null }
private val LocalScreen = compositionLocalOf<AnimatedVisibilityScope?> { null }

private const val COOK = "cook/{id}/{servings}/{step}"
private const val RECIPE = "recipe/{id}"

/**
 * Le passage en cours. NavHost en choisit le sens, chaque page le lit en se dessinant : à l'aller celle qui arrive est découverte,
 * au retour celle qui part est recouverte, et l'ourlet repart d'où il venait.
 */
private class Passage {
    var back = false
    var hem = false
}

/** Une page de la navigation, et l'ourlet qui la découvre. */
@Composable
private fun AnimatedVisibilityScope.Page(passage: Passage, duration: Int, content: @Composable () -> Unit) {
    val shown = transition.animateFloat({ tween(duration, easing = Motion.Transition) }, "passage") { if (it == EnterExitState.Visible) 1f else 0f }
    CompositionLocalProvider(LocalScreen provides this) {
        val hem = Modifier.unveiled { if (passage.hem && (transition.targetState == EnterExitState.Visible) != passage.back) shown.value else 1f }
        // Le calque garde la page dessinée : l'ourlet traverse sans la refaire à chaque image.
        Box(Modifier.fillMaxSize().then(hem).graphicsLayer()) { content() }
    }
}

/** La couverture d'une recette, la même de la liste à la fiche : elle vole de l'une à l'autre. */
@Composable
fun Modifier.sharedCover(recipeId: Long): Modifier = shared("couverture-$recipeId")

/** Son ourlet l'accompagne. */
@Composable
fun Modifier.sharedHem(recipeId: Long): Modifier = shared("ourlet-$recipeId")

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.shared(key: String): Modifier {
    val shared = LocalShared.current ?: return this
    val screen = LocalScreen.current ?: return this
    if (!LocalMotionLevel.current.decorative) return this
    return with(shared) {
        this@shared.sharedBounds(
            rememberSharedContentState(key), screen,
            boundsTransform = { _, _ -> tween(Motion.TRANSITION_MS, easing = Motion.Transition) },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Crop), // carrée ou large, elle remplit son cadre : pas de jour avec l'ourlet
            clipInOverlayDuringTransition = OverlayClip(RectangleShape),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PopoteNavigation(app: PopoteApp, opened: MutableStateFlow<OpenCooking?>, shared: MutableStateFlow<String?>) {
    val nav = rememberNavController()
    val open by opened.collectAsStateWithLifecycle()
    val received by shared.collectAsStateWithLifecycle()
    val level = LocalMotionLevel.current
    val fade = if (level.animates) (if (level.decorative) Motion.UNDER_FLIGHT_MS else Motion.CALM_MS) else 0
    val passage = remember { Passage() }
    // De la liste à la fiche, c'est la couverture qui vole : un ourlet la couperait en route.
    fun AnimatedContentTransitionScope<NavBackStackEntry>.hem(back: Boolean): Boolean {
        passage.back = back
        passage.hem = level.decorative && setOf(initialState.destination.route, targetState.destination.route) != setOf(Tab.RECIPES.route, RECIPE)
        return passage.hem
    }
    // La page du dessus se découvre ou se fond ; celle du dessous attend, entière : jamais deux textes à demi effacés.
    fun AnimatedContentTransitionScope<NavBackStackEntry>.arrive(back: Boolean) = if (hem(back) || back) EnterTransition.None else fadeIn(tween(fade))
    fun AnimatedContentTransitionScope<NavBackStackEntry>.leave(back: Boolean) = if (hem(back) || !back) ExitTransition.None else fadeOut(tween(fade))
    val messages = remember { Messages(app.scope) }
    SharedTransitionLayout {
        val transitions = this
        Box(Modifier.fillMaxSize()) { CompositionLocalProvider(LocalShared provides transitions, LocalMessages provides messages) {
            NavHost(
                nav, startDestination = Tab.RECIPES.route,
                enterTransition = { arrive(back = false) }, exitTransition = { leave(back = false) }, popEnterTransition = { arrive(back = true) }, popExitTransition = { leave(back = true) },
                // Le geste de retour d'Android : l'ourlet suit le doigt.
                predictivePopEnterTransition = { arrive(back = true) }, predictivePopExitTransition = { leave(back = true) },
            ) {
                fun page(route: String, arguments: List<NamedNavArgument> = emptyList(), content: @Composable (NavBackStackEntry) -> Unit) =
                    composable(route, arguments) { entry -> Page(passage, if (level.decorative) Motion.PASSAGE_MS else fade) { content(entry) } }
                val recipe: (Long) -> Unit = { nav.navigate("recipe/$it") }
                val back: () -> Unit = { nav.popBackStack() }
                val cook: (Long, Int) -> Unit = { id, servings -> nav.navigate("cook/$id/$servings/0") }
                // Les onglets ne s'empilent pas : retour depuis Semaine ou Courses mène aux recettes.
                val tab: (Tab) -> Unit = { nav.navigate(it.route) { popUpTo(Tab.RECIPES.route) { saveState = true }; launchSingleTop = true; restoreState = true } }
                page(Tab.RECIPES.route) { HomeScreen(app, tab, recipe, cook, open = { nav.navigate(it) }) }
                page(Tab.WEEK.route) { WeekScreen(app, tab, recipe) }
                page(Tab.SHOPPING.route) { ShoppingScreen(app, tab) }
                page("cookwith") { CookWithScreen(app, back, recipe) }
                page("settings") { SettingsScreen(app, back, openImport = { nav.navigate("import") }) }
                page("import") { ImportScreen(app, back) }
                page("web?text={text}", listOf(navArgument("text") { defaultValue = "" })) { entry ->
                    WebImportScreen(app, entry.arguments?.getString("text").orEmpty(), back, onReview = { app.draft = it; nav.navigate("edit/0") { popUpTo(entry.destination.id) { inclusive = true } } }, onPaste = { nav.navigate("import") { popUpTo(entry.destination.id) { inclusive = true } } })
                }
                page("served/{id}/{servings}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("servings") { type = NavType.IntType })) { entry ->
                    ServedScreen(app, entry.arguments!!.getLong("id"), entry.arguments!!.getInt("servings"), back)
                }
                page("journal/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry -> JournalScreen(app, entry.arguments!!.getLong("id"), back) }
                page("table/{id}/{servings}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("servings") { type = NavType.IntType })) { entry ->
                    AtTableScreen(app, entry.arguments!!.getLong("id"), entry.arguments!!.getInt("servings"), back, cook = { id, servings, step -> nav.navigate("cook/$id/$servings/$step") })
                }
                page("edit/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry -> EditScreen(app, entry.arguments!!.getLong("id"), back) }
                page(COOK, listOf(navArgument("id") { type = NavType.LongType }, navArgument("servings") { type = NavType.IntType }, navArgument("step") { type = NavType.IntType })) { entry ->
                    val args = entry.arguments!!
                    CookScreen(app, args.getLong("id"), args.getInt("servings"), args.getInt("step"), onExit = back, onServed = { nav.navigate("served/${args.getLong("id")}/${args.getInt("servings")}") { popUpTo(entry.destination.id) { inclusive = true } } })
                }
                page(RECIPE, listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    val id = entry.arguments!!.getLong("id")
                    RecipeScreen(app, id, back, onEdit = { nav.navigate("edit/$id") }, onCook = { cook(id, it) }, onTable = { nav.navigate("table/$id/$it") }, onJournal = { nav.navigate("journal/$id") })
                }
            }
            // Le graphe existe à partir d'ici : une notification de minuteur peut ouvrir son étape.
            // Un autre plat s'ouvre par-dessus : retour ramène au premier, à son étape. Le même plat change d'étape.
            LaunchedEffect(open) {
                open?.let {
                    val top = nav.currentBackStackEntry
                    val same = top?.destination?.route == COOK && top.arguments?.getLong("id") == it.recipeId
                    nav.navigate("cook/${it.recipeId}/${it.servings}/${it.step}") { if (same) popUpTo(COOK) { inclusive = true } }
                    opened.value = null
                }
            }
            LaunchedEffect(received) {
                received?.let { text ->
                    // Un lien se lit sur sa page ; un texte au format de Popote va droit à l'import.
                    if (WebImporter.linkIn(text) != null && RecipeTextFormat.parseMany(text).isEmpty()) nav.navigate("web?text=${Uri.encode(text)}") else { app.sharedText = text; nav.navigate("import") }
                    shared.value = null
                }
            }
            // Au-dessus des onglets et des boutons du bas.
            MessageHost(messages, Modifier.align(Alignment.BottomCenter))
        } }
    }
}
