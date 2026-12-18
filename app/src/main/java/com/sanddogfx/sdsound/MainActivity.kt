package com.sanddogfx.sdsound

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanddogfx.sdsound.core.Bookmark
import com.sanddogfx.sdsound.core.ThemeMode
import com.sanddogfx.sdsound.core.TimeFormat
import com.sanddogfx.sdsound.ui.AppScaffold
import com.sanddogfx.sdsound.ui.BacklightActions
import com.sanddogfx.sdsound.ui.BacklightDialog
import com.sanddogfx.sdsound.ui.BookmarkDialog
import com.sanddogfx.sdsound.ui.BookmarksScreen
import com.sanddogfx.sdsound.ui.LibraryScreen
import com.sanddogfx.sdsound.ui.PlayerScreen
import com.sanddogfx.sdsound.ui.SdTheme
import com.sanddogfx.sdsound.ui.SettingsScreen
import com.sanddogfx.sdsound.ui.SleepDialog
import com.sanddogfx.sdsound.ui.SpeedDialog
import com.sanddogfx.sdsound.ui.Tab
import com.sanddogfx.sdsound.ui.UpdateDialog
import androidx.compose.ui.res.stringResource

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
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Brightness of this app's window only; -1 keeps the system brightness.
            LaunchedEffect(settings.brightness) {
                val attrs = window.attributes
                attrs.screenBrightness = if (settings.brightness < 0) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                else settings.brightness / 100f
                window.attributes = attrs
            }
            SdTheme(dark, settings.hue, settings.saturation) {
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

        var tab by rememberSaveable { mutableStateOf(Tab.LIBRARY) }
        var showSpeed by rememberSaveable { mutableStateOf(false) }
        var showSleep by rememberSaveable { mutableStateOf(false) }
        var newBookmarkAt by rememberSaveable { mutableStateOf<Long?>(null) }
        var editing by rememberSaveable { mutableStateOf<String?>(null) }
        var updateDialogDismissed by rememberSaveable { mutableStateOf(false) }
        var showBacklight by rememberSaveable { mutableStateOf(false) }

        if (openPlayerRequest) {
            tab = Tab.PLAYER
            openPlayerRequest = false
        }

        BackHandler(enabled = tab == Tab.LIBRARY && library.path.isNotEmpty()) { vm.navigateUp() }
        BackHandler(enabled = tab != Tab.LIBRARY) { tab = Tab.LIBRARY }

        val now = System.currentTimeMillis()
        val openBookmark: (Bookmark) -> Unit = { vm.openBookmark(it); tab = Tab.PLAYER }

        AppScaffold(
            tab = tab,
            player = player,
            onTab = { tab = it },
            onTogglePlay = vm::togglePlay,
            onBacklight = { showBacklight = true },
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
                )
                Tab.PLAYER -> PlayerScreen(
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
