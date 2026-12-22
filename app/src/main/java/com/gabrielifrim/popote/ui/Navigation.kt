package com.gabrielifrim.popote.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.ui.home.HomeScreen
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.recipe.RecipeScreen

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
fun PopoteNavigation(app: PopoteApp) {
    val nav = rememberNavController()
    val level = LocalMotionLevel.current
    val fade = if (level.animates) (if (level.decorative) Motion.TRANSITION_MS else Motion.CALM_MS) else 0
    SharedTransitionLayout {
        CompositionLocalProvider(LocalShared provides this) {
            NavHost(nav, startDestination = "home", enterTransition = { fadeIn(tween(fade)) }, exitTransition = { fadeOut(tween(fade)) }) {
                composable("home") {
                    CompositionLocalProvider(LocalScreen provides this) { HomeScreen(app, openRecipe = { nav.navigate("recipe/$it") }) }
                }
                composable("recipe/{id}", listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    CompositionLocalProvider(LocalScreen provides this) { RecipeScreen(app, entry.arguments!!.getLong("id"), onBack = { nav.popBackStack() }) }
                }
            }
        }
    }
}
