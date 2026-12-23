package com.gabrielifrim.popote.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gabrielifrim.popote.PopoteApp
import com.gabrielifrim.popote.R
import com.gabrielifrim.popote.ThemeChoice
import com.gabrielifrim.popote.data.BackupCheck
import com.gabrielifrim.popote.ui.component.ActionRow
import com.gabrielifrim.popote.ui.component.ButtonKind
import com.gabrielifrim.popote.ui.component.Glyph
import com.gabrielifrim.popote.ui.component.IconAction
import com.gabrielifrim.popote.ui.component.LocalMessages
import com.gabrielifrim.popote.ui.component.PopoteButton
import com.gabrielifrim.popote.ui.component.PopoteText
import com.gabrielifrim.popote.ui.component.PushedScreen
import com.gabrielifrim.popote.ui.component.Segmented
import com.gabrielifrim.popote.ui.component.Sheet
import com.gabrielifrim.popote.ui.component.SwitchRow
import com.gabrielifrim.popote.ui.drawing.Bowl
import com.gabrielifrim.popote.ui.theme.PopoteTheme
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(app: PopoteApp, onBack: () -> Unit, openImport: () -> Unit) {
    val settings by app.settings.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messages = LocalMessages.current
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<BackupCheck.Ready?>(null) }
    var busy by remember { mutableStateOf(false) }
    var ordering by remember { mutableStateOf(false) }

    val saved = stringResource(R.string.backup_done)
    val failed = stringResource(R.string.backup_failed)
    val notPopote = stringResource(R.string.restore_not_popote)
    val tooNew = stringResource(R.string.restore_too_new)

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val done = runCatching { requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { app.backup.write(it) } }
            busy = false
            messages.show(if (done.isSuccess) saved else failed)
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val check = runCatching { requireNotNull(context.contentResolver.openInputStream(uri)).use { app.backup.inspect(it) } }.getOrDefault(BackupCheck.NotPopote)
            busy = false
            when (check) {
                is BackupCheck.Ready -> found = check
                BackupCheck.NotPopote -> messages.show(notPopote)
                BackupCheck.TooNew -> messages.show(tooNew)
            }
        }
    }

    PushedScreen(stringResource(R.string.settings_title), onBack) {
        Group(stringResource(R.string.settings_appearance)) {
            Segmented(listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark).map { stringResource(it) }, settings.theme.ordinal, { i -> app.settings.update { copy(theme = ThemeChoice.entries[i]) } })
        }
        Group(stringResource(R.string.settings_ambiance)) {
            Segmented(listOf(R.string.ambiance_expressive, R.string.ambiance_calm).map { stringResource(it) }, if (settings.calm) 1 else 0, { i -> app.settings.update { copy(calm = i == 1) } })
            PopoteText(stringResource(R.string.ambiance_help), style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
        }
        Column {
            SwitchRow(stringResource(R.string.settings_haptics), stringResource(R.string.settings_haptics_help), settings.haptics, { app.settings.update { copy(haptics = it) } })
            SwitchRow(stringResource(R.string.settings_web), stringResource(R.string.settings_web_help), settings.web, { app.settings.update { copy(web = it) } })
        }
        Group(stringResource(R.string.settings_data)) { Column {
            ActionRow(stringResource(if (busy) R.string.backup_running else R.string.backup_save), { if (!busy) save.launch("popote-${LocalDate.now()}.zip") }, help = stringResource(R.string.backup_save_help))
            ActionRow(stringResource(R.string.backup_restore), { if (!busy) open.launch(arrayOf("*/*")) }, help = stringResource(R.string.backup_restore_help))
            ActionRow(stringResource(R.string.settings_import), openImport, help = stringResource(R.string.settings_import_help))
            ActionRow(stringResource(R.string.settings_aisles), { ordering = true }, help = stringResource(R.string.settings_aisles_help))
        } }
        val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
        PopoteText(stringResource(R.string.settings_version, version), style = PopoteTheme.type.small, color = PopoteTheme.colors.mute)
    }

    found?.let { backup ->
        Sheet(stringResource(R.string.restore_title), { found = null }) { close ->
            PopoteText(stringResource(R.string.restore_found, pluralStringResource(R.plurals.recipes, backup.recipes, backup.recipes), pluralStringResource(R.plurals.photos, backup.photos, backup.photos)))
            PopoteText(stringResource(R.string.restore_warning), color = PopoteTheme.colors.mute)
            PopoteButton(stringResource(R.string.restore_confirm), {
                if (!busy) {
                    busy = true
                    scope.launch {
                        runCatching { app.backup.replace() }.onSuccess { restart(app) }.onFailure { busy = false; close(); messages.show(failed) }
                    }
                }
            }, Modifier.fillMaxWidth())
            PopoteButton(stringResource(R.string.action_cancel), close, Modifier.fillMaxWidth(), ButtonKind.SOFT)
        }
    }
    if (ordering) AisleOrder(settings.aisles, { app.settings.update { copy(aisles = it) } }) { ordering = false }
}

/** La base est fermée après une restauration : l'app repart de zéro, processus compris. */
private fun restart(app: PopoteApp) {
    app.startActivity(app.packageManager.getLaunchIntentForPackage(app.packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    Runtime.getRuntime().exit(0)
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    PopoteText(title, Modifier.padding(top = 8.dp).semantics { heading() }, PopoteTheme.type.title)
    content()
}

/** Des flèches plutôt qu'un glisser-déposer : visibles, et utilisables avec TalkBack. */
@Composable
private fun AisleOrder(aisles: List<String>, onChange: (List<String>) -> Unit, onDismiss: () -> Unit) = Sheet(stringResource(R.string.settings_aisles), onDismiss) {
    fun swap(i: Int, j: Int) = onChange(aisles.toMutableList().apply { add(j, removeAt(i)) })
    aisles.forEachIndexed { i, aisle ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Bowl("", aisle, Modifier.padding(end = 8.dp), 48.dp) { 0f } // le bord a la couleur du rayon, comme dans les courses
            PopoteText(aisle, Modifier.weight(1f), PopoteTheme.type.strong)
            if (i > 0) IconAction(Glyph.UP, stringResource(R.string.aisle_up, aisle), { swap(i, i - 1) })
            if (i < aisles.lastIndex) IconAction(Glyph.DOWN, stringResource(R.string.aisle_down, aisle), { swap(i, i + 1) }) else Spacer(Modifier.size(48.dp)) // « monter » garde sa colonne
        }
    }
}
