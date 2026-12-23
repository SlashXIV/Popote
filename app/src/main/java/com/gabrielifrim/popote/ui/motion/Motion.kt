package com.gabrielifrim.popote.ui.motion

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay

/** Langage de mouvement commun à la famille (atelier/DESIGN.md §5) : trois courbes, déclenchées par un geste. */
object Motion {
    val Enter = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)
    val Transition = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
    val Release = CubicBezierEasing(0.2f, 0.9f, 0.2f, 1.2f)

    const val ENTER_MS = 500
    const val TRANSITION_MS = 520

    /** La fiche se pose sous la couverture en vol : elle est là avant que l'image n'arrive. */
    const val UNDER_FLIGHT_MS = 260

    /** L'ourlet qui traverse d'un écran à l'autre : on le voit passer, on ne l'attend pas. */
    const val PASSAGE_MS = 420

    /** Durée unique de tout mouvement en ambiance sobre. */
    const val CALM_MS = 180
    const val STAGGER_MS = 60

    /** Au-delà, une cascade ferait attendre : le reste entre d'un bloc. */
    const val MAX_STAGGERED = 8
}

enum class MotionLevel {
    /** Ambiance expressive. */
    FULL,

    /** Ambiance sobre : fondus brefs. */
    REDUCED,

    /** « Supprimer les animations » du système : aucun mouvement, quelle que soit l'ambiance. */
    NONE;

    val decorative get() = this == FULL
    val animates get() = this != NONE
}

val LocalMotionLevel = staticCompositionLocalOf { MotionLevel.FULL }

@Composable
fun rememberMotionLevel(calm: Boolean): MotionLevel {
    val context = LocalContext.current
    val scale = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    return motionLevelOf(scale, calm)
}

fun motionLevelOf(systemScale: Float, calm: Boolean): MotionLevel = when {
    systemScale == 0f -> MotionLevel.NONE
    calm -> MotionLevel.REDUCED
    else -> MotionLevel.FULL
}

/** Un bol qui se pose : il descend sur le plan de travail, en cascade. Une seule fois : ni au retour sur l'écran, ni en tournant le téléphone. */
fun Modifier.settleIn(index: Int = 0, baseDelayMs: Int = 0): Modifier = composed {
    val level = LocalMotionLevel.current
    if (!level.animates) return@composed this
    var settled by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (settled) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (settled) return@LaunchedEffect
        settled = true
        delay((baseDelayMs + if (level.decorative) Motion.STAGGER_MS * index.coerceAtMost(Motion.MAX_STAGGERED) else 0).toLong())
        progress.animateTo(1f, tween(if (level.decorative) Motion.ENTER_MS else Motion.CALM_MS, easing = if (level.decorative) Motion.Release else Motion.Enter))
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        if (level.decorative) { val k = 1f + (1f - progress.value) * 0.22f; scaleX = k; scaleY = k; translationY = (progress.value - 1f) * 18f * density }
    }
}

/** Pression élastique : 0,97 en appui, retour avec un léger rebond. */
fun Modifier.pressScale(interaction: InteractionSource): Modifier = composed {
    val pressed by interaction.collectIsPressedAsState()
    val decorative = LocalMotionLevel.current.decorative
    val scale by animateFloatAsState(if (pressed && decorative) 0.97f else 1f, spring(dampingRatio = 0.55f, stiffness = 600f), label = "pression")
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Vibrations courtes, toutes au même endroit ; [enabled] suit le réglage « Vibrations ». */
class Haptics(private val view: View, private val enabled: Boolean) {
    /** Un choix, une coche. */
    fun tick() { if (enabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }

    /** Une réussite : recette enregistrée, plat servi. */
    fun confirm() {
        if (enabled) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
    }
}

val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val enabled = LocalHapticsEnabled.current
    return remember(view, enabled) { Haptics(view, enabled) }
}
