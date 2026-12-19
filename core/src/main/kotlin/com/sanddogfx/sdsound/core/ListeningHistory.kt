package com.sanddogfx.sdsound.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** What the user has listened to: where they are, how long it is, whether it is finished. */
@Serializable
data class HistoryEntry(
    /** File URI or podcast episode audio URL (same id as positions and bookmarks). */
    val uri: String,
    val title: String,
    /** Podcast name for episodes, empty for files. */
    val subtitle: String = "",
    val positionMs: Long = 0,
    /** 0 when not known yet. */
    val durationMs: Long = 0,
    val finished: Boolean = false,
    /** When it was last played or changed, epoch millis. Sorts the "Recent" list. */
    val updatedAt: Long = 0,
) {
    val isPodcast: Boolean get() = uri.startsWith("http", ignoreCase = true)

    /** Time left, or null when the length is unknown. */
    val remainingMs: Long? get() = if (durationMs > 0) (durationMs - positionMs).coerceAtLeast(0) else null

    /** 0..1, or null when the length is unknown. */
    val progress: Float? get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else null

    val state: ListenState get() = when {
        finished -> ListenState.FINISHED
        positionMs > 0 -> ListenState.STARTED
        else -> ListenState.NEW
    }
}

enum class ListenState { NEW, STARTED, FINISHED }

/**
 * Listening history kept next to the saved positions. Written by the player a few times a minute
 * at most (pause, item change, every 15 s while playing), so it costs nothing noticeable.
 */
class ListeningHistory(private val store: KeyValueStore, private val now: () -> Long = System::currentTimeMillis) {
    private val serializer = ListSerializer(HistoryEntry.serializer())
    private val _entries = MutableStateFlow(load())

    /** By uri. */
    val entries: StateFlow<Map<String, HistoryEntry>> = _entries.asStateFlow()

    /** Most recent first. */
    fun recent(limit: Int = Int.MAX_VALUE): List<HistoryEntry> =
        _entries.value.values.sortedByDescending { it.updatedAt }.take(limit)

    operator fun get(uri: String): HistoryEntry? = _entries.value[uri]

    /** Called when playback starts, so the item shows up at the top even before the first save. */
    fun started(uri: String, title: String, subtitle: String = "", durationMs: Long = 0) = change(uri) { old ->
        (old ?: HistoryEntry(uri, title)).copy(
            title = title.ifBlank { old?.title.orEmpty() },
            subtitle = subtitle.ifBlank { old?.subtitle.orEmpty() },
            durationMs = old?.durationMs?.takeIf { it > 0 } ?: durationMs,
            updatedAt = now(),
        )
    }

    /**
     * Saves where the user is. Close to the end ([isNearEnd]) counts as listened to the end.
     * A finished mark stays until the user removes it, even when they listen again.
     */
    fun record(uri: String, title: String, positionMs: Long, durationMs: Long) = change(uri) { old ->
        val duration = if (durationMs > 0) durationMs else old?.durationMs ?: 0
        val nearEnd = isNearEnd(positionMs, duration)
        (old ?: HistoryEntry(uri, title)).copy(
            title = title.ifBlank { old?.title.orEmpty() },
            positionMs = if (nearEnd) duration else positionMs.coerceAtLeast(0),
            durationMs = duration,
            finished = (old?.finished ?: false) || nearEnd,
            updatedAt = now(),
        )
    }

    /** Played to the very end (the player moved on by itself). */
    fun ended(uri: String, title: String) = change(uri) { old ->
        val e = old ?: HistoryEntry(uri, title)
        e.copy(finished = true, positionMs = e.durationMs, updatedAt = now())
    }

    /** Manual mark from a long press. Unmarking starts the file over. */
    fun setFinished(uri: String, title: String, finished: Boolean) = change(uri) { old ->
        val e = old ?: HistoryEntry(uri, title, updatedAt = now())
        if (finished) e.copy(finished = true, positionMs = e.durationMs)
        else e.copy(finished = false, positionMs = 0)
    }

    /** Takes it off the Recent list (the saved position stays). */
    fun remove(uri: String) {
        if (uri !in _entries.value) return
        persist(_entries.value - uri)
    }

    private fun change(uri: String, block: (HistoryEntry?) -> HistoryEntry) {
        val updated = block(_entries.value[uri])
        if (_entries.value[uri] == updated) return
        var map = _entries.value + (uri to updated)
        if (map.size > MAX_ENTRIES) {
            map = map.values.sortedByDescending { it.updatedAt }.take(MAX_ENTRIES).associateBy { it.uri }
        }
        persist(map)
    }

    private fun persist(map: Map<String, HistoryEntry>) {
        _entries.value = map
        store.putString(KEY, json.encodeToString(serializer, map.values.toList()))
    }

    private fun load(): Map<String, HistoryEntry> = store.getString(KEY)?.let {
        runCatching { json.decodeFromString(serializer, it) }.getOrNull()
    }.orEmpty().associateBy { it.uri }

    companion object {
        const val KEY = "history"
        /** Less than a minute left = listened to the end (credits, outro, ads). */
        const val FINISHED_LEFT_MS = 60_000L

        /** Less than a minute, or less than a tenth for short files (songs), is left. */
        fun isNearEnd(positionMs: Long, durationMs: Long): Boolean =
            durationMs > 0 && durationMs - positionMs < minOf(FINISHED_LEFT_MS, durationMs / 10)

        const val MAX_ENTRIES = 300
        private val json = Json { ignoreUnknownKeys = true }
    }
}
