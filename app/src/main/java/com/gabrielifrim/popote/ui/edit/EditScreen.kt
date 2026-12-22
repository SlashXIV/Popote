package com.gabrielifrim.popote.ui.edit

import android.content.ClipData
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.BundleCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.data.IngredientEntity
import com.gabrielifrim.popote.domain.IngredientLine
import com.gabrielifrim.popote.domain.ImportWarning
import com.gabrielifrim.popote.domain.QuantityFormat
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.RecipeTextFormat
import com.gabrielifrim.popote.domain.RecipeVocabulary
import com.gabrielifrim.popote.domain.StepParser
import com.gabrielifrim.popote.domain.StepReader
import com.gabrielifrim.popote.domain.fold
import com.gabrielifrim.popote.domain.matches
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.Chip
import com.gabrielifrim.popote.ui.component.Field
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.PushedScreen
import com.gabrielifrim.popote.ui.component.RecipePicture
import com.gabrielifrim.popote.ui.component.Sheet
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.imports.aiInstructions
import com.gabrielifrim.popote.ui.imports.warningText
import com.gabrielifrim.popote.ui.motion.rememberHaptics
import com.gabrielifrim.popote.ui.recipe.ServingsStepper
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import java.io.Serializable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Pendant la frappe, les ingrédients et les durées que la cuisson saura reconnaître se colorent. */
@Composable
private fun stepLook(lines: List<IngredientLine>): VisualTransformation {
    val colors = PopoteTheme.colors
    return remember(lines, colors) {
        val names = lines.map { it.name }
        val cited = SpanStyle(color = colors.accent, fontWeight = FontWeight.SemiBold)
        val timed = SpanStyle(color = colors.onHighlight, background = colors.highlight)
        VisualTransformation { text ->
            val spans = StepReader.citations(text.text, names).map { AnnotatedString.Range(cited, it.first, it.last + 1) } +
                StepReader.durations(text.text).map { AnnotatedString.Range(timed, it.range.first, it.range.last + 1) }
            TransformedText(AnnotatedString(text.text, spans), OffsetMapping.Identity)
        }
    }
}

/** Une recette en cours de saisie : les durées et les étapes restent du texte jusqu'à l'enregistrement. */
data class Draft(
    val title: String = "",
    val servings: Int = 4,
    val prep: String = "",
    val cook: String = "",
    val tags: Set<String> = emptySet(),
    val lines: List<IngredientLine> = emptyList(),
    val steps: String = "",
    val notes: String = "",
    val photo: String? = null,
) : Serializable {
    fun toRecipe(from: Recipe?) = Recipe(
        title = title.trim(), servings = servings, prepMinutes = prep.toIntOrNull()?.takeIf { it > 0 }, cookMinutes = cook.toIntOrNull()?.takeIf { it > 0 },
        tags = tags.toList(), ingredients = lines, steps = StepParser.parse(steps), notes = notes.trim().ifEmpty { null },
        favorite = from?.favorite ?: false, photo = photo, createdAt = from?.createdAt ?: 0, id = from?.id ?: 0,
    )
}

private fun Recipe.toDraft() = Draft(
    title, servings, prepMinutes?.toString().orEmpty(), cookMinutes?.toString().orEmpty(), tags.toSet(), ingredients, steps.joinToString("\n"), notes.orEmpty(), photo,
)

class EditViewModel(private val app: PopoteApp, private val id: Long, private val saved: SavedStateHandle) : ViewModel() {
    private var original: Recipe? = null
    private var start = Draft()
    var draft by mutableStateOf<Draft?>(null)
    var titleMissing by mutableStateOf(false)
    var warnings by mutableStateOf<List<ImportWarning>>(emptyList())
        private set

    val catalog = app.recipes.ingredients
    val tags = app.recipes.tags
    val changed get() = draft != null && draft != start

    init {
        // Prendre une photo suffit parfois à faire arrêter l'app : la saisie doit l'attendre au retour.
        val kept = runCatching { saved.get<Bundle>(DRAFT)?.let { it.classLoader = Draft::class.java.classLoader; BundleCompat.getSerializable(it, DRAFT, Draft::class.java) } }.getOrNull()
        saved.setSavedStateProvider(DRAFT) { Bundle().apply { putSerializable(DRAFT, draft) } }
        viewModelScope.launch {
            original = if (id == 0L) null else app.recipes.recipe(id).first()
            start = original?.toDraft() ?: Draft()
            // Une recette lue sur une page arrive remplie, mais pas encore enregistrée : quitter doit prévenir.
            draft = kept ?: if (id == 0L) app.draft?.toDraft() ?: start else start
            app.draft = null
        }
    }

