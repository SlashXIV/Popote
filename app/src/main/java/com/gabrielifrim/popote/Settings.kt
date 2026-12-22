package com.gabrielifrim.popote

import android.content.Context
import androidx.core.content.edit
import com.gabrielifrim.popote.domain.RecipeSort
import com.gabrielifrim.popote.domain.RecipeVocabulary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** L'ordre est celui de la 1.x : la valeur enregistrée est un rang, il ne change pas. */
enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class AppSettings(val theme: ThemeChoice, val calm: Boolean, val haptics: Boolean, val aisles: List<String>, val sort: RecipeSort, val web: Boolean)

/** Réglages, dans le fichier et sous les clés de Popote 1.x : la mise à jour garde les choix faits. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        AppSettings(
            theme = ThemeChoice.entries.getOrElse(prefs.getInt(THEME, 0)) { ThemeChoice.SYSTEM },
            calm = prefs.getBoolean(CALM, false),
            haptics = prefs.getBoolean(HAPTICS, true),
            // Un rayon ajouté par une mise à jour se range à la fin, il ne disparaît pas.
            aisles = prefs.getString(AISLES, null)?.split('\n').orEmpty().filter { it in RecipeVocabulary.aisles }.let { it + (RecipeVocabulary.aisles - it.toSet()) },
            sort = RecipeSort.entries.find { it.name == prefs.getString(SORT, null) } ?: RecipeSort.FAVORITES,
            web = prefs.getBoolean(WEB, true),
        ),
    )
    val settings: StateFlow<AppSettings> = state

    fun update(change: AppSettings.() -> AppSettings) {
        val next = state.value.change()
        prefs.edit { putInt(THEME, next.theme.ordinal); putBoolean(CALM, next.calm); putBoolean(HAPTICS, next.haptics); putString(AISLES, next.aisles.joinToString("\n")); putString(SORT, next.sort.name); putBoolean(WEB, next.web) }
        state.value = next
    }

    private companion object {
        const val THEME = "ui.theme"
        const val CALM = "ui.sober"
        const val HAPTICS = "ui.haptics"
        const val AISLES = "aisles"
        const val SORT = "sort"
        const val WEB = "web"
    }
}
