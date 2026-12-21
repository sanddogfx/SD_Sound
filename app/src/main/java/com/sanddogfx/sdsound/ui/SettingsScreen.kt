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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.UpdateState
import com.sanddogfx.sdsound.core.AppLanguage
import com.sanddogfx.sdsound.core.LcdShadow
import com.sanddogfx.sdsound.core.NavStyle
import com.sanddogfx.sdsound.core.Settings
import com.sanddogfx.sdsound.core.ThemeMode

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
    onBacklight: () -> Unit = {},
    onNavStyle: (NavStyle) -> Unit = {},
    onLcdShadow: (Boolean) -> Unit = {},
    onLcdStrength: (Int) -> Unit = {},
    onLcdOffset: (Int) -> Unit = {},
    onLcdAngle: (Int) -> Unit = {},
    onLcdPress: (Int) -> Unit = {},
) {
    val p = palette
    Column(Modifier.fillMaxSize()) {
        InkScreenTitle(stringResource(R.string.tab_settings), Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            SectionTitle(stringResource(R.string.settings_theme))
            listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark,
            ).forEach { (mode, label) ->
                RadioRow(stringResource(label), settings.theme == mode) { onTheme(mode) }
            }
            InkButton(
                onClick = onBacklight,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Icon(if (p.night) Icons.Outlined.DarkMode else Icons.Outlined.LightMode, null, tint = p.ink)
                Text(stringResource(R.string.backlight_setup), color = p.ink, fontWeight = FontWeight.SemiBold)
            }

            SectionTitle(stringResource(R.string.settings_lcd))
            SwitchRow(stringResource(R.string.lcd_shadow), settings.lcdShadow, onLcdShadow)
            if (settings.lcdShadow) {
                LcdSlider(
                    stringResource(R.string.lcd_strength), "${settings.lcdStrength}%",
                    settings.lcdStrength, LcdShadow.MIN_STRENGTH..LcdShadow.MAX_STRENGTH, onLcdStrength,
                )
                LcdSlider(
                    stringResource(R.string.lcd_offset), stringResource(R.string.lcd_offset_value, settings.lcdOffset),
                    settings.lcdOffset, LcdShadow.MIN_OFFSET..LcdShadow.MAX_OFFSET, onLcdOffset,
                )
                LcdSlider(
                    stringResource(R.string.lcd_angle), "${settings.lcdAngle}°",
                    settings.lcdAngle, 0..359, onLcdAngle,
                )
            }
            LcdSlider(
                stringResource(R.string.lcd_press), if (settings.lcdPress == 0) stringResource(R.string.lcd_press_off) else "${settings.lcdPress}%",
                settings.lcdPress, 0..LcdShadow.MAX_PRESS, onLcdPress,
            )

            SectionTitle(stringResource(R.string.settings_nav_style))
            listOf(
                NavStyle.ICONS_LABEL to R.string.nav_style_icons_label,
                NavStyle.ICONS to R.string.nav_style_icons,
                NavStyle.TEXT to R.string.nav_style_text,
            ).forEach { (style, label) ->
                RadioRow(stringResource(label), settings.navStyle == style) { onNavStyle(style) }
            }

            SectionTitle(stringResource(R.string.settings_language))
            // English, Belarusian always second, then the rest alphabetically by their own names.
            listOf(
                AppLanguage.SYSTEM to stringResource(R.string.language_system),
                AppLanguage.ENGLISH to stringResource(R.string.lang_en),
                AppLanguage.BELARUSIAN to stringResource(R.string.lang_be),
                AppLanguage.GERMAN to stringResource(R.string.lang_de),
                AppLanguage.SPANISH to stringResource(R.string.lang_es),
                AppLanguage.LITHUANIAN to stringResource(R.string.lang_lt),
                AppLanguage.POLISH to stringResource(R.string.lang_pl),
                AppLanguage.RUSSIAN to stringResource(R.string.lang_ru),
                AppLanguage.UKRAINIAN to stringResource(R.string.lang_uk),
            ).forEach { (lang, label) ->
                RadioRow(label, settings.language == lang) { onLanguage(lang) }
            }

            SectionTitle(stringResource(R.string.settings_updates))
            SwitchRow(stringResource(R.string.auto_check_updates), settings.autoUpdateCheck, onAutoUpdate)
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                when (update) {
                    is UpdateState.Available -> {
                        Text(stringResource(R.string.update_available, update.info.version.toString()), fontSize = 16.sp, color = p.ink)
                        Spacer(Modifier.height(8.dp))
                        DownloadButton(onDownload)
                    }
                    is UpdateState.NeedsPermission -> {
                        Text(stringResource(R.string.update_install_permission), fontSize = 16.sp, color = p.ink)
                        Spacer(Modifier.height(8.dp))
                        DownloadButton(onDownload)
                    }
                    is UpdateState.Downloading -> {
                        Text(stringResource(R.string.update_downloading, update.percent), fontSize = 16.sp, color = p.ink, style = tabular)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { update.percent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = p.ink,
                            trackColor = p.paper,
                            drawStopIndicator = {},
                        )
                    }
                    else -> {
                        val status = when (update) {
                            UpdateState.Checking -> stringResource(R.string.update_checking)
                            UpdateState.UpToDate -> stringResource(R.string.update_latest)
                            UpdateState.Error -> stringResource(R.string.update_error)
                            else -> null
                        }
                        if (status != null) {
                            Text(status, fontSize = 15.sp, color = p.ink)
                            Spacer(Modifier.height(8.dp))
                        }
                        InkButton(onClick = { if (update != UpdateState.Checking) onCheckUpdate() }) {
                            Text(stringResource(R.string.check_updates), color = p.ink, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.version, versionName), fontSize = 13.sp, color = p.ink, style = tabular)
            }
        }
    }
}

@Composable
private fun DownloadButton(onClick: () -> Unit) {
    val p = palette
    InkButton(onClick = onClick, strong = true) {
        Icon(Icons.Outlined.SystemUpdate, null, tint = p.ink)
        Text(stringResource(R.string.update_download), color = p.ink, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = palette
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, onValueChange = onChange, role = Role.Switch)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp, color = p.ink)
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.paper,
                checkedTrackColor = p.ink,
                checkedBorderColor = p.ink,
                checkedIconColor = p.ink,
                uncheckedThumbColor = p.ink,
                uncheckedTrackColor = p.paper,
                uncheckedBorderColor = p.ink,
                uncheckedIconColor = p.paper,
            ),
        )
    }
}

/** A whole-number slider with its label and value on one line above it. */
@Composable
private fun LcdSlider(label: String, valueText: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val p = palette
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
            Text(valueText, fontSize = 15.sp, color = p.ink, style = tabular)
        }
        InkSlider(
            value = local,
            onValueChange = {
                local = it
                val v = it.roundToInt()
                if (v != value) onChange(v)
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            knob = 18.dp,
            contentDescription = label,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    InkSectionLabel(text, Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp))
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = palette
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            modifier = Modifier.padding(8.dp),
            colors = RadioButtonDefaults.colors(selectedColor = p.ink, unselectedColor = p.ink),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = p.ink,
        )
    }
}
