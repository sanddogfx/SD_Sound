package com.sanddogfx.sdsound

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.sanddogfx.sdsound.core.AppLanguage
import com.sanddogfx.sdsound.core.AudioFiles
import com.sanddogfx.sdsound.core.Bookmark
import com.sanddogfx.sdsound.core.InkPreset
import com.sanddogfx.sdsound.core.LastSession
import com.sanddogfx.sdsound.core.Episode
import com.sanddogfx.sdsound.core.HistoryEntry
import com.sanddogfx.sdsound.core.LibraryFolder
import com.sanddogfx.sdsound.core.NewEpisode
import com.sanddogfx.sdsound.core.Podcast
import com.sanddogfx.sdsound.core.PodcastUpdates
import com.sanddogfx.sdsound.core.PodcastCountries
import com.sanddogfx.sdsound.core.PlaybackSpeeds
import com.sanddogfx.sdsound.core.PlayQueue
import com.sanddogfx.sdsound.core.QueueItem
import com.sanddogfx.sdsound.core.QueueMode
import com.sanddogfx.sdsound.core.QueueOp
import com.sanddogfx.sdsound.core.SeekSteps
import com.sanddogfx.sdsound.core.ThemeMode
import com.sanddogfx.sdsound.core.UpdateInfo
import com.sanddogfx.sdsound.core.UpdateLogic
import com.sanddogfx.sdsound.library.CoverLoader
import com.sanddogfx.sdsound.library.DocEntry
import com.sanddogfx.sdsound.library.DocumentBrowser
import com.sanddogfx.sdsound.playback.PlaybackService
import com.sanddogfx.sdsound.playback.SessionCommands
import com.sanddogfx.sdsound.podcast.EpisodeDownloader
import com.sanddogfx.sdsound.podcast.PodcastClient
import com.sanddogfx.sdsound.update.Updater
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.app.DownloadManager
import java.util.Locale

data class PlayerUiState(
    val mediaId: String? = null,
    val title: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val index: Int = 0,
    val count: Int = 0,
    val sleepEndsAt: Long? = null,
    val sleepEndOfTrack: Boolean = false,
) {
    val hasMedia: Boolean get() = mediaId != null
}

data class PathEntry(val treeUri: String, val documentId: String, val name: String)

data class LibraryUiState(
    val folders: List<LibraryFolder> = emptyList(),
    val path: List<PathEntry> = emptyList(),
    val entries: List<DocEntry> = emptyList(),
    val loading: Boolean = false,
    /** The open folder could not be read (removed, or the access was lost). */
    val error: Boolean = false,
    val lastSession: LastSession? = null,
)

enum class PodcastSection { SUBSCRIPTIONS, NEW, TOP }

data class PodcastListState(
    val items: List<Podcast> = emptyList(),
    val loading: Boolean = false,
    val error: Boolean = false,
)

data class PodcastDetailState(
    val podcast: Podcast,
    val episodes: List<Episode> = emptyList(),
    val loading: Boolean = true,
    val error: Boolean = false,
    /** Episodes published after this moment are marked "new" (Long.MAX_VALUE: none). */
    val newSince: Long = Long.MAX_VALUE,
)

data class PodcastsUiState(
    val section: PodcastSection = PodcastSection.SUBSCRIPTIONS,
    val country: String = "US",
    val genreId: Int? = null,
    /** Text in the search box. */
    val query: String = "",
    /** The term of the search whose results are shown, or null when no search is open. */
    val searched: String? = null,
    val list: PodcastListState = PodcastListState(),
    val detail: PodcastDetailState? = null,
    /** New episodes of subscribed podcasts, newest first; filled by a check when the app opens. */
    val newItems: List<NewEpisode> = emptyList(),
    val checking: Boolean = false,
    /** Epoch millis of the last finished check, 0 = never. */
    val checkedAt: Long = 0,
) {
    val canGoBack: Boolean get() = detail != null || searched != null
}

