package com.sanddogfx.sdsound.core

import kotlinx.serialization.json.Json

/** Remembers where the user stopped in every file, plus the last played queue. */
class PositionStore(private val store: KeyValueStore) {

    fun get(uri: String): Long = store.getString(KEY_PREFIX + uri)?.toLongOrNull() ?: 0L

    /**
     * Saves the position. When the file is (almost) finished the position is reset,
     * so it starts from the beginning next time.
     */
    fun save(uri: String, positionMs: Long, durationMs: Long) {
        val value = normalize(positionMs, durationMs)
        if (value <= 0L) store.putString(KEY_PREFIX + uri, null)
        else store.putString(KEY_PREFIX + uri, value.toString())
    }

    fun clear(uri: String) = store.putString(KEY_PREFIX + uri, null)

    fun saveSession(session: LastSession?) {
        store.putString(KEY_SESSION, session?.let { json.encodeToString(LastSession.serializer(), it) })
    }

    fun lastSession(): LastSession? = store.getString(KEY_SESSION)?.let {
        runCatching { json.decodeFromString(LastSession.serializer(), it) }.getOrNull()
    }?.takeIf { it.items.isNotEmpty() }

    companion object {
        const val KEY_PREFIX = "pos:"
        const val KEY_SESSION = "last_session"
        /** If less than this is left, the file counts as finished. */
        const val FINISHED_THRESHOLD_MS = 3_000L
        /** Positions smaller than this are not worth remembering. */
        const val MIN_POSITION_MS = 2_000L
        private val json = Json { ignoreUnknownKeys = true }

        fun normalize(positionMs: Long, durationMs: Long): Long {
            if (positionMs < MIN_POSITION_MS) return 0L
            if (durationMs > 0 && durationMs - positionMs < FINISHED_THRESHOLD_MS) return 0L
            return positionMs
        }
    }
}
