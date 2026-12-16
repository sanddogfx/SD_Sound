package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.UpdateState
import com.sanddogfx.sdsound.core.AppLanguage
import com.sanddogfx.sdsound.core.Settings
import com.sanddogfx.sdsound.core.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    update: UpdateState,
    versionName: String,
    onTheme: (ThemeMode) -> Unit = {},
    onLanguage: (AppLanguage) -> Unit = {},
    onAutoUpdate: (Boolean) -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onDownload: () -> Unit = {},
) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(stringResource(R.string.tab_settings)) })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            SectionTitle(stringResource(R.string.settings_theme))
            listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark,
            ).forEach { (mode, label) ->
                RadioRow(stringResource(label), settings.theme == mode) { onTheme(mode) }
            }

            SectionTitle(stringResource(R.string.settings_language))
            listOf(
                AppLanguage.SYSTEM to stringResource(R.string.language_system),
                AppLanguage.RUSSIAN to stringResource(R.string.lang_ru),
                AppLanguage.BELARUSIAN to stringResource(R.string.lang_be),
                AppLanguage.POLISH to stringResource(R.string.lang_pl),
                AppLanguage.ENGLISH to stringResource(R.string.lang_en),
            ).forEach { (lang, label) ->
                RadioRow(label, settings.language == lang) { onLanguage(lang) }
            }

            SectionTitle(stringResource(R.string.settings_updates))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.auto_check_updates), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = settings.autoUpdateCheck, onCheckedChange = onAutoUpdate)
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                when (update) {
                    is UpdateState.Available -> {
                        Text(stringResource(R.string.update_available, update.info.version.toString()))
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onDownload) { Text(stringResource(R.string.update_download)) }
                    }
                    is UpdateState.NeedsPermission -> {
                        Text(stringResource(R.string.update_install_permission))
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onDownload) { Text(stringResource(R.string.update_download)) }
                    }
                    is UpdateState.Downloading -> {
                        Text(stringResource(R.string.update_downloading, update.percent))
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { update.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                    else -> {
                        val status = when (update) {
                            UpdateState.Checking -> stringResource(R.string.update_checking)
                            UpdateState.UpToDate -> stringResource(R.string.update_latest)
                            UpdateState.Error -> stringResource(R.string.update_error)
                            else -> null
                        }
                        if (status != null) {
                            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                        }
                        OutlinedButton(onClick = onCheckUpdate, enabled = update != UpdateState.Checking) {
                            Text(stringResource(R.string.check_updates))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.version, versionName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(8.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
