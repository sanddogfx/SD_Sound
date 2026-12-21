package com.sanddogfx.sdsound.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val speed: Float = 1.0f,
    val autoUpdateCheck: Boolean = true,
    val lastUpdateCheck: Long = 0L,
    /** Backlight tint, see [InkColors]. */
    val hue: Int = 40,
    val saturation: Int = 0,
    /** Screen brightness inside the app, 0..100, or -1 to keep the system brightness. */
    val brightness: Int = -1,
    /** How strongly the dark colour takes the backlight's hue, 0..100, see [InkColors]. */
    val inkTint: Int = InkColors.DEFAULT_INK_TINT,
    val inkPresets: List<InkPreset> = emptyList(),
    val navStyle: NavStyle = NavStyle.ICONS_LABEL,
    /** LCD look: every ink stroke casts a faint copy of itself, shifted down and right. */
    val lcdShadow: Boolean = true,
    /** Shadow strength in percent, [LcdShadow.MIN_STRENGTH]..[LcdShadow.MAX_STRENGTH]. */
    val lcdStrength: Int = LcdShadow.DEFAULT_STRENGTH,
    /** Shadow shift in dp, [LcdShadow.MIN_OFFSET]..[LcdShadow.MAX_OFFSET]. */
    val lcdOffset: Int = LcdShadow.DEFAULT_OFFSET,
    /** Where the shadow falls, degrees clockwise from straight up: 90 right, 180 down. */
    val lcdAngle: Int = LcdShadow.DEFAULT_ANGLE,
    /** Strength of the press ripple in percent (10 = Material's default look), 0 = off. */
    val lcdPress: Int = LcdShadow.DEFAULT_PRESS,
)

object LcdShadow {
    const val MIN_STRENGTH = 5
    const val MAX_STRENGTH = 25
    const val DEFAULT_STRENGTH = 15
    const val MIN_OFFSET = 1
    const val MAX_OFFSET = 6
    const val DEFAULT_OFFSET = 3
    const val DEFAULT_ANGLE = 135
    const val MAX_PRESS = 30
    const val DEFAULT_PRESS = 10
}

class SettingsStore(private val store: KeyValueStore) {
    private val presetSerializer = ListSerializer(InkPreset.serializer())
    private val json = Json { ignoreUnknownKeys = true }

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        val new = change(_settings.value)
        _settings.value = new
        store.putString("theme", new.theme.name)
        store.putString("language", new.language.name)
        store.putString("speed", new.speed.toString())
        store.putString("auto_update", new.autoUpdateCheck.toString())
        store.putString("last_update_check", new.lastUpdateCheck.toString())
        store.putString("ink_hue", new.hue.toString())
        store.putString("ink_saturation", new.saturation.toString())
        store.putString("brightness", new.brightness.toString())
        store.putString("ink_tint", new.inkTint.toString())
        store.putString("ink_presets", json.encodeToString(presetSerializer, new.inkPresets))
        store.putString("nav_style", new.navStyle.name)
        store.putString("lcd_shadow", new.lcdShadow.toString())
        store.putString("lcd_strength", new.lcdStrength.toString())
        store.putString("lcd_offset", new.lcdOffset.toString())
        store.putString("lcd_angle", new.lcdAngle.toString())
        store.putString("press_ripple", new.lcdPress.toString())
    }

    private fun load() = Settings(
        theme = store.getString("theme")?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        language = store.getString("language")?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.SYSTEM,
        speed = store.getString("speed")?.toFloatOrNull()?.let(PlaybackSpeeds::clamp) ?: 1.0f,
        autoUpdateCheck = store.getString("auto_update")?.toBooleanStrictOrNull() ?: true,
        lastUpdateCheck = store.getString("last_update_check")?.toLongOrNull() ?: 0L,
        hue = store.getString("ink_hue")?.toIntOrNull()?.coerceIn(0, 360) ?: 40,
        saturation = store.getString("ink_saturation")?.toIntOrNull()?.coerceIn(0, 100) ?: 0,
        brightness = store.getString("brightness")?.toIntOrNull()?.coerceIn(-1, 100) ?: -1,
        inkTint = store.getString("ink_tint")?.toIntOrNull()?.coerceIn(0, 100) ?: InkColors.DEFAULT_INK_TINT,
        inkPresets = store.getString("ink_presets")
            ?.let { runCatching { json.decodeFromString(presetSerializer, it) }.getOrNull() } ?: emptyList(),
        navStyle = store.getString("nav_style")?.let { runCatching { NavStyle.valueOf(it) }.getOrNull() } ?: NavStyle.ICONS_LABEL,
        lcdShadow = store.getString("lcd_shadow")?.toBooleanStrictOrNull() ?: true,
        lcdStrength = store.getString("lcd_strength")?.toIntOrNull()
            ?.coerceIn(LcdShadow.MIN_STRENGTH, LcdShadow.MAX_STRENGTH) ?: LcdShadow.DEFAULT_STRENGTH,
        lcdOffset = store.getString("lcd_offset")?.toIntOrNull()
            ?.coerceIn(LcdShadow.MIN_OFFSET, LcdShadow.MAX_OFFSET) ?: LcdShadow.DEFAULT_OFFSET,
        lcdAngle = store.getString("lcd_angle")?.toIntOrNull()?.let { ((it % 360) + 360) % 360 } ?: LcdShadow.DEFAULT_ANGLE,
        lcdPress = store.getString("press_ripple")?.toIntOrNull()?.coerceIn(0, LcdShadow.MAX_PRESS) ?: LcdShadow.DEFAULT_PRESS,
    )
}