    fun edit(change: Draft.() -> Draft) { draft = draft?.change() }

    fun addPhoto(uri: Uri, failed: () -> Unit) = viewModelScope.launch {
        runCatching { app.photos.add(uri) }.onSuccess { edit { copy(photo = it) } }.onFailure { failed() }
    }

    /** Remplit le formulaire avec la réponse collée ; la photo reste. @return faux si rien n'est reconnu. */
    fun paste(text: String): Boolean {
        val (recipe, found) = RecipeTextFormat.parse(text)
        if (recipe.title.isEmpty() && recipe.ingredients.isEmpty() && recipe.steps.isEmpty()) return false
        warnings = found
        edit { recipe.toDraft().copy(title = recipe.title.ifEmpty { title }, photo = photo) }
        return true
    }

    fun asText(): String? = draft?.takeIf { it.title.isNotBlank() }?.let { RecipeTextFormat.write(it.toRecipe(original)) }

    fun save(done: () -> Unit) {
        val current = draft ?: return
        if (current.title.isBlank()) { titleMissing = true; return }
        viewModelScope.launch { app.recipes.save(current.toRecipe(original)); start = current; done() }
    }

    private companion object { const val DRAFT = "draft" }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditScreen(app: PopoteApp, id: Long, onBack: () -> Unit) {
    val model = viewModel { EditViewModel(app, id, createSavedStateHandle()) }
    val draft = model.draft ?: return
    val catalog by model.catalog.collectAsStateWithLifecycle(emptyList())
    val knownTags by model.tags.collectAsStateWithLifecycle(emptyList())
    val haptics = rememberHaptics()
    val messages = LocalMessages.current
    var leaving by remember { mutableStateOf(false) }
    var line by rememberSaveable { mutableStateOf<Int?>(null) } // rang en cours de saisie, -1 pour un nouvel ingrédient
    var photoSheet by rememberSaveable { mutableStateOf(false) }

    val leave = { if (model.changed) leaving = true else onBack() }
    val save = { model.save { haptics.confirm(); onBack() } }
    BackHandler(onBack = leave)

    PushedScreen(stringResource(if (id == 0L) R.string.edit_new else R.string.edit_title), leave, bottom = { PopoteButton(stringResource(R.string.edit_save), save, Modifier.fillMaxWidth()) }) {
        // La couverture se dessine pendant la saisie ; toucher ajoute une photo.
        val photoLabel = stringResource(if (draft.photo == null) R.string.edit_add_photo else R.string.edit_change_photo)
        Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = photoLabel, role = Role.Button) { photoSheet = true }) {
            RecipePicture(draft.toRecipe(null), Modifier.fillMaxWidth().height(170.dp))
            Box(Modifier.align(Alignment.BottomEnd).padding(12.dp).background(PopoteTheme.colors.surface, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 9.dp)) { PopoteText(photoLabel, style = PopoteTheme.type.strong) }
        }
        val missing = stringResource(R.string.edit_title_missing)
        Field(draft.title, { model.titleMissing = false; model.edit { copy(title = it) } }, stringResource(R.string.edit_name), Modifier.fillMaxWidth(), stringResource(R.string.edit_name_hint),
            error = missing.takeIf { model.titleMissing }, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next))
        ServingsStepper(draft.servings, { model.edit { copy(servings = it) } })
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val digits = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
            Field(draft.prep, { v -> model.edit { copy(prep = v.filter(Char::isDigit).take(4)) } }, stringResource(R.string.edit_prep), Modifier.weight(1f), suffix = stringResource(R.string.unit_minutes), keyboardOptions = digits)
            Field(draft.cook, { v -> model.edit { copy(cook = v.filter(Char::isDigit).take(4)) } }, stringResource(R.string.edit_cook), Modifier.weight(1f), suffix = stringResource(R.string.unit_minutes), keyboardOptions = digits)
        }

        Heading(stringResource(R.string.edit_ingredients))
        Column {
            draft.lines.forEachIndexed { i, item ->
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { line = i }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Bowl(item.name, item.aisle, size = 52.dp)
                    PopoteText(item.name, Modifier.weight(1f), PopoteTheme.type.strong)
                    PopoteText(QuantityFormat.label(item.quantity, item.unit), style = PopoteTheme.type.quantity, color = PopoteTheme.colors.mute)
                }
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(PopoteTheme.colors.line))
            }
        }
        PopoteButton(stringResource(R.string.edit_add_ingredient), { line = -1 }, Modifier.fillMaxWidth(), ButtonKind.SOFT)

        Heading(stringResource(R.string.recipe_steps))
        Field(draft.steps, { model.edit { copy(steps = it) } }, stringResource(R.string.edit_steps_help), Modifier.fillMaxWidth(), stringResource(R.string.edit_steps_hint), minLines = 5, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences), look = stepLook(draft.lines))

        Heading(stringResource(R.string.edit_tags))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (tag in (knownTags + draft.tags).distinct()) Chip(tag, tag in draft.tags, { on -> haptics.tick(); model.edit { copy(tags = if (on) tags + tag else tags - tag) } })
        }
        var newTag by remember { mutableStateOf("") }
        val addTag = {
            val typed = newTag.trim()
            if (typed.isNotEmpty()) { val tag = knownTags.find { fold(it) == fold(typed) } ?: typed; model.edit { copy(tags = tags + tag) }; newTag = "" }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(newTag, { newTag = it }, null, Modifier.weight(1f), stringResource(R.string.edit_new_tag), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { addTag() })
            IconAction(Glyph.PLUS, stringResource(R.string.edit_add_tag), addTag)
        }

        Field(draft.notes, { model.edit { copy(notes = it) } }, stringResource(R.string.recipe_notes), Modifier.fillMaxWidth(), stringResource(R.string.edit_notes_hint), minLines = 2, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences))
        AiHelp(model, knownTags)
    }

    line?.let { index ->
        IngredientSheet(draft.lines.getOrNull(index), catalog, onRemove = { model.edit { copy(lines = lines.filterIndexed { i, _ -> i != index }) } }, onDismiss = { line = null }) { item ->
            haptics.tick()
            model.edit { copy(lines = if (index < 0) lines + item else lines.mapIndexed { i, old -> if (i == index) item else old }) }
        }
    }
    val photoFailed = stringResource(R.string.photo_failed)
    if (photoSheet) PhotoSheet(app, draft.photo != null, { photoSheet = false }, { model.edit { copy(photo = null) } }) { model.addPhoto(it) { messages.show(photoFailed) } }
    if (leaving) Sheet(stringResource(R.string.leave_title), { leaving = false }) { close ->
        PopoteText(stringResource(R.string.leave_text), color = PopoteTheme.colors.mute)
        PopoteButton(stringResource(R.string.edit_save), { leaving = false; save() }, Modifier.fillMaxWidth())
        PopoteButton(stringResource(R.string.leave_discard), { leaving = false; onBack() }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
        PopoteButton(stringResource(R.string.leave_continue), close, Modifier.fillMaxWidth(), ButtonKind.SOFT)
    }
}

