package com.sanddogfx.sdsound.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Subscriptions and downloaded episodes.
 * An episode is always identified by its audio URL (also for bookmarks and saved positions);
 * a downloaded copy only changes where the sound is read from.
 */
class PodcastStore(private val store: KeyValueStore) {
    private val subsSerializer = ListSerializer(Podcast.serializer())
    private val mapSerializer = MapSerializer(String.serializer(), String.serializer())
    private val idsSerializer = MapSerializer(String.serializer(), Long.serializer())

    private val _subscriptions = MutableStateFlow(loadSubs())
    val subscriptions: StateFlow<List<Podcast>> = _subscriptions.asStateFlow()

    /** audio URL -> local file URI of finished downloads. */
    private val _downloaded = MutableStateFlow(load(KEY_DOWNLOADED, mapSerializer))
    val downloaded: StateFlow<Map<String, String>> = _downloaded.asStateFlow()

    /** audio URL -> system download id of downloads in progress. */
    private val _pending = MutableStateFlow(load(KEY_PENDING, idsSerializer))
    val pending: StateFlow<Map<String, Long>> = _pending.asStateFlow()

    fun isSubscribed(feedUrl: String) = _subscriptions.value.any { it.feedUrl == feedUrl }

    fun subscribe(podcast: Podcast) {
        val feed = podcast.feedUrl ?: return
        if (isSubscribed(feed)) return
        persistSubs((_subscriptions.value + podcast).sortedWith(compareBy(NaturalOrder) { it.title }))
    }

    fun unsubscribe(feedUrl: String) = persistSubs(_subscriptions.value.filterNot { it.feedUrl == feedUrl })

    fun localUri(audioUrl: String): String? = _downloaded.value[audioUrl]

    fun addPending(audioUrl: String, downloadId: Long) {
        _pending.value = _pending.value + (audioUrl to downloadId)
        store.putString(KEY_PENDING, Json.encodeToString(idsSerializer, _pending.value))
    }

    fun finishDownload(audioUrl: String, localUri: String?) {
        _pending.value = _pending.value - audioUrl
        store.putString(KEY_PENDING, Json.encodeToString(idsSerializer, _pending.value))
        if (localUri != null) {
            _downloaded.value = _downloaded.value + (audioUrl to localUri)
            store.putString(KEY_DOWNLOADED, Json.encodeToString(mapSerializer, _downloaded.value))
        }
    }

    fun removeDownload(audioUrl: String) {
        _downloaded.value = _downloaded.value - audioUrl
        store.putString(KEY_DOWNLOADED, Json.encodeToString(mapSerializer, _downloaded.value))
    }

    private fun persistSubs(list: List<Podcast>) {
        _subscriptions.value = list
        store.putString(KEY_SUBS, Json.encodeToString(subsSerializer, list))
    }

    private fun loadSubs(): List<Podcast> = store.getString(KEY_SUBS)?.let {
        runCatching { json.decodeFromString(subsSerializer, it) }.getOrNull()
    } ?: emptyList()

    private fun <K, V> load(key: String, s: kotlinx.serialization.KSerializer<Map<K, V>>): Map<K, V> =
        store.getString(key)?.let { runCatching { json.decodeFromString(s, it) }.getOrNull() } ?: emptyMap()

    companion object {
        const val KEY_SUBS = "podcast_subscriptions"
        const val KEY_DOWNLOADED = "podcast_downloaded"
        const val KEY_PENDING = "podcast_pending"
        private val json = Json { ignoreUnknownKeys = true }
    }
}
