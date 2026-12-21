package com.sanddogfx.sdsound

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanddogfx.sdsound.core.Bookmark
import com.sanddogfx.sdsound.core.QueueItem
import com.sanddogfx.sdsound.core.QueueMode
import com.sanddogfx.sdsound.core.ThemeMode
import com.sanddogfx.sdsound.core.TimeFormat
import com.sanddogfx.sdsound.ui.AppScaffold
import com.sanddogfx.sdsound.ui.BacklightActions
import com.sanddogfx.sdsound.ui.BacklightDialog
import com.sanddogfx.sdsound.ui.BookmarkDialog
import com.sanddogfx.sdsound.ui.BookmarksScreen
import com.sanddogfx.sdsound.ui.LibraryScreen
import com.sanddogfx.sdsound.ui.PlayerScreen
import com.sanddogfx.sdsound.ui.PodcastActions
import com.sanddogfx.sdsound.ui.PodcastsScreen
import com.sanddogfx.sdsound.ui.QueueScreen
import com.sanddogfx.sdsound.ui.SdTheme
import androidx.compose.ui.graphics.toArgb
import com.sanddogfx.sdsound.ui.palette
import com.sanddogfx.sdsound.ui.applySystemBars
import com.sanddogfx.sdsound.ui.lightSystemBars
import com.sanddogfx.sdsound.ui.SettingsScreen
import com.sanddogfx.sdsound.ui.SleepDialog
import com.sanddogfx.sdsound.ui.SpeedDialog
import com.sanddogfx.sdsound.ui.Tab
import com.sanddogfx.sdsound.ui.UpdateDialog
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast

