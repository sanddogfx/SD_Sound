package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.InkColors
import com.sanddogfx.sdsound.core.InkPreset
import com.sanddogfx.sdsound.core.Settings
import kotlin.math.roundToInt

/** Everything the backlight panel can change. */
class BacklightActions(
    val onNight: (Boolean) -> Unit = {},
    val onHue: (Int) -> Unit = {},
    val onSaturation: (Int) -> Unit = {},
    val onBrightness: (Int) -> Unit = {},
    val onInkTint: (Int) -> Unit = {},
    val onSavePreset: () -> Unit = {},
    val onApplyPreset: (InkPreset) -> Unit = {},
    val onDeletePreset: (InkPreset) -> Unit = {},
)

/**
 * Backlight panel as a sheet at the bottom of the screen. The screen behind it is not dimmed,
 * so the colour can be judged while it is being changed.
 */
@Composable
fun BacklightDialog(night: Boolean, settings: Settings, actions: BacklightActions, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val view = LocalView.current
        SideEffect {
            window?.setDimAmount(0f)
            // Android's buttons drawn in ink colour on a see-through bar, like in the main window.
            window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightNavigationBars = !night }
        }
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            BacklightPanel(
                night = night,
                settings = settings,
                actions = actions,
                onDone = onDismiss,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(12.dp)
                    // Swallow taps on the panel itself so they do not close it.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BacklightPanel(
    night: Boolean,
    settings: Settings,
    actions: BacklightActions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = palette
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .fillMaxWidth()
            .lcdShadow()
            .background(p.paper, shape)
            .border(2.dp, p.ink, shape)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(stringResource(R.string.backlight), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.ink)
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeButton(Modifier.weight(1f), !night, Icons.Outlined.LightMode, stringResource(R.string.mode_day)) { actions.onNight(false) }
            ModeButton(Modifier.weight(1f), night, Icons.Outlined.DarkMode, stringResource(R.string.mode_night)) { actions.onNight(true) }
        }

        PanelSlider(
            label = stringResource(R.string.hue),
            valueText = "${settings.hue}°",
            value = settings.hue.toFloat(),
            range = 0f..360f,
        ) { actions.onHue(it.roundToInt()) }

        PanelSlider(
            label = stringResource(R.string.saturation),
            valueText = "${settings.saturation}%",
            value = settings.saturation.toFloat(),
            range = 0f..100f,
        ) { actions.onSaturation(it.roundToInt()) }

        // How strongly the dark colour (ink by day, background at night) takes the hue, like an old LCD.
        PanelSlider(
            label = stringResource(if (night) R.string.ink_tint_night else R.string.ink_tint_day),
            valueText = "${settings.inkTint}%",
            value = settings.inkTint.toFloat(),
            range = 0f..100f,
        ) { actions.onInkTint(it.roundToInt()) }

        val level = if (settings.brightness < 0) 100 else settings.brightness.coerceIn(InkColors.MIN_BRIGHTNESS, 100)
        PanelSlider(
            label = stringResource(R.string.brightness),
            valueText = "$level%",
            value = level.toFloat(),
            range = InkColors.MIN_BRIGHTNESS.toFloat()..100f,
        ) { actions.onBrightness(it.roundToInt()) }

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            InkSectionLabel(stringResource(R.string.my_presets), Modifier.weight(1f))
            InkButton(onClick = actions.onSavePreset, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                Icon(Icons.Outlined.Add, null, tint = p.ink)
                Text(stringResource(R.string.save), color = p.ink, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (settings.inkPresets.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.inkPresets.forEachIndexed { i, preset ->
                    val active = preset.night == night && preset.hue == settings.hue &&
                        preset.saturation == settings.saturation && preset.brightness == settings.brightness &&
                        preset.inkTint == settings.inkTint
                    val mode = stringResource(if (preset.night) R.string.mode_night else R.string.mode_day).lowercase()
                    InkButton(
                        onClick = { actions.onApplyPreset(preset) },
                        onLongClick = { actions.onDeletePreset(preset) },
                        strong = active,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            stringResource(R.string.preset_name, i + 1) + " · " + mode,
                            color = p.ink,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Text(stringResource(R.string.presets_hint), fontSize = 13.sp, color = p.ink)
        Spacer(Modifier.height(16.dp))
        InkButton(onClick = onDone, strong = true, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.done), color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun ModeButton(
    modifier: Modifier,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val p = palette
    InkButton(onClick = onClick, strong = selected, modifier = modifier, shape = RoundedCornerShape(12.dp)) {
        Icon(icon, null, tint = p.ink)
        Text(label, color = p.ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, fontSize = 16.sp)
    }
}

@Composable
private fun PanelSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onReset: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
) {
    val p = palette
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
        if (onReset != null) {
            Text(
                stringResource(R.string.brightness_system),
                Modifier.clickable(onClick = onReset).padding(horizontal = 4.dp, vertical = 2.dp),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.ink,
                textDecoration = TextDecoration.Underline,
            )
        }
        Text(
            valueText,
            Modifier.padding(start = 10.dp),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = p.ink,
            style = tabular,
        )
    }
    InkSlider(
        value = value,
        onValueChange = onChange,
        valueRange = range,
        knob = 18.dp,
        contentDescription = label,
    )
}
