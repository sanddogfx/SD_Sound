package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanddogfx.sdsound.LibraryUiState
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.AudioFiles
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import com.sanddogfx.sdsound.core.HistoryEntry
import com.sanddogfx.sdsound.core.ListenState
import com.sanddogfx.sdsound.core.LibraryFolder
import com.sanddogfx.sdsound.core.QueueMode
import com.sanddogfx.sdsound.library.DocEntry

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    currentMediaId: String?,
    onAddFolder: () -> Unit = {},
    onOpenFile: () -> Unit = {},
    onOpenFolder: (LibraryFolder) -> Unit = {},
    onRemoveFolder: (LibraryFolder) -> Unit = {},
    onOpenEntry: (DocEntry) -> Unit = {},
    onUp: () -> Unit = {},
    onContinue: () -> Unit = {},
    /** Long press on a file: play it next or add it to the end of the queue. */
    onQueueFile: (DocEntry, QueueMode) -> Unit = { _, _ -> },
    /** Listening history by uri: "Recent" on top, marks on files. */
    history: Map<String, HistoryEntry> = emptyMap(),
    onOpenRecent: (HistoryEntry) -> Unit = {},
    onQueueRecent: (HistoryEntry, QueueMode) -> Unit = { _, _ -> },
    onRemoveRecent: (String) -> Unit = {},
    /** Long press: mark a file as listened or not (uri, title, listened). */
    onSetFinished: (String, String, Boolean) -> Unit = { _, _, _ -> },
    /** Start with the whole Recent list open (screenshots). */
    recentExpanded: Boolean = false,
) {
    val p = palette
    var showAllRecent by rememberSaveable { mutableStateOf(recentExpanded) }
    Column(Modifier.fillMaxSize()) {
        val inFolder = state.path.isNotEmpty()
        Row(
            Modifier.fillMaxWidth().padding(start = if (inFolder) 8.dp else 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (inFolder) {
                IconButton(onClick = onUp) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = p.ink)
                }
                Text(
                    state.path.last().name,
                    Modifier.weight(1f),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                InkScreenTitle(stringResource(R.string.tab_library), Modifier.weight(1f))
                IconButton(onClick = onOpenFile) {
                    Icon(Icons.Outlined.FileOpen, stringResource(R.string.open_file), tint = p.ink)
                }
                IconButton(onClick = onAddFolder) {
                    Icon(Icons.Outlined.CreateNewFolder, stringResource(R.string.add_folder), tint = p.ink)
                }
            }
        }
        when {
            inFolder && state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = p.ink, trackColor = p.paper)
            }
            inFolder && state.error -> EmptyState(
                Icons.Outlined.FolderOff, stringResource(R.string.folder_unavailable), stringResource(R.string.folder_unavailable_hint),
            )
            inFolder && state.entries.isEmpty() -> EmptyState(
                Icons.Outlined.Folder, stringResource(R.string.folder_empty), "",
            )
            inFolder -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(state.entries, key = { it.uri }) { e ->
                    val playing = e.uri == currentMediaId
                    val title = if (e.isFolder) e.name else AudioFiles.displayTitle(e.name)
                    val listen = if (e.isFolder) null else history[e.uri]
                    LibraryRow(
                        icon = {
                            Icon(
                                when {
                                    e.isFolder -> Icons.Outlined.Folder
                                    playing -> Icons.Outlined.PlayCircle
                                    else -> Icons.Outlined.AudioFile
                                },
                                null,
                                tint = p.ink,
                            )
                        },
                        title = title,
                        bold = playing || e.isFolder,
                        onClick = { onOpenEntry(e) },
                        onQueue = if (e.isFolder) null else { mode -> onQueueFile(e, mode) },
                        listen = listen,
                        finished = if (e.isFolder) null else listen?.finished == true,
                        onFinished = { onSetFinished(e.uri, title, it) },
                    )
                }
            }
            state.folders.isEmpty() && state.lastSession == null && history.isEmpty() -> EmptyState(
                Icons.Outlined.LibraryMusic,
                stringResource(R.string.library_empty_title),
                stringResource(R.string.library_empty_text),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    InkButton(onClick = onAddFolder, strong = true) {
                        Icon(Icons.Outlined.CreateNewFolder, null, tint = p.ink)
                        Text(stringResource(R.string.add_folder), color = p.ink, fontWeight = FontWeight.SemiBold)
                    }
                    InkButton(onClick = onOpenFile) {
                        Icon(Icons.Outlined.FileOpen, null, tint = p.ink)
                        Text(stringResource(R.string.open_file), color = p.ink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                val recent = history.values.sortedByDescending { it.updatedAt }
                val last = state.lastSession?.current
                // "Recent" does the same job; the big card stays only until something lands there.
                if (last != null && currentMediaId == null && recent.isEmpty()) {
                    item {
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                                .clip(shape)
                                .border(2.5.dp, p.ink, shape)
                                .clickable(onClick = onContinue)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, Modifier.size(32.dp), tint = p.ink)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    stringResource(R.string.continue_listening).uppercase(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp,
                                    color = p.ink,
                                )
                                Text(
                                    last.title,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (recent.isNotEmpty()) {
                    item(key = "recent_label") { GroupLabel(stringResource(R.string.recent_title)) }
                    val shown = if (showAllRecent) recent.take(RECENT_MAX) else recent.take(RECENT_SHORT)
                    items(shown, key = { "recent:" + it.uri }) { r ->
                        val playing = r.uri == currentMediaId
                        LibraryRow(
                            icon = {
                                Icon(
                                    when {
                                        playing -> Icons.Outlined.PlayCircle
                                        r.isPodcast -> Icons.Outlined.Podcasts
                                        else -> Icons.Outlined.AudioFile
                                    },
                                    null,
                                    tint = p.ink,
                                )
                            },
                            title = r.title,
                            subtitle = r.subtitle.ifBlank { null },
                            bold = true,
                            onClick = { onOpenRecent(r) },
                            onQueue = { mode -> onQueueRecent(r, mode) },
                            listen = r,
                            finished = r.finished,
                            onFinished = { onSetFinished(r.uri, r.title, it) },
                            onRemoveRecent = { onRemoveRecent(r.uri) },
                        )
                    }
                    if (recent.size > RECENT_SHORT) item(key = "recent_more") {
                        Text(
                            if (showAllRecent) stringResource(R.string.recent_less)
                            else stringResource(R.string.recent_more, minOf(recent.size, RECENT_MAX)),
                            Modifier.fillMaxWidth()
                                .clickable(role = Role.Button) { showAllRecent = !showAllRecent }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.ink,
                            textDecoration = TextDecoration.Underline,
                        )
                    }
                    if (state.folders.isNotEmpty()) item(key = "folders_label") { GroupLabel(stringResource(R.string.folders_title)) }
                }
                items(state.folders, key = { it.uri }) { f ->
                    LibraryRow(
                        icon = { Icon(Icons.Outlined.Folder, null, tint = p.ink) },
                        title = f.name,
                        bold = true,
                        onClick = { onOpenFolder(f) },
                        trailing = {
                            IconButton(onClick = { onRemoveFolder(f) }) {
                                Icon(Icons.Outlined.Delete, stringResource(R.string.remove_folder), tint = p.ink)
                            }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryRow(
    icon: @Composable () -> Unit,
    title: String,
    bold: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {},
    /** When set, a long press opens the queue menu. */
    onQueue: ((QueueMode) -> Unit)? = null,
    /** Where the user is in this file: "12:40 left" with a progress line, or "listened". */
    listen: HistoryEntry? = null,
    /** Listened mark for the long-press menu; null leaves it out. */
    finished: Boolean? = null,
    onFinished: (Boolean) -> Unit = {},
    onRemoveRecent: (() -> Unit)? = null,
) {
    val p = palette
    var menu by remember { mutableStateOf(false) }
    Column {
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onQueue?.let { { menu = true } },
                    onLongClickLabel = onQueue?.let { stringResource(R.string.add_to_queue) },
                )
                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    title,
                    fontSize = 16.sp,
                    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                    color = p.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(subtitle, fontSize = 13.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (listen != null && listen.state != ListenState.NEW) {
                    ListenLabel(listen, Modifier.padding(top = 2.dp))
                    ListenProgress(listen, Modifier.padding(top = 4.dp, end = 8.dp))
                }
            }
            trailing()
            if (onQueue != null) {
                QueueMenu(
                    menu,
                    onDismiss = { menu = false },
                    finished = finished,
                    onFinished = onFinished,
                    onRemoveRecent = onRemoveRecent,
                    onAdd = onQueue,
                )
            }
        }
        InkDivider(Modifier.padding(horizontal = 20.dp))
    }
}

@Composable
private fun GroupLabel(text: String) =
    InkSectionLabel(text, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp))

/** Rows in "Recent" before "Show all", and the most it shows. */
private const val RECENT_SHORT = 4
private const val RECENT_MAX = 50