@Composable
private fun Heading(text: String) = PopoteText(text, Modifier.padding(top = 8.dp).semantics { heading() }, PopoteTheme.type.title)

/** Créer ou remodeler la recette avec une IA : le presse-papiers fait le lien, le formulaire sert de relecture. */
@Composable
private fun AiHelp(model: EditViewModel, tags: List<String>) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val messages = LocalMessages.current
    val haptics = rememberHaptics()
    val instructions = aiInstructions(tags)
    val askNew = stringResource(R.string.ai_ask_new)
    val askRemodel = stringResource(R.string.ai_ask_remodel)
    val copied = stringResource(R.string.ai_copied)
    val nothing = stringResource(R.string.import_nothing)
    val filled = stringResource(R.string.ai_filled)
    Heading(stringResource(R.string.ai_title))
    PopoteText(stringResource(R.string.ai_help), style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PopoteButton(stringResource(R.string.ai_copy), {
            val ask = model.asText()?.let { "$askRemodel\n\n$it" } ?: askNew
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Popote", "$instructions\n$ask"))); haptics.tick(); messages.show(copied) }
        }, Modifier.weight(1f), ButtonKind.SOFT)
        PopoteButton(stringResource(R.string.ai_paste), {
            scope.launch {
                val clip = clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }
                val text = clip?.getItemAt(0)?.text?.toString().orEmpty()
                if (model.paste(text)) { haptics.confirm(); messages.show(filled) } else messages.show(nothing)
            }
        }, Modifier.weight(1f), ButtonKind.SOFT)
    }
    for (warning in model.warnings) PopoteText(warningText(warning), style = PopoteTheme.type.small, color = PopoteTheme.colors.danger)
}