sealed interface EpisodeDownload {
    data object Done : EpisodeDownload
    data class Active(val percent: Int) : EpisodeDownload
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val percent: Int) : UpdateState
    data class NeedsPermission(val info: UpdateInfo) : UpdateState
    data object Error : UpdateState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    private val browser = DocumentBrowser(app)
    private val updater = Updater(app)
    private val covers = CoverLoader.get(app)
    private val podcastClient = PodcastClient()
    private val downloader = EpisodeDownloader(app)

    val settings = c.settings.settings
    val bookmarks = c.bookmarks.bookmarks
    val subscriptions = c.podcasts.subscriptions

    /** Listening history by uri: where the user is in each file or episode and whether it is finished. */
    val history = c.history.entries

    private var controller: MediaController? = null

    /** Actions asked for before the player connected (cold start from "Open with"); they run once it is ready. */
    private val waitingForController = mutableListOf<() -> Unit>()
    private val controllerFuture: ListenableFuture<MediaController>

    private val _player = MutableStateFlow(PlayerUiState(speed = settings.value.speed))
    private val ticker = flow {
        while (true) {
            emit(Unit)
            delay(500)
        }
    }

    /** Position is refreshed twice a second only while the UI is visible. */
    val player: StateFlow<PlayerUiState> = combine(_player, ticker) { s, _ ->
        val ctrl = controller
        if (ctrl != null && s.hasMedia) s.copy(positionMs = ctrl.currentPosition, durationMs = ctrl.duration.coerceAtLeast(0))
        else s
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(1_000), _player.value)

    private val _queue = MutableStateFlow<List<QueueItem>>(emptyList())

    /** Everything in the player's queue, in play order. Rebuilt only when the queue changes. */
    val queue: StateFlow<List<QueueItem>> = _queue.asStateFlow()

    private val _library = MutableStateFlow(LibraryUiState(folders = c.library.folders.value, lastSession = c.positions.lastSession()))
    val library: StateFlow<LibraryUiState> = _library.asStateFlow()

    private val _cover = MutableStateFlow<ImageBitmap?>(null)

    /** Cover of the current file, or null when it has none. */
    val cover: StateFlow<ImageBitmap?> = _cover.asStateFlow()
    private var coverFor: String? = null
    private var coverJob: Job? = null

    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val update: StateFlow<UpdateState> = _update.asStateFlow()

    private val _podcasts = MutableStateFlow(PodcastsUiState(country = PodcastCountries.default(Locale.getDefault().country)))
    val podcasts: StateFlow<PodcastsUiState> = _podcasts.asStateFlow()
    private val downloadPercent = MutableStateFlow<Map<String, Int>>(emptyMap())

    /** Per episode (by audio URL): downloaded, or percent while downloading. */
    val downloads: StateFlow<Map<String, EpisodeDownload>> =
        combine(c.podcasts.downloaded, c.podcasts.pending, downloadPercent) { done, pending, percent ->
            done.mapValues<String, String, EpisodeDownload> { EpisodeDownload.Done } +
                pending.mapValues { EpisodeDownload.Active(percent[it.key] ?: 0) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    private var listJob: Job? = null
    private var detailJob: Job? = null
    private var updatesJob: Job? = null
    private var pollJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) refreshQueue()
            refresh()
        }
    }

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(app, token)
            .setListener(object : MediaController.Listener {
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) = applySleepExtras(extras)
            })
            .buildAsync()
        controllerFuture.addListener({
            val ctrl = runCatching { controllerFuture.get() }.getOrNull() ?: return@addListener
            controller = ctrl
            ctrl.addListener(playerListener)
            refreshQueue()
            refresh()
            applySleepExtras(ctrl.sessionExtras)
            waitingForController.toList().also { waitingForController.clear() }.forEach { it() }
        }, ContextCompat.getMainExecutor(app))

        viewModelScope.launch { c.library.folders.collect { f -> _library.update { it.copy(folders = f) } } }

        // Nothing subscribed yet: open on the charts, that is where people look for something new.
        if (c.podcasts.subscriptions.value.isEmpty()) {
            _podcasts.update { it.copy(section = PodcastSection.TOP) }
        } else {
            refreshUpdates()
        }

        viewModelScope.launch {
            // Forget downloads whose file was removed from outside.
            val gone = withContext(Dispatchers.IO) { c.podcasts.downloaded.value.filter { !downloader.exists(it.value) }.keys }
            gone.forEach(c.podcasts::removeDownload)
            pollDownloads()
        }

        if (UpdateLogic.shouldAutoCheck(settings.value, System.currentTimeMillis())) checkForUpdate(auto = true)
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        MediaController.releaseFuture(controllerFuture)
    }

    private fun refresh() {
        val ctrl = controller ?: return
        val item = ctrl.currentMediaItem
        _player.update {
            it.copy(
                mediaId = item?.mediaId,
                title = item?.mediaMetadata?.title?.toString().orEmpty(),
                isPlaying = ctrl.isPlaying,
                positionMs = ctrl.currentPosition,
                durationMs = ctrl.duration.coerceAtLeast(0),
                speed = ctrl.playbackParameters.speed,
                index = ctrl.currentMediaItemIndex,
                count = ctrl.mediaItemCount,
            )
        }
        if (item == null) _library.update { it.copy(lastSession = c.positions.lastSession()) }
        loadCover(item?.mediaId)
    }

    private fun refreshQueue() {
        val ctrl = controller ?: return
        _queue.value = (0 until ctrl.mediaItemCount).map {
            val mi = ctrl.getMediaItemAt(it)
            QueueItem(mi.mediaId, mi.mediaMetadata.title?.toString().orEmpty())
        }
    }

    private fun loadCover(mediaId: String?) {
        if (mediaId == coverFor) return
        coverFor = mediaId
        coverJob?.cancel()
        _cover.value = null
        if (mediaId == null) return
        val web = mediaId.startsWith("http", ignoreCase = true)
        // A podcast episode: the cover noted when it was played or queued. Without one, no picture.
        val art = if (web) c.podcasts.artworkFor(mediaId) ?: return else null
        coverJob = viewModelScope.launch {
            val bitmap = if (art != null) covers.loadUrl(art) else covers.load(mediaId)
            if (coverFor == mediaId) _cover.value = bitmap?.asImageBitmap()
        }
    }

    private fun applySleepExtras(extras: Bundle) {
        val endsAt = extras.getLong(SessionCommands.EXTRA_SLEEP_ENDS_AT, 0L).takeIf { it > 0 }
        val eot = extras.getBoolean(SessionCommands.EXTRA_SLEEP_END_OF_TRACK, false)
        _player.update { it.copy(sleepEndsAt = endsAt, sleepEndOfTrack = eot) }
    }

    // ---- Playback ----

    private fun mediaItem(q: QueueItem): MediaItem {
        // Podcast episodes are identified by their web address; a downloaded copy is played from the file.
        // The controller does not pass the plain uri to the service, so the file goes in the request metadata.
        val playFrom = c.podcasts.localUri(q.uri) ?: q.uri
        return MediaItem.Builder()
        .setMediaId(q.uri)
        .setUri(playFrom)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(playFrom)).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(q.title).build())
        .build()
    }

    fun playQueue(items: List<QueueItem>, index: Int, positionMs: Long? = null) {
        val ctrl = controller ?: run {
            waitingForController += { playQueue(items, index, positionMs) }
            return
        }
        if (items.isEmpty()) return
        val i = index.coerceIn(0, items.lastIndex)
        rememberCurrentPosition(ctrl)
        val start = positionMs ?: c.positions.get(items[i].uri)
        ctrl.setMediaItems(items.map(::mediaItem), i, start)
        ctrl.prepare()
        ctrl.play()
        c.positions.saveSession(LastSession(items, i))
    }

    /** Saves where the user is in the file that plays now, before something else replaces it. */
    private fun rememberCurrentPosition(ctrl: MediaController) {
        val item = ctrl.currentMediaItem ?: return
        if (ctrl.playerError != null || ctrl.playbackState == Player.STATE_IDLE) return
        c.positions.save(item.mediaId, ctrl.currentPosition, ctrl.duration.coerceAtLeast(0))
    }

    fun playFromFolder(entries: List<DocEntry>, start: DocEntry) {
        val files = entries.filter { !it.isFolder }
        val items = files.map { QueueItem(it.uri, AudioFiles.displayTitle(it.name)) }
        playQueue(items, files.indexOfFirst { it.uri == start.uri }.coerceAtLeast(0))
    }

    fun continueLast() {
        val s = c.positions.lastSession() ?: return
        playQueue(s.items, s.index)
    }

    fun openFile(uri: Uri) {
        val app = getApplication<Application>()
        runCatching { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val name = browser.queryName(uri) ?: uri.lastPathSegment.orEmpty()
        playQueue(listOf(QueueItem(uri.toString(), AudioFiles.displayTitle(name))), 0)
    }

    // ---- Queue ----

    /**
     * Puts [items] into the queue without interrupting what plays. With nothing loaded, the last
     * session is restored first (paused), so "Continue" and the queue stay the same thing.
     */
    fun addToQueue(items: List<QueueItem>, mode: QueueMode) {
        val ctrl = controller ?: return
        if (items.isEmpty()) return
        if (ctrl.mediaItemCount == 0) {
            val base = c.positions.lastSession() ?: LastSession(emptyList(), 0)
            val s = PlayQueue.apply(base, PlayQueue.add(base.items, base.index, items, mode))
            val cur = s.current ?: return
            ctrl.setMediaItems(s.items.map(::mediaItem), s.index, c.positions.get(cur.uri))
            ctrl.prepare()
            c.positions.saveSession(s)
            return
        }
        val now = _queue.value.takeIf { it.size == ctrl.mediaItemCount } ?: run { refreshQueue(); _queue.value }
        for (op in PlayQueue.add(now, ctrl.currentMediaItemIndex, items, mode)) {
            when (op) {
                is QueueOp.Remove -> ctrl.removeMediaItem(op.index)
                is QueueOp.Insert -> ctrl.addMediaItems(op.index, op.items.map(::mediaItem))
                is QueueOp.Move -> ctrl.moveMediaItem(op.from, op.to)
            }
        }
        saveQueue()
    }

    fun addFileToQueue(entry: DocEntry, mode: QueueMode) =
        addToQueue(listOf(QueueItem(entry.uri, AudioFiles.displayTitle(entry.name))), mode)

    fun addEpisodeToQueue(episode: Episode, mode: QueueMode) {
        c.podcasts.rememberArtwork(episode.audioUrl, episode.imageUrl)
        addToQueue(listOf(QueueItem(episode.audioUrl, episode.title)), mode)
    }

    fun moveQueueItem(from: Int, to: Int) {
        val ctrl = controller ?: return
        if (from == to || from !in 0 until ctrl.mediaItemCount || to !in 0 until ctrl.mediaItemCount) return
        ctrl.moveMediaItem(from, to)
        saveQueue()
    }

    fun removeQueueItem(index: Int) {
        val ctrl = controller ?: return
        if (index !in 0 until ctrl.mediaItemCount || index == ctrl.currentMediaItemIndex) return
        ctrl.removeMediaItem(index)
        saveQueue()
    }

    /** Removes everything after the file that plays now. */
    fun clearUpcoming() {
        val ctrl = controller ?: return
        val from = ctrl.currentMediaItemIndex + 1
        if (from >= ctrl.mediaItemCount) return
        ctrl.removeMediaItems(from, ctrl.mediaItemCount)
        saveQueue()
    }

    fun playQueueItem(index: Int) {
        val ctrl = controller ?: return
        if (index !in 0 until ctrl.mediaItemCount) return
        // The service seeks to the saved position of that file when it starts.
        ctrl.seekToDefaultPosition(index)
        if (ctrl.playbackState == Player.STATE_IDLE) ctrl.prepare()
        ctrl.play()
    }

    /** The queue survives restarts as the last session (the service also saves it while playing). */
    private fun saveQueue() {
        refreshQueue()
        val ctrl = controller ?: return
        c.positions.saveSession(LastSession(_queue.value, ctrl.currentMediaItemIndex).takeIf { it.items.isNotEmpty() })
    }

    fun togglePlay() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) ctrl.pause() else {
            if (ctrl.playbackState == Player.STATE_IDLE) ctrl.prepare()
            if (ctrl.playbackState == Player.STATE_ENDED) ctrl.seekTo(0)
            ctrl.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        val ctrl = controller ?: return
        ctrl.seekTo(SeekSteps.target(ctrl.currentPosition, deltaMs, ctrl.duration.coerceAtLeast(0)))
        refresh()
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0))
        refresh()
    }

    fun next() = controller?.seekToNextMediaItem()
    fun previous() = controller?.seekToPreviousMediaItem()

    fun setSpeed(speed: Float) {
        controller?.setPlaybackSpeed(PlaybackSpeeds.clamp(speed))
    }

    /** See [SessionCommands.ARG_MINUTES]. */
    fun setSleep(minutes: Int) {
        controller?.sendCustomCommand(SessionCommands.sleep, SessionCommands.sleepArgs(minutes))
    }

    // ---- Bookmarks ----

    fun addBookmark(title: String, note: String, positionMs: Long) {
        val s = _player.value
        val id = s.mediaId ?: return
        c.bookmarks.add(id, s.title, positionMs, title, note)
    }

    fun updateBookmark(id: String, title: String, note: String) = c.bookmarks.update(id, title, note)
    fun deleteBookmark(id: String) = c.bookmarks.delete(id)

    fun openBookmark(b: Bookmark) {
        val ctrl = controller ?: return
        if (ctrl.currentMediaItem?.mediaId == b.mediaUri) {
            ctrl.seekTo(b.positionMs)
            ctrl.play()
            return
        }
        val session = c.positions.lastSession()
        val idx = session?.items?.indexOfFirst { it.uri == b.mediaUri } ?: -1
        if (session != null && idx >= 0) playQueue(session.items, idx, b.positionMs)
        else playQueue(listOf(QueueItem(b.mediaUri, b.mediaTitle)), 0, b.positionMs)
    }

    // ---- Library ----

    fun addFolder(treeUri: Uri) {
        val app = getApplication<Application>()
        runCatching { app.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val name = runCatching { browser.folderName(treeUri) }.getOrDefault(treeUri.lastPathSegment.orEmpty())
        c.library.add(LibraryFolder(treeUri.toString(), name))
        openFolder(LibraryFolder(treeUri.toString(), name))
    }

    fun removeFolder(folder: LibraryFolder) {
        val app = getApplication<Application>()
        runCatching {
            app.contentResolver.releasePersistableUriPermission(Uri.parse(folder.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        c.library.remove(folder.uri)
    }

    fun openFolder(folder: LibraryFolder) {
        val tree = Uri.parse(folder.uri)
        val rootId = runCatching { browser.rootDocumentId(tree) }.getOrNull() ?: return
        navigate(listOf(PathEntry(folder.uri, rootId, folder.name)))
    }

    fun openSubfolder(entry: DocEntry) {
        val current = _library.value.path.lastOrNull() ?: return
        navigate(_library.value.path + PathEntry(current.treeUri, entry.documentId, entry.name))
    }

    /** Returns false when already at the library root. */
    fun navigateUp(): Boolean {
        val path = _library.value.path
        if (path.isEmpty()) return false
        navigate(path.dropLast(1))
        return true
    }

    private fun navigate(path: List<PathEntry>) {
        _library.update { it.copy(path = path, entries = emptyList(), loading = path.isNotEmpty(), error = false) }
        val target = path.lastOrNull() ?: return
        viewModelScope.launch {
            val entries = browser.list(Uri.parse(target.treeUri), target.documentId)
            if (_library.value.path == path) _library.update { it.copy(entries = entries.orEmpty(), loading = false, error = entries == null) }
        }
    }

    // ---- Podcasts ----

    fun setPodcastSection(section: PodcastSection) {
        _podcasts.update { it.copy(section = section) }
        // The check runs when the app opens; coming back after a while repeats it (one request per subscription, no background work).
        if (section == PodcastSection.NEW && System.currentTimeMillis() - _podcasts.value.checkedAt > RECHECK_MS) refreshUpdates()
    }

    /** Looks for episodes published after the last seen one in every subscription. Network only while this runs. */
    fun refreshUpdates() {
        val subs = c.podcasts.subscriptions.value.filter { it.feedUrl != null }
        if (subs.isEmpty()) {
            _podcasts.update { it.copy(newItems = emptyList(), checking = false) }
            return
        }
        updatesJob?.cancel()
        _podcasts.update { it.copy(checking = true) }
        updatesJob = viewModelScope.launch {
            val limit = Semaphore(4)
            val seen = c.podcasts.seen.value
            val found = subs.map { podcast ->
                async {
                    limit.withPermit {
                        val feedUrl = podcast.feedUrl!!
                        val feed = runCatching { podcastClient.feed(feedUrl) }.getOrNull()?.withArtwork(podcast.artworkUrl)
                        feed?.let {
                            c.podcasts.setSubscriptionArtwork(feedUrl, it.imageUrl)
                            val last = seen[feedUrl]
                            if (last == null) {
                                // Subscribed before updates existed: start counting from now, do not flood with the whole archive.
                                c.podcasts.markSeen(feedUrl, PodcastUpdates.newest(it.episodes))
                                podcast to emptyList()
                            } else podcast to PodcastUpdates.newer(it.episodes, last)
                        }
                    }
                }
            }.awaitAll().filterNotNull()
            val stillSubscribed = c.podcasts.subscriptions.value.mapNotNull { it.feedUrl }.toSet()
            val items = PodcastUpdates.merge(found.filter { it.first.feedUrl in stillSubscribed })
            _podcasts.update { it.copy(newItems = items, checking = false, checkedAt = System.currentTimeMillis()) }
        }
    }

    /** "Mark all as seen" in the New episodes section. */
    fun markAllSeen() {
        _podcasts.value.newItems.groupBy { it.podcast.feedUrl }.forEach { (feed, items) ->
            if (feed != null) c.podcasts.markSeen(feed, PodcastUpdates.newest(items.map { it.episode }))
        }
        _podcasts.update { it.copy(newItems = emptyList()) }
    }

    fun setPodcastCountry(code: String) {
        _podcasts.update { it.copy(country = code) }
        loadTop()
    }

    fun setPodcastGenre(genreId: Int?) {
        _podcasts.update { it.copy(genreId = genreId) }
        loadTop()
    }

    fun setPodcastQuery(text: String) = _podcasts.update { it.copy(query = text) }

    fun loadTop() {
        val s = _podcasts.value
        listJob?.cancel()
        _podcasts.update { it.copy(searched = null, list = PodcastListState(loading = true)) }
        listJob = viewModelScope.launch {
            val result = runCatching { podcastClient.chart(s.country, s.genreId) }
            _podcasts.update {
                it.copy(list = result.fold({ items -> PodcastListState(items) }, { PodcastListState(error = true) }))
            }
        }
    }

    fun searchPodcasts() {
        val s = _podcasts.value
        val term = s.query.trim()
        if (term.isEmpty()) return
        listJob?.cancel()
        _podcasts.update { it.copy(searched = term, list = PodcastListState(loading = true)) }
        listJob = viewModelScope.launch {
            val result = runCatching { podcastClient.search(term, s.country) }
            _podcasts.update {
                if (it.searched != term) it
                else it.copy(list = result.fold({ items -> PodcastListState(items) }, { PodcastListState(error = true) }))
            }
        }
    }

    fun closeSearch() {
        listJob?.cancel()
        _podcasts.update { it.copy(searched = null, query = "", list = PodcastListState()) }
        if (_podcasts.value.section == PodcastSection.TOP) loadTop()
    }

    fun retryPodcasts() {
        if (_podcasts.value.searched != null) searchPodcasts() else loadTop()
    }

    fun openPodcast(podcast: Podcast) {
        detailJob?.cancel()
        _podcasts.update { it.copy(detail = PodcastDetailState(podcast)) }
        detailJob = viewModelScope.launch {
            val result = runCatching {
                val full = podcastClient.withFeed(podcast, _podcasts.value.country)
                val feed = podcastClient.feed(full.feedUrl!!).withArtwork(full.artworkUrl)
                full.copy(artworkUrl = full.artworkUrl.ifBlank { feed.imageUrl }) to feed
            }
            _podcasts.update { st ->
                val d = st.detail ?: return@update st
                if (d.podcast.id != podcast.id || d.podcast.title != podcast.title) return@update st
                result.fold(
                    { (full, feed) ->
                        val feedUrl = full.feedUrl
                        if (feedUrl != null) c.podcasts.setSubscriptionArtwork(feedUrl, full.artworkUrl)
                        val subscribed = feedUrl != null && c.podcasts.isSubscribed(feedUrl)
                        val since = if (subscribed) c.podcasts.seen.value[feedUrl] ?: Long.MAX_VALUE else Long.MAX_VALUE
                        // Opening a subscribed podcast means its new episodes have been seen.
                        if (subscribed) c.podcasts.markSeen(feedUrl!!, PodcastUpdates.newest(feed.episodes))
                        st.copy(
                            detail = d.copy(
                                podcast = full.copy(author = full.author.ifBlank { feed.author }),
                                episodes = feed.episodes,
                                loading = false,
                                newSince = since,
                            ),
                            newItems = if (subscribed) st.newItems.filterNot { it.podcast.feedUrl == feedUrl } else st.newItems,
                        )
                    },
                    { st.copy(detail = d.copy(loading = false, error = true)) },
                )
            }
        }
    }

    fun closePodcast() {
        detailJob?.cancel()
        _podcasts.update { it.copy(detail = null) }
    }

    /** Back inside the podcasts tab; false when already at its top. */
    fun podcastsBack(): Boolean {
        val s = _podcasts.value
        when {
            s.detail != null -> closePodcast()
            s.searched != null -> closeSearch()
            else -> return false
        }
        return true
    }

    fun toggleSubscription(podcast: Podcast) {
        val feed = podcast.feedUrl ?: return
        if (c.podcasts.isSubscribed(feed)) {
            c.podcasts.unsubscribe(feed)
            _podcasts.update { st -> st.copy(newItems = st.newItems.filterNot { it.podcast.feedUrl == feed }) }
        } else {
            c.podcasts.subscribe(podcast, System.currentTimeMillis())
        }
    }

    fun playEpisode(episode: Episode, podcastTitle: String = "") {
        // The podcast name and length are known here, not in the player: note them for "Recent".
        c.history.started(episode.audioUrl, episode.title, podcastTitle, episode.durationMs)
        c.podcasts.rememberArtwork(episode.audioUrl, episode.imageUrl)
        playQueue(listOf(QueueItem(episode.audioUrl, episode.title)), 0)
    }

    // ---- Recent / listened ----

    /** Continues an item from "Recent". A finished one starts over. Inside the last queue it keeps that queue. */
    fun openRecent(entry: HistoryEntry) {
        val ctrl = controller ?: return
        if (entry.finished) c.positions.clear(entry.uri)
        if (ctrl.currentMediaItem?.mediaId == entry.uri) {
            if (entry.finished) ctrl.seekTo(0)
            if (ctrl.playbackState == Player.STATE_IDLE) ctrl.prepare()
            ctrl.play()
            return
        }
        val session = c.positions.lastSession()
        val idx = session?.items?.indexOfFirst { it.uri == entry.uri } ?: -1
        if (session != null && idx >= 0) playQueue(session.items, idx)
        else playQueue(listOf(QueueItem(entry.uri, entry.title)), 0)
    }

    /** Long press: mark as listened or not. Either way the file starts from the beginning next time. */
    fun setFinished(uri: String, title: String, finished: Boolean) {
        c.history.setFinished(uri, title, finished)
        if (controller?.currentMediaItem?.mediaId != uri) c.positions.clear(uri)
    }

    fun removeRecent(uri: String) = c.history.remove(uri)

    fun downloadEpisode(episode: Episode) {
        val url = episode.audioUrl
        if (c.podcasts.localUri(url) != null || url in c.podcasts.pending.value) return
        val id = runCatching { downloader.enqueue(url, episode.title) }.getOrNull() ?: return
        c.podcasts.addPending(url, id)
        pollDownloads()
    }

    /** Cancels a running download or deletes a finished one. */
    fun removeEpisodeDownload(episode: Episode) {
        val url = episode.audioUrl
        c.podcasts.pending.value[url]?.let {
            downloader.cancel(it)
            c.podcasts.finishDownload(url, null)
        }
        c.podcasts.localUri(url)?.let {
            downloader.delete(it)
            c.podcasts.removeDownload(url)
        }
    }

    /** Checks running downloads every 1.5 s, only while there are any. */
    private fun pollDownloads() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (c.podcasts.pending.value.isNotEmpty()) {
                val percent = HashMap<String, Int>()
                for ((url, id) in c.podcasts.pending.value) {
                    val q = downloader.query(id)
                    when {
                        q == null || q.status == DownloadManager.STATUS_FAILED -> c.podcasts.finishDownload(url, null)
                        q.status == DownloadManager.STATUS_SUCCESSFUL -> c.podcasts.finishDownload(url, q.localUri)
                        else -> percent[url] = q.percent
                    }
                }
                downloadPercent.value = percent
                delay(1_500)
            }
            downloadPercent.value = emptyMap()
        }
    }

    // ---- Settings ----

    fun setTheme(mode: ThemeMode) {
        c.settings.update { it.copy(theme = mode) }
        applyNightMode(mode)
    }

    fun setLanguage(lang: AppLanguage) {
        c.settings.update { it.copy(language = lang) }
        val locales = if (lang == AppLanguage.SYSTEM) LocaleListCompat.getEmptyLocaleList()
        else LocaleListCompat.forLanguageTags(lang.tag)
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun setAutoUpdate(enabled: Boolean) = c.settings.update { it.copy(autoUpdateCheck = enabled) }
    fun setNavStyle(style: com.sanddogfx.sdsound.core.NavStyle) = c.settings.update { it.copy(navStyle = style) }
    fun setLcdShadow(on: Boolean) = c.settings.update { it.copy(lcdShadow = on) }
    fun setLcdStrength(percent: Int) = c.settings.update { it.copy(lcdStrength = percent) }
    fun setLcdOffset(dp: Int) = c.settings.update { it.copy(lcdOffset = dp) }
    fun setLcdAngle(degrees: Int) = c.settings.update { it.copy(lcdAngle = degrees) }

    // ---- Backlight ----

    fun setNight(night: Boolean) {
        val mode = if (night) ThemeMode.DARK else ThemeMode.LIGHT
        if (settings.value.theme != mode) setTheme(mode)
    }

    fun setHue(hue: Int) = c.settings.update { it.copy(hue = hue.coerceIn(0, 360)) }
    fun setSaturation(value: Int) = c.settings.update { it.copy(saturation = value.coerceIn(0, 100)) }
    fun setBrightness(value: Int) = c.settings.update { it.copy(brightness = value.coerceIn(-1, 100)) }
    fun setInkTint(value: Int) = c.settings.update { it.copy(inkTint = value.coerceIn(0, 100)) }

    /** Saves the current look as a preset; [night] is the mode on screen now. */
    fun savePreset(night: Boolean) = c.settings.update { s ->
        val preset = InkPreset(night, s.hue, s.saturation, s.brightness, s.inkTint)
        if (preset in s.inkPresets) s else s.copy(inkPresets = s.inkPresets + preset)
    }

    fun applyPreset(preset: InkPreset) {
        c.settings.update { it.copy(hue = preset.hue, saturation = preset.saturation, brightness = preset.brightness, inkTint = preset.inkTint) }
        setNight(preset.night)
    }

    fun deletePreset(preset: InkPreset) = c.settings.update { it.copy(inkPresets = it.inkPresets - preset) }

    // ---- Updates ----

    fun checkForUpdate(auto: Boolean = false) {
        if (_update.value is UpdateState.Checking || _update.value is UpdateState.Downloading) return
        _update.value = UpdateState.Checking
        viewModelScope.launch {
            val result = runCatching { updater.check(BuildConfig.VERSION_NAME) }
            c.settings.update { it.copy(lastUpdateCheck = System.currentTimeMillis()) }
            _update.value = result.fold(
                onSuccess = { info -> if (info != null) UpdateState.Available(info) else if (auto) UpdateState.Idle else UpdateState.UpToDate },
                onFailure = { if (auto) UpdateState.Idle else UpdateState.Error },
            )
        }
    }

    fun downloadUpdate(info: UpdateInfo) {
        if (!updater.canInstall()) {
            _update.value = UpdateState.NeedsPermission(info)
            updater.openInstallPermissionSettings()
            return
        }
        _update.value = UpdateState.Downloading(info, 0)
        viewModelScope.launch {
            runCatching { updater.download(info) { p -> _update.value = UpdateState.Downloading(info, p) } }
                .onSuccess { file ->
                    _update.value = UpdateState.Available(info)
                    updater.install(file)
                }
                .onFailure { _update.value = UpdateState.Error }
        }
    }

    fun dismissUpdate() {
        _update.value = UpdateState.Idle
    }

    companion object {
        private const val RECHECK_MS = 30 * 60 * 1000L
        fun applyNightMode(mode: ThemeMode) {
            AppCompatDelegate.setDefaultNightMode(
                when (mode) {
                    ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                },
            )
        }
    }
}
