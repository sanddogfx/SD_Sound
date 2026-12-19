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
    val inkPresets: List<InkPreset> = emptyList(),
    val navStyle: NavStyle = NavStyle.ICONS_LABEL,
)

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
        store.putString("ink_presets", json.encodeToString(presetSerializer, new.inkPresets))
        store.putString("nav_style", new.navStyle.name)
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
        inkPresets = store.getString("ink_presets")
            ?.let { runCatching { json.decodeFromString(presetSerializer, it) }.getOrNull() } ?: emptyList(),
        navStyle = store.getString("nav_style")?.let { runCatching { NavStyle.valueOf(it) }.getOrNull() } ?: NavStyle.ICONS_LABEL,
    )
}
