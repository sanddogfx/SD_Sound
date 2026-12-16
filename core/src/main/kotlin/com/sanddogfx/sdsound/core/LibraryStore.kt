package com.sanddogfx.sdsound.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Folders the user added to the library. */
class LibraryStore(private val store: KeyValueStore) {
    private val serializer = ListSerializer(LibraryFolder.serializer())
    private val _folders = MutableStateFlow(load())
    val folders: StateFlow<List<LibraryFolder>> = _folders.asStateFlow()

    fun add(folder: LibraryFolder) {
        if (_folders.value.any { it.uri == folder.uri }) return
        persist((_folders.value + folder).sortedWith(compareBy(NaturalOrder) { it.name }))
    }

    fun remove(uri: String) = persist(_folders.value.filterNot { it.uri == uri })

    private fun persist(list: List<LibraryFolder>) {
        _folders.value = list
        store.putString(KEY, json.encodeToString(serializer, list))
    }

    private fun load(): List<LibraryFolder> = store.getString(KEY)?.let {
        runCatching { json.decodeFromString(serializer, it) }.getOrNull()
    } ?: emptyList()

    companion object {
        const val KEY = "library_folders"
        private val json = Json { ignoreUnknownKeys = true }
    }
}
