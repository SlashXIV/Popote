package com.gabrielifrim.popote

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** L'ordre est celui de la 1.x : la valeur enregistrée est un rang, il ne change pas. */
enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class AppSettings(val theme: ThemeChoice, val calm: Boolean, val haptics: Boolean)

/** Réglages, dans le fichier et sous les clés de Popote 1.x : la mise à jour garde les choix faits. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        AppSettings(
            theme = ThemeChoice.entries.getOrElse(prefs.getInt(THEME, 0)) { ThemeChoice.SYSTEM },
            calm = prefs.getBoolean(CALM, false),
            haptics = prefs.getBoolean(HAPTICS, true),
        ),
    )
    val settings: StateFlow<AppSettings> = state

    fun update(change: AppSettings.() -> AppSettings) {
        val next = state.value.change()
        prefs.edit { putInt(THEME, next.theme.ordinal); putBoolean(CALM, next.calm); putBoolean(HAPTICS, next.haptics) }
        state.value = next
    }

    private companion object {
        const val THEME = "ui.theme"
        const val CALM = "ui.sober"
        const val HAPTICS = "ui.haptics"
    }
}
