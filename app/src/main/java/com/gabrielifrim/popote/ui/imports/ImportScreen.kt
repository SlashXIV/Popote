package com.gabrielifrim.popote.ui.imports

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.domain.ImportWarning
import com.gabrielifrim.popote.domain.ImportWarningKind
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.RecipeTextFormat
import com.gabrielifrim.popote.domain.RecipeVocabulary
import com.gabrielifrim.popote.domain.fold
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.Field
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.Icon
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.PushedScreen
import com.gabrielifrim.popote.ui.drawing.Hem
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.theme.PopoteShapes
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class Candidate(val recipe: Recipe, val warnings: List<ImportWarning>, val duplicate: Boolean, val selected: Boolean) {
    val canSave get() = recipe.title.isNotEmpty()
}

class ImportViewModel(private val app: PopoteApp) : ViewModel() {
    val tags = app.recipes.tags
    var candidates by mutableStateOf<List<Candidate>?>(null)
        private set

    /** Un titre déjà connu est signalé et décoché : rien n'est jamais écrasé. */
    fun read(text: String) = viewModelScope.launch {
        val known = app.recipes.recipes.first().mapTo(HashSet()) { fold(it.title) }
        val imports = RecipeTextFormat.parseMany(text).ifEmpty { listOf(RecipeTextFormat.parse(text)).filter { it.recipe.ingredients.isNotEmpty() || it.recipe.steps.isNotEmpty() } }
        candidates = imports.map { import ->
            val duplicate = !known.add(fold(import.recipe.title))
            Candidate(import.recipe, import.warnings, duplicate, selected = import.recipe.title.isNotEmpty() && !duplicate)
        }
    }

    fun toggle(index: Int) { candidates = candidates?.mapIndexed { i, c -> if (i == index) c.copy(selected = !c.selected) else c } }

    fun save(done: (Int) -> Unit) = viewModelScope.launch {
        val chosen = candidates.orEmpty().filter { it.selected && it.canSave }
        for (candidate in chosen) app.recipes.save(candidate.recipe)
        done(chosen.size)
    }
}

@Composable
fun ImportScreen(app: PopoteApp, onBack: () -> Unit) {
    val model = viewModel { ImportViewModel(app) }
    val clipboard = LocalClipboard.current
    val messages = LocalMessages.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val tags by model.tags.collectAsStateWithLifecycle(emptyList())
    var text by rememberSaveable { mutableStateOf(app.sharedText.orEmpty()) }
    // Un texte partagé, ou retrouvé après l'arrêt de l'app.
    LaunchedEffect(Unit) { if (text.isNotBlank() && model.candidates == null) model.read(text); app.sharedText = null }
    val instructions = aiInstructions(tags) + "\n" + stringResource(R.string.ai_ask_many)
    val copied = stringResource(R.string.ai_copied)
    val candidates = model.candidates
    val count = candidates.orEmpty().count { it.selected && it.canSave }
    val savedText = pluralStringResource(R.plurals.import_saved, count, count)

    PushedScreen(
        stringResource(R.string.import_title), onBack,
        bottom = if (count == 0) null else { { PopoteButton(pluralStringResource(R.plurals.import_save, count, count), { model.save { haptics.confirm(); messages.show(savedText); onBack() } }, Modifier.fillMaxWidth()) } },
    ) {
        PopoteText(stringResource(R.string.import_help), color = PopoteTheme.colors.mute)
        PopoteButton(stringResource(R.string.ai_copy), { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Popote", instructions))); haptics.tick(); messages.show(copied) } }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
        Field(text, { text = it; if (it.isNotBlank()) model.read(it) }, stringResource(R.string.import_field), Modifier.fillMaxWidth(), stringResource(R.string.import_field_hint), stringResource(R.string.import_nothing).takeIf { candidates != null && candidates.isEmpty() && text.isNotBlank() }, minLines = if (candidates.isNullOrEmpty()) 6 else 2, maxLines = if (candidates.isNullOrEmpty()) Int.MAX_VALUE else 4)
        candidates?.forEachIndexed { i, candidate -> CandidateRow(candidate) { haptics.tick(); model.toggle(i) } }
    }
}

/** Une recette reconnue, à cocher : ce qu'elle contient, ce qui cloche, et ses rayures. */
@Composable
private fun CandidateRow(candidate: Candidate, onToggle: () -> Unit) {
    val colors = PopoteTheme.colors
    val recipe = candidate.recipe
    Column(
        Modifier.fillMaxWidth().toggleable(candidate.selected, enabled = candidate.canSave, role = Role.Checkbox) { onToggle() }.padding(top = 6.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            val on = candidate.selected
            Box(
                Modifier.size(28.dp).background(if (on) colors.accent else colors.surface, PopoteShapes.Check).border(2.dp, if (on) colors.accent else if (candidate.canSave) colors.edge else colors.line, PopoteShapes.Check),
                Alignment.Center,
            ) { if (on) Icon(Glyph.CHECK, tint = colors.onAccent, size = 20.dp) }
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                PopoteText(if (candidate.canSave) recipe.title else stringResource(R.string.import_untitled), style = PopoteTheme.type.name)
                PopoteText(listOf(servingsLabel(recipe.servings), pluralStringResource(R.plurals.ingredients, recipe.ingredients.size, recipe.ingredients.size)).joinToString(", "), style = PopoteTheme.type.small, color = colors.mute)
                if (candidate.duplicate) PopoteText(stringResource(R.string.import_duplicate), style = PopoteTheme.type.small, color = colors.danger)
                for (warning in candidate.warnings) PopoteText(warningText(warning), style = PopoteTheme.type.small, color = colors.danger)
            }
        }
        Hem(rememberStripes(recipe.ingredients), 9.dp)
    }
}

/** Les consignes à donner à une IA : le format de Popote, ses unités, ses rayons et tes tags. */
@Composable
fun aiInstructions(tags: List<String>): String =
    stringResource(R.string.ai_instructions, RecipeVocabulary.units.joinToString(", "), RecipeVocabulary.aisles.joinToString(", "), tags.ifEmpty { listOf(stringResource(R.string.ai_no_tags)) }.joinToString(", "))

@Composable
fun warningText(w: ImportWarning): String = when (w.kind) {
    ImportWarningKind.MISSING_TITLE -> stringResource(R.string.warn_title)
    ImportWarningKind.MISSING_SERVINGS -> stringResource(R.string.warn_servings, RecipeTextFormat.DEFAULT_SERVINGS)
    ImportWarningKind.BAD_SERVINGS -> stringResource(R.string.warn_bad_servings, w.line, w.value)
    ImportWarningKind.BAD_DURATION -> stringResource(R.string.warn_duration, w.line, w.value)
    ImportWarningKind.BAD_QUANTITY -> stringResource(R.string.warn_quantity, w.line, w.value)
    ImportWarningKind.UNKNOWN_UNIT -> stringResource(R.string.warn_unit, w.line, w.value)
    ImportWarningKind.UNKNOWN_AISLE -> stringResource(R.string.warn_aisle, w.line, w.value)
    ImportWarningKind.NO_INGREDIENTS -> stringResource(R.string.warn_no_ingredients)
    ImportWarningKind.NO_STEPS -> stringResource(R.string.warn_no_steps)
}