@Composable
private fun PhotoSheet(app: PopoteApp, hasPhoto: Boolean, onDismiss: () -> Unit, onRemove: () -> Unit, onPhoto: (Uri) -> Unit) {
    val target = remember { app.photos.cameraTarget() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(onPhoto); onDismiss() }
    val shoot = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken -> if (taken) onPhoto(target); onDismiss() }
    val messages = LocalMessages.current
    val noCamera = stringResource(R.string.photo_no_camera)
    Sheet(stringResource(R.string.photo_title), onDismiss) { close ->
        PopoteButton(stringResource(R.string.photo_take), { runCatching { shoot.launch(target) }.onFailure { messages.show(noCamera); close() } }, Modifier.fillMaxWidth())
        PopoteButton(stringResource(R.string.photo_pick), { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
        if (hasPhoto) PopoteButton(stringResource(R.string.photo_remove), { onRemove(); close() }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
    }
}

/** Un ingrédient : nom (avec le catalogue), quantité et ses fractions, unité, rayon. */
@Composable
private fun IngredientSheet(initial: IngredientLine?, catalog: List<IngredientEntity>, onRemove: () -> Unit, onDismiss: () -> Unit, onSave: (IngredientLine) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var quantity by rememberSaveable { mutableStateOf(initial?.quantity?.takeIf { it > 0 }?.let { QuantityFormat.label(it, null) }.orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(initial?.unit) }
    var aisle by rememberSaveable { mutableStateOf(initial?.aisle) }
    var badQuantity by remember { mutableStateOf(false) }
    val known = catalog.find { fold(it.name) == fold(name) }
    val shownAisle = aisle ?: known?.aisle ?: RecipeVocabulary.DEFAULT_AISLE

    Sheet(
        stringResource(if (initial == null) R.string.ingredient_add else R.string.ingredient_edit), onDismiss,
        actions = { close ->
            PopoteButton(stringResource(R.string.ingredient_ok), {
                // Une quantité non modifiée garde sa valeur exacte : ⅓ affiché « 0,33 » reste ⅓.
                val same = initial != null && quantity == QuantityFormat.label(initial.quantity, null)
                val value = if (quantity.isBlank()) 0.0 else if (same) initial.quantity else RecipeTextFormat.readNumber(quantity)
                if (value == null) badQuantity = true
                else if (name.isNotBlank()) { onSave(IngredientLine(name.trim(), value, unit, shownAisle)); close() }
            }, Modifier.fillMaxWidth())
            if (initial != null) PopoteButton(stringResource(R.string.ingredient_remove), { onRemove(); close() }, Modifier.fillMaxWidth(), ButtonKind.SOFT)
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Bowl(name, shownAisle, size = 76.dp) { if (name.isBlank()) 0f else 1f }
            Field(name, { name = it; aisle = null }, null, Modifier.weight(1f), stringResource(R.string.ingredient_name), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next))
        }
        val suggestions = if (name.isBlank() || known != null) emptyList() else catalog.filter { matches(it.name, name) }.take(6)
        if (suggestions.isNotEmpty()) Choices(suggestions.map { it.name }, null) { name = it; aisle = null }
        val unreadable = stringResource(R.string.ingredient_bad_quantity)
        Field(quantity, { quantity = it; badQuantity = false }, stringResource(R.string.ingredient_quantity), Modifier.fillMaxWidth(), error = unreadable.takeIf { badQuantity }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (fraction in listOf("¼", "⅓", "½", "¾")) {
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(PopoteTheme.colors.worktop)
                        .clickable(role = Role.Button) { quantity = (quantity.trim().trimEnd('¼', '⅓', '½', '¾').trim() + " " + fraction).trim(); badQuantity = false },
                    Alignment.Center,
                ) { PopoteText(fraction, style = PopoteTheme.type.title, align = TextAlign.Center) }
            }
        }
        val none = stringResource(R.string.ingredient_no_unit)
        PopoteText(stringResource(R.string.ingredient_unit), style = PopoteTheme.type.strong, color = PopoteTheme.colors.mute)
        Choices(listOf(none) + (RecipeVocabulary.units + listOfNotNull(unit)).distinct(), unit ?: none) { unit = it.takeIf { u -> u != none } }
        PopoteText(stringResource(R.string.ingredient_aisle), style = PopoteTheme.type.strong, color = PopoteTheme.colors.mute)
        Choices(RecipeVocabulary.aisles, shownAisle) { aisle = it }
    }
}

@Composable
private fun Choices(options: List<String>, selected: String?, onPick: (String) -> Unit) {
    // Le choix fait à l'ouverture passe devant : « pièce » serait hors de l'écran.
    val first = remember { selected }
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        for (option in options.sortedByDescending { it == first }) Chip(option, option == selected, { onPick(option) })
    }
}
