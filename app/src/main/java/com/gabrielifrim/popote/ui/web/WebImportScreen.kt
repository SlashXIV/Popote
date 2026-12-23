package com.gabrielifrim.popote.ui.web

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.WebImporter
import com.gabrielifrim.popote.WebResult
import com.gabrielifrim.popote.domain.QuantityFormat
import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.fold
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.EmptyBowl
import com.gabrielifrim.popote.ui.component.Field
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.PushedScreen
import com.gabrielifrim.popote.ui.component.RecipePicture
import com.gabrielifrim.popote.ui.component.SwitchRow
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.drawing.Hem
import com.gabrielifrim.popote.ui.drawing.rememberStripes
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WebImportViewModel(private val app: PopoteApp) : ViewModel() {
    var loading by mutableStateOf(false)
        private set
    var result by mutableStateOf<WebResult?>(null)
        private set
    private var job: Job? = null

    fun read(link: String) {
        job?.cancel()
        loading = true
        result = null
        job = viewModelScope.launch {
            val read = WebImporter.read(link)
            result = if (read is WebResult.Found) read.copy(recipe = shelve(read.recipe)) else read
            loading = false
        }
    }

    /** Un ingrédient déjà connu garde le rayon que tu lui as donné. */
    private suspend fun shelve(recipe: Recipe): Recipe {
        val known = app.recipes.ingredients.first().associateBy { fold(it.name) }
        return recipe.copy(ingredients = recipe.ingredients.map { line -> known[fold(line.name)]?.let { line.copy(name = it.name, aisle = it.aisle) } ?: line })
    }
}

/** Lire la recette d'une page partagée, la montrer, puis la relire dans le formulaire avant d'enregistrer. */
@Composable
fun WebImportScreen(app: PopoteApp, shared: String, onBack: () -> Unit, onReview: (Recipe) -> Unit, onPaste: () -> Unit) {
    val model = viewModel { WebImportViewModel(app) }
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf(shared) }
    val link = WebImporter.linkIn(text)
    LaunchedEffect(settings.web) { if (settings.web && shared.isNotEmpty() && link != null && model.result == null) model.read(link) }
    val found = model.result as? WebResult.Found

    PushedScreen(
        stringResource(R.string.web_title), onBack,
        bottom = if (found == null) null else { { PopoteButton(stringResource(R.string.web_review), { onReview(found.recipe) }, Modifier.fillMaxWidth()) } },
    ) {
        if (!settings.web) {
            PopoteText(stringResource(R.string.web_off), color = PopoteTheme.colors.mute)
            SwitchRow(stringResource(R.string.settings_web), stringResource(R.string.settings_web_help), false, { app.settings.update { copy(web = it) } })
            PopoteButton(stringResource(R.string.add_paste), onPaste, Modifier.fillMaxWidth(), ButtonKind.SOFT)
            return@PushedScreen
        }
        if (found != null) { Preview(found); return@PushedScreen }
        if (model.loading) {
            Column(Modifier.fillMaxWidth().padding(vertical = 40.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                EmptyBowl()
                PopoteText(stringResource(R.string.web_loading), style = PopoteTheme.type.title, align = TextAlign.Center)
            }
            return@PushedScreen
        }
        PopoteText(stringResource(R.string.web_help), color = PopoteTheme.colors.mute)
        val go = { link?.let(model::read) }
        Field(text, { text = it }, stringResource(R.string.web_link), Modifier.fillMaxWidth(), stringResource(R.string.web_link_hint), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go), keyboardActions = KeyboardActions { go() })
        val problem = when (val r = model.result) {
            is WebResult.NoRecipe -> stringResource(R.string.web_no_recipe, r.host)
            WebResult.Unreachable -> stringResource(R.string.web_unreachable)
            else -> null
        }
        if (problem != null) PopoteText(problem, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = PopoteTheme.colors.danger)
        PopoteButton(stringResource(if (problem == null) R.string.web_read else R.string.action_retry), { go() }, Modifier.fillMaxWidth(), if (link == null) ButtonKind.SOFT else ButtonKind.MAIN)
        if (problem != null) PopoteButton(stringResource(R.string.add_paste), onPaste, Modifier.fillMaxWidth(), ButtonKind.SOFT)
    }
}

@Composable
private fun Preview(found: WebResult.Found) {
    val recipe = found.recipe
    RecipePicture(recipe, Modifier.fillMaxWidth().height(180.dp).clipToBounds())
    Hem(rememberStripes(recipe.ingredients), 20.dp)
    PopoteText(recipe.title, Modifier.semantics { heading() }, PopoteTheme.type.title)
    PopoteText(stringResource(R.string.web_from, found.host), style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
    Column {
        for (line in recipe.ingredients) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Bowl(line.name, line.aisle, size = 48.dp)
                PopoteText(line.name, Modifier.weight(1f), PopoteTheme.type.strong)
                PopoteText(QuantityFormat.label(line.quantity, line.unit), style = PopoteTheme.type.figure)
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(PopoteTheme.colors.line))
        }
    }
    PopoteText(if (recipe.steps.isEmpty()) stringResource(R.string.warn_no_steps) else pluralStringResource(R.plurals.web_steps, recipe.steps.size, recipe.steps.size), color = if (recipe.steps.isEmpty()) PopoteTheme.colors.danger else PopoteTheme.colors.mute)
}
