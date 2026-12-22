package com.gabrielifrim.popote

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
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gabrielifrim.popote.ui.PopoteNavigation
import com.gabrielifrim.popote.ui.component.EmptyBowl
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.motion.LocalHapticsEnabled
import com.gabrielifrim.popote.ui.theme.PopoteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val app = application as PopoteApp
        // L'icône reste affichée pendant la reprise des recettes : jamais une liste vide par erreur.
        installSplashScreen().setKeepOnScreenCondition { app.startup.value == Startup.LOADING }
        super.onCreate(savedInstanceState)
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
                            Startup.READY -> PopoteNavigation(app)
                            Startup.FAILED -> StartFailed(app::start)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartFailed(retry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(28.dp), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        EmptyBowl()
        PopoteText(stringResource(R.string.start_failed_title), style = PopoteTheme.type.title, align = TextAlign.Center)
        PopoteText(stringResource(R.string.start_failed_text), color = PopoteTheme.colors.mute, align = TextAlign.Center)
        PopoteButton(stringResource(R.string.action_retry), retry)
    }
}