class MainActivity : AppCompatActivity() {
    private val vm: MainViewModel by viewModels()

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.addFolder(uri)
    }
    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.openFile(uri)
    }

    private var openPlayerRequest by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // See-through system bars; their icons follow Day/Night in SystemBarsInk below.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SdTheme(
                dark, settings.hue, settings.saturation, settings.brightness,
                inkTint = settings.inkTint,
                shadow = if (settings.lcdShadow) settings.lcdStrength else 0,
                shadowOffset = settings.lcdOffset,
                shadowAngle = settings.lcdAngle,
                press = settings.lcdPress,
            ) {
                // Bar icons dark or light, whichever reads better on the current paper.
                val lightBars = lightSystemBars(palette.paper.toArgb())
                SideEffect { applySystemBars(window, window.decorView, lightBars) }
                AppContent(
                    vm = vm,
                    dark = dark,
                    onPickFolder = { pickFolder.launch(null) },
                    onPickFile = { pickFile.launch(arrayOf("audio/*")) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val uri: Uri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return
        // The controller may still be connecting; retry briefly.
        window.decorView.postDelayed({ vm.openFile(uri) }, 600)
        openPlayerRequest = true
    }

    @Composable
    private fun AppContent(vm: MainViewModel, dark: Boolean, onPickFolder: () -> Unit, onPickFile: () -> Unit) {
        val player by vm.player.collectAsStateWithLifecycle()
        val library by vm.library.collectAsStateWithLifecycle()
        val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
        val settings by vm.settings.collectAsStateWithLifecycle()
        val update by vm.update.collectAsStateWithLifecycle()
        val cover by vm.cover.collectAsStateWithLifecycle()
        val podcasts by vm.podcasts.collectAsStateWithLifecycle()
        val subscriptions by vm.subscriptions.collectAsStateWithLifecycle()
        val downloads by vm.downloads.collectAsStateWithLifecycle()
        val queue by vm.queue.collectAsStateWithLifecycle()
        val history by vm.history.collectAsStateWithLifecycle()

        var tab by rememberSaveable { mutableStateOf(Tab.LIBRARY) }
        var showSpeed by rememberSaveable { mutableStateOf(false) }
        var showSleep by rememberSaveable { mutableStateOf(false) }
        var newBookmarkAt by rememberSaveable { mutableStateOf<Long?>(null) }
        var editing by rememberSaveable { mutableStateOf<String?>(null) }
        var updateDialogDismissed by rememberSaveable { mutableStateOf(false) }
        var showBacklight by rememberSaveable { mutableStateOf(false) }
        var showQueue by rememberSaveable { mutableStateOf(false) }
        val context = LocalContext.current
        val queued: (QueueMode) -> Unit = { mode ->
            val text = if (mode == QueueMode.NEXT) R.string.queued_next else R.string.queued_end
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }

        if (openPlayerRequest) {
            tab = Tab.PLAYER
            openPlayerRequest = false
        }

        BackHandler(enabled = tab == Tab.LIBRARY && library.path.isNotEmpty()) { vm.navigateUp() }
        BackHandler(enabled = tab != Tab.LIBRARY) { tab = Tab.LIBRARY }
        BackHandler(enabled = tab == Tab.PODCASTS && podcasts.canGoBack) { vm.podcastsBack() }
        BackHandler(enabled = tab == Tab.PLAYER && showQueue) { showQueue = false }
        if (showQueue && !player.hasMedia) showQueue = false

        val now = System.currentTimeMillis()
        val openBookmark: (Bookmark) -> Unit = { vm.openBookmark(it); tab = Tab.PLAYER }

        AppScaffold(
            tab = tab,
            player = player,
            onTab = { showQueue = false; tab = it },
            onTogglePlay = vm::togglePlay,
            onBacklight = { showBacklight = true },
            onToggleNight = { vm.setNight(!dark) },
            podcastsBadge = podcasts.newItems.isNotEmpty(),
            navStyle = settings.navStyle,
        ) {
            when (tab) {
                Tab.LIBRARY -> LibraryScreen(
                    state = library,
                    currentMediaId = player.mediaId,
                    onAddFolder = onPickFolder,
                    onOpenFile = onPickFile,
                    onOpenFolder = vm::openFolder,
                    onRemoveFolder = vm::removeFolder,
                    onOpenEntry = { e ->
                        if (e.isFolder) vm.openSubfolder(e) else {
                            vm.playFromFolder(library.entries, e)
                            tab = Tab.PLAYER
                        }
                    },
                    onUp = { vm.navigateUp() },
                    onContinue = { vm.continueLast(); tab = Tab.PLAYER },
                    onQueueFile = { e, mode -> vm.addFileToQueue(e, mode); queued(mode) },
                    history = history,
                    onOpenRecent = { vm.openRecent(it); tab = Tab.PLAYER },
                    onQueueRecent = { r, mode -> vm.addToQueue(listOf(QueueItem(r.uri, r.title)), mode); queued(mode) },
                    onRemoveRecent = vm::removeRecent,
                    onSetFinished = vm::setFinished,
                )
                Tab.PODCASTS -> PodcastsScreen(
                    state = podcasts,
                    subscriptions = subscriptions,
                    downloads = downloads,
                    currentMediaId = player.mediaId,
                    actions = PodcastActions(
                        onSection = vm::setPodcastSection,
                        onRefreshNew = vm::refreshUpdates,
                        onMarkAllSeen = vm::markAllSeen,
                        onCountry = vm::setPodcastCountry,
                        onGenre = vm::setPodcastGenre,
                        onQuery = vm::setPodcastQuery,
                        onSearch = vm::searchPodcasts,
                        onCloseSearch = vm::closeSearch,
                        onLoadTop = vm::loadTop,
                        onRetry = vm::retryPodcasts,
                        onOpenPodcast = vm::openPodcast,
                        onBack = { vm.podcastsBack() },
                        onToggleSubscribe = vm::toggleSubscription,
                        onPlay = { ep, podcast -> vm.playEpisode(ep, podcast); tab = Tab.PLAYER },
                        onDownload = vm::downloadEpisode,
                        onRemoveDownload = vm::removeEpisodeDownload,
                        onQueue = { ep, mode -> vm.addEpisodeToQueue(ep, mode); queued(mode) },
                        onSetFinished = { ep, done -> vm.setFinished(ep.audioUrl, ep.title, done) },
                    ),
                    history = history,
                )
                Tab.PLAYER -> if (showQueue) QueueScreen(
                    items = queue,
                    currentIndex = player.index,
                    onBack = { showQueue = false },
                    onPlay = vm::playQueueItem,
                    onMove = vm::moveQueueItem,
                    onRemove = vm::removeQueueItem,
                    onClearUpcoming = vm::clearUpcoming,
                ) else PlayerScreen(
                    state = player,
                    bookmarks = bookmarks.filter { it.mediaUri == player.mediaId }.sortedBy { it.positionMs },
                    now = now,
                    cover = cover,
                    onTogglePlay = vm::togglePlay,
                    onSeekBy = vm::seekBy,
                    onSeekTo = vm::seekTo,
                    onPrevious = { vm.previous() },
                    onNext = { vm.next() },
                    onSpeedClick = { showSpeed = true },
                    onSleepClick = { showSleep = true },
                    onAddBookmark = { newBookmarkAt = player.positionMs },
                    onOpenBookmark = openBookmark,
                    onEditBookmark = { editing = it.id },
                    onOpenQueue = { showQueue = true },
                )
                Tab.BOOKMARKS -> BookmarksScreen(bookmarks, onOpen = openBookmark, onEdit = { editing = it.id })
                Tab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    update = update,
                    versionName = BuildConfig.VERSION_NAME,
                    onTheme = vm::setTheme,
                    onLanguage = vm::setLanguage,
                    onAutoUpdate = vm::setAutoUpdate,
                    onBacklight = { showBacklight = true },
                    onNavStyle = vm::setNavStyle,
                    onLcdShadow = vm::setLcdShadow,
                    onLcdStrength = vm::setLcdStrength,
                    onLcdOffset = vm::setLcdOffset,
                    onLcdAngle = vm::setLcdAngle,
                    onLcdPress = vm::setLcdPress,
                    onCheckUpdate = { updateDialogDismissed = true; vm.checkForUpdate() },
                    onDownload = {
                        when (val u = update) {
                            is UpdateState.Available -> vm.downloadUpdate(u.info)
                            is UpdateState.NeedsPermission -> vm.downloadUpdate(u.info)
                            else -> Unit
                        }
                    },
                )
            }
        }

        if (showBacklight) {
            BacklightDialog(
                night = dark,
                settings = settings,
                actions = BacklightActions(
                    onNight = vm::setNight,
                    onHue = vm::setHue,
                    onSaturation = vm::setSaturation,
                    onBrightness = vm::setBrightness,
                    onInkTint = vm::setInkTint,
                    onSavePreset = { vm.savePreset(dark) },
                    onApplyPreset = vm::applyPreset,
                    onDeletePreset = vm::deletePreset,
                ),
            ) { showBacklight = false }
        }

        if (showSpeed) SpeedDialog(player.speed, vm::setSpeed) { showSpeed = false }
        if (showSleep) SleepDialog(player.sleepEndsAt, player.sleepEndOfTrack, now, vm::setSleep) { showSleep = false }

        newBookmarkAt?.let { pos ->
            val defaultTitle = stringResource(R.string.bookmark_default_title, TimeFormat.format(pos))
            BookmarkDialog(
                editing = false,
                initialTitle = defaultTitle,
                initialNote = "",
                positionMs = pos,
                onSave = { t, n -> vm.addBookmark(t, n, pos) },
                onDelete = {},
                onDismiss = { newBookmarkAt = null },
            )
        }
        editing?.let { id ->
            val b = bookmarks.firstOrNull { it.id == id }
            if (b == null) editing = null else BookmarkDialog(
                editing = true,
                initialTitle = b.title,
                initialNote = b.note,
                positionMs = b.positionMs,
                onSave = { t, n -> vm.updateBookmark(b.id, t, n) },
                onDelete = { vm.deleteBookmark(b.id) },
                onDismiss = { editing = null },
            )
        }

        if (!updateDialogDismissed && tab != Tab.SETTINGS) {
            when (val u = update) {
                is UpdateState.Available -> UpdateDialog(u.info, null, { vm.downloadUpdate(u.info) }) { updateDialogDismissed = true }
                is UpdateState.Downloading -> UpdateDialog(u.info, u.percent, {}) { updateDialogDismissed = true }
                else -> Unit
            }
        }
    }
}
