package com.gabrielifrim.popote

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gabrielifrim.popote.ui.PopoteNavigation
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.ZoneHeader
import com.gabrielifrim.popote.ui.component.sides
import com.gabrielifrim.popote.ui.drawing.PlainHem
import com.gabrielifrim.popote.ui.motion.LocalHapticsEnabled
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val opened = MutableStateFlow<OpenCooking?>(null)
    private val shared = MutableStateFlow<String?>(null)

    private fun read(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> shared.value = intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
            OPEN_COOKING -> opened.value = OpenCooking(intent.getLongExtra(RECIPE, 0), intent.getIntExtra(SERVINGS, 1), intent.getIntExtra(STEP, 0))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val app = application as PopoteApp
        // L'icône reste affichée pendant la reprise des recettes : jamais une liste vide par erreur.
        installSplashScreen().setKeepOnScreenCondition { app.startup.value == Startup.LOADING }
        super.onCreate(savedInstanceState)
        // Android redonne la même demande après une rotation, un arrêt en arrière-plan ou depuis les applis récentes : on n'y répond qu'une fois.
        if (savedInstanceState == null) {
            if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) read(intent)
            app.timers.armRunning()
            app.plans.armNext()
        }
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            val startup by app.startup.collectAsStateWithLifecycle()
            val night = when (settings.theme) {
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            LaunchedEffect(night) {
                val bars = if (night) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(bars, bars)
            }
            PopoteTheme(night, settings.calm) {
                CompositionLocalProvider(LocalHapticsEnabled provides settings.haptics) {
                    Box(Modifier.fillMaxSize().background(PopoteTheme.colors.background)) {
                        when (startup) {
                            Startup.LOADING -> Unit
                            Startup.READY -> PopoteNavigation(app, opened, shared)
                            Startup.FAILED -> StartFailed(app::start)
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val OPEN_COOKING = "com.gabrielifrim.popote.OPEN_COOKING"
        const val RECIPE = "recipe"
        const val SERVINGS = "servings"
        const val STEP = "step"
    }
}

/** Une étape à rouvrir, depuis la notification d'un minuteur. */
data class OpenCooking(val recipeId: Long, val servings: Int, val step: Int)

@Composable
private fun StartFailed(retry: () -> Unit) {
    // Pas de bol : une erreur ne ressemble pas à un carnet vide.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ZoneHeader(stringResource(R.string.start_failed_title))
        PlainHem()
        Column(Modifier.sides().padding(vertical = 24.dp), Arrangement.spacedBy(20.dp)) {
            PopoteText(stringResource(R.string.start_failed_text))
            PopoteButton(stringResource(R.string.action_retry), retry, Modifier.fillMaxWidth())
        }
    }
}
