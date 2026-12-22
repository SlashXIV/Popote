package com.gabrielifrim.popote.ui.journal

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.data.CookedEntity
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.Field
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.Photo
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.PushedScreen
import com.gabrielifrim.popote.ui.component.Sheet
import com.gabrielifrim.popote.ui.drawing.Look
import com.gabrielifrim.popote.ui.drawing.Looks
import com.gabrielifrim.popote.ui.drawing.Plate
import com.gabrielifrim.popote.ui.drawing.Shape
import com.gabrielifrim.popote.ui.motion.LocalMotionLevel
import com.gabrielifrim.popote.ui.motion.Motion
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.servingsLabel
import com.gabrielifrim.popote.ui.table.clock
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE)
private val DAY_YEAR = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRANCE)

/** « 22 décembre », avec l'année si ce n'est plus la même. */
fun dayLabel(at: Long): String {
    val day = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
    return (if (day.year == LocalDate.now().year) DAY else DAY_YEAR).format(day)
}

private fun Recipe.served(): List<Pair<Look, Float>> = ingredients.distinctBy { it.name }.map { line -> Looks.of(line.name, line.aisle).let { it to if (it.shape == Shape.POWDER) .4f else .8f } }

class JournalViewModel(private val app: PopoteApp, private val id: Long, private val saved: SavedStateHandle) : ViewModel() {
    val state = combine(app.recipes.recipe(id), app.journal.of(id)) { recipe, entries -> recipe?.let { it to entries } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val photo = saved.getStateFlow<String?>("photo", null)

    fun addPhoto(uri: Uri, failed: () -> Unit) = viewModelScope.launch { runCatching { app.photos.add(uri) }.onSuccess { saved["photo"] = it }.onFailure { failed() } }

    /** Dans la portée de l'app : l'écran se ferme en même temps. */
    fun save(entry: CookedEntity) = app.scope.launch { app.journal.upsert(listOf(entry.copy(note = entry.note?.trim()?.ifEmpty { null }))) }
    fun remove(entry: CookedEntity) = app.scope.launch { app.journal.delete(entry.id) }
}

/** Le plat est servi : l'assiette se pose, et le carnet propose d'en garder une trace. */
@Composable
fun ServedScreen(app: PopoteApp, id: Long, servings: Int, onDone: () -> Unit) {
    val model = viewModel { JournalViewModel(app, id, createSavedStateHandle()) }
    val (recipe, _) = model.state.collectAsStateWithLifecycle().value ?: return
    val photo by model.photo.collectAsStateWithLifecycle()
    val at = rememberSaveable { System.currentTimeMillis() }
    var note by rememberSaveable { mutableStateOf("") }
    val haptics = rememberHaptics()
    val messages = LocalMessages.current
    val saved = stringResource(R.string.served_saved)
    val failed = stringResource(R.string.photo_failed)
    val target = remember { app.photos.cameraTarget() }
    val shoot = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken -> if (taken) model.addPhoto(target) { messages.show(failed) } }
    val noCamera = stringResource(R.string.photo_no_camera)

    val decorative = LocalMotionLevel.current.decorative
    val landing = remember { Animatable(if (decorative) 0f else 1f) }
    LaunchedEffect(Unit) { landing.animateTo(1f, tween(620, easing = Motion.Release)) }

    PushedScreen(
        stringResource(R.string.served_title), onDone,
        bottom = { PopoteButton(stringResource(R.string.served_keep), { haptics.confirm(); model.save(CookedEntity(recipeId = id, at = at, servings = servings, note = note, photo = photo)); messages.show(saved); onDone() }, Modifier.fillMaxWidth()) },
    ) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            val shape = Modifier.widthIn(max = 300.dp).fillMaxWidth(.8f).aspectRatio(1f).graphicsLayer { val k = .72f + .28f * landing.value; scaleX = k; scaleY = k; alpha = landing.value.coerceIn(0f, 1f) }
            photo?.let { Photo(it, shape.clip(CircleShape)) } ?: Plate(recipe.served(), shape)
            PopoteText(recipe.title, style = PopoteTheme.type.title, align = TextAlign.Center)
            PopoteText(stringResource(R.string.served_at, clock(at), servingsLabel(servings)), color = PopoteTheme.colors.mute, align = TextAlign.Center)
        }
        Field(note, { note = it }, stringResource(R.string.served_note), Modifier.fillMaxWidth(), stringResource(R.string.edit_notes_hint), minLines = 2, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
        PopoteButton(stringResource(if (photo == null) R.string.served_photo else R.string.served_photo_again), { runCatching { shoot.launch(target) }.onFailure { messages.show(noCamera) } }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
    }
}

/** Le carnet d'une recette : chaque fois qu'elle a été servie, et ce qu'on en a dit. */
@Composable
fun JournalScreen(app: PopoteApp, id: Long, onBack: () -> Unit) {
    val model = viewModel { JournalViewModel(app, id, createSavedStateHandle()) }
    val (recipe, entries) = model.state.collectAsStateWithLifecycle().value ?: return
    var open by remember { mutableStateOf<CookedEntity?>(null) }
    val messages = LocalMessages.current
    PushedScreen(stringResource(R.string.journal_title), onBack) {
        Column {
            PopoteText(recipe.title, color = PopoteTheme.colors.mute)
            PopoteText(pluralStringResource(R.plurals.journal_times, entries.size, entries.size), Modifier.semantics { heading() }, PopoteTheme.type.counter)
            entries.lastOrNull()?.let { PopoteText(stringResource(R.string.journal_since, MONTH_YEAR.format(Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()))), style = PopoteTheme.type.small, color = PopoteTheme.colors.mute) }
        }
        for (entry in entries) {
            Row(Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button) { open = entry }.padding(vertical = 6.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                if (entry.photo != null) Photo(entry.photo!!, Modifier.size(84.dp).clip(CircleShape)) else Plate(recipe.served(), Modifier.size(84.dp))
                Column(Modifier.weight(1f)) {
                    PopoteText(dayLabel(entry.at), style = PopoteTheme.type.section)
                    PopoteText(servingsLabel(entry.servings), style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
                    entry.note?.let { PopoteText(it) }
                }
            }
        }
    }
    open?.let { entry ->
        var note by remember(entry.id) { mutableStateOf(entry.note.orEmpty()) }
        val removed = stringResource(R.string.journal_removed)
        val undo = stringResource(R.string.action_undo)
        Sheet(dayLabel(entry.at), { open = null }) { close ->
            Field(note, { note = it }, stringResource(R.string.served_note), Modifier.fillMaxWidth(), minLines = 2, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
            PopoteButton(stringResource(R.string.edit_save), { model.save(entry.copy(note = note)); close() }, Modifier.fillMaxWidth())
            PopoteButton(stringResource(R.string.journal_remove), { model.remove(entry); messages.show(removed, undo) { model.save(entry) }; close() }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
        }
    }
}
