package com.sanddogfx.sdsound.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class BookmarkRepository(
    private val store: KeyValueStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idGenerator: () -> String = { java.util.UUID.randomUUID().toString() },
) {
    private val serializer = ListSerializer(Bookmark.serializer())
    private val _bookmarks = MutableStateFlow(load())
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks.asStateFlow()

    fun forMedia(uri: String): List<Bookmark> =
        _bookmarks.value.filter { it.mediaUri == uri }.sortedBy { it.positionMs }

    fun add(mediaUri: String, mediaTitle: String, positionMs: Long, title: String, note: String): Bookmark {
        val bookmark = Bookmark(
            id = idGenerator(),
            mediaUri = mediaUri,
            mediaTitle = mediaTitle,
            positionMs = positionMs.coerceAtLeast(0),
            title = title.trim(),
            note = note.trim(),
            createdAt = clock(),
        )
        persist(_bookmarks.value + bookmark)
        return bookmark
    }

    fun update(id: String, title: String, note: String) {
        persist(_bookmarks.value.map { if (it.id == id) it.copy(title = title.trim(), note = note.trim()) else it })
    }

    fun delete(id: String) {
        persist(_bookmarks.value.filterNot { it.id == id })
    }

    /** Groups bookmarks by file, newest file first, bookmarks inside a file by position. */
    fun grouped(): List<Pair<String, List<Bookmark>>> = group(_bookmarks.value)

    private fun persist(list: List<Bookmark>) {
        _bookmarks.value = list
        store.putString(KEY, json.encodeToString(serializer, list))
    }

    private fun load(): List<Bookmark> = store.getString(KEY)?.let {
        runCatching { json.decodeFromString(serializer, it) }.getOrNull()
    } ?: emptyList()

    companion object {
        const val KEY = "bookmarks"
        private val json = Json { ignoreUnknownKeys = true }

        fun group(list: List<Bookmark>): List<Pair<String, List<Bookmark>>> =
            list.groupBy { it.mediaUri }
                .values
                .sortedByDescending { group -> group.maxOf { it.createdAt } }
                .map { group -> group.first().mediaTitle to group.sortedBy { it.positionMs } }
    }
}
