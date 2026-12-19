package com.sanddogfx.sdsound.core

import kotlinx.serialization.Serializable

/** A user bookmark inside an audio file. */
@Serializable
data class Bookmark(
    val id: String,
    val mediaUri: String,
    val mediaTitle: String,
    val positionMs: Long,
    val title: String,
    val note: String = "",
    val createdAt: Long,
)

/** A folder the user added to the library (an Android SAF tree URI on Android). */
@Serializable
data class LibraryFolder(
    val uri: String,
    val name: String,
)

/** One playable item in a queue. */
@Serializable
data class QueueItem(
    val uri: String,
    val title: String,
)

/** What was playing last time, so the app can offer "Continue". */
@Serializable
data class LastSession(
    val items: List<QueueItem>,
    val index: Int,
) {
    val current: QueueItem? get() = items.getOrNull(index)
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How the bottom tabs look: icons with the active tab's label, icons only, or words only. */
enum class NavStyle { ICONS_LABEL, ICONS, TEXT }

/** A saved backlight setting. brightness -1 means "as in the system". */
@Serializable
data class InkPreset(
    val night: Boolean,
    val hue: Int,
    val saturation: Int,
    val brightness: Int = -1,
)

/** Languages offered in the app. Ukrainian is intentionally not included. */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    RUSSIAN("ru"),
    POLISH("pl"),
    BELARUSIAN("be"),
}
