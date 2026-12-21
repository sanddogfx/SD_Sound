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

    /** feed URL -> publication time (epoch millis) of the newest episode the user has already seen. */
    private val _seen = MutableStateFlow(load(KEY_SEEN, idsSerializer))
    val seen: StateFlow<Map<String, Long>> = _seen.asStateFlow()

    /** Marks everything published up to [upTo] as seen; never moves backwards. */
    fun markSeen(feedUrl: String, upTo: Long) {
        if (upTo <= (_seen.value[feedUrl] ?: Long.MIN_VALUE)) return
        _seen.value = _seen.value + (feedUrl to upTo)
        store.putString(KEY_SEEN, Json.encodeToString(idsSerializer, _seen.value))
    }

    fun isSubscribed(feedUrl: String) = _subscriptions.value.any { it.feedUrl == feedUrl }

    fun subscribe(podcast: Podcast, now: Long) {
        val feed = podcast.feedUrl ?: return
        if (isSubscribed(feed)) return
        persistSubs((_subscriptions.value + podcast).sortedWith(compareBy(NaturalOrder) { it.title }))
        // Only episodes published after subscribing count as new.
        if (feed !in _seen.value) markSeen(feed, now)
    }

    fun unsubscribe(feedUrl: String) {
        persistSubs(_subscriptions.value.filterNot { it.feedUrl == feedUrl })
        _seen.value = _seen.value - feedUrl
        store.putString(KEY_SEEN, Json.encodeToString(idsSerializer, _seen.value))
    }

    /** audio URL -> cover address, noted when an episode is played or queued so the player can show it later. */
    private var artwork = load(KEY_ARTWORK, mapSerializer)

    fun artworkFor(audioUrl: String): String? = artwork[audioUrl]?.takeIf { it.isNotBlank() }

    fun rememberArtwork(audioUrl: String, url: String) {
        if (url.isBlank() || artwork[audioUrl] == url) return
        // Newest last; the oldest entries go first so the list stays small.
        artwork = (artwork - audioUrl + (audioUrl to url)).let { m -> if (m.size > MAX_ARTWORK) m.entries.drop(m.size - MAX_ARTWORK).associate { it.key to it.value } else m }
        store.putString(KEY_ARTWORK, Json.encodeToString(mapSerializer, artwork))
    }

    /** Fills in the cover of an older subscription that was saved before covers existed. */
    fun setSubscriptionArtwork(feedUrl: String, url: String) {
        if (url.isBlank()) return
        val list = _subscriptions.value
        if (list.none { it.feedUrl == feedUrl && it.artworkUrl.isBlank() }) return
        persistSubs(list.map { if (it.feedUrl == feedUrl && it.artworkUrl.isBlank()) it.copy(artworkUrl = url) else it })
    }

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
        const val KEY_SEEN = "podcast_seen"
        const val KEY_ARTWORK = "podcast_artwork"
        private const val MAX_ARTWORK = 300
        private val json = Json { ignoreUnknownKeys = true }
    }
}
