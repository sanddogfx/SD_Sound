package com.sanddogfx.sdsound.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val speed: Float = 1.0f,
    val autoUpdateCheck: Boolean = true,
    val lastUpdateCheck: Long = 0L,
)

class SettingsStore(private val store: KeyValueStore) {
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
    }

    private fun load() = Settings(
        theme = store.getString("theme")?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        language = store.getString("language")?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.SYSTEM,
        speed = store.getString("speed")?.toFloatOrNull()?.let(PlaybackSpeeds::clamp) ?: 1.0f,
        autoUpdateCheck = store.getString("auto_update")?.toBooleanStrictOrNull() ?: true,
        lastUpdateCheck = store.getString("last_update_check")?.toLongOrNull() ?: 0L,
    )
}
