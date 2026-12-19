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
) {
    val p = palette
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
            inFolder && state.entries.isEmpty() -> EmptyState(
                Icons.Outlined.Folder, stringResource(R.string.folder_empty), "",
            )
            inFolder -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(state.entries, key = { it.uri }) { e ->
                    val playing = e.uri == currentMediaId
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
                        title = if (e.isFolder) e.name else AudioFiles.displayTitle(e.name),
                        bold = playing || e.isFolder,
                        onClick = { onOpenEntry(e) },
                        onQueue = if (e.isFolder) null else { mode -> onQueueFile(e, mode) },
                    )
                }
            }
            state.folders.isEmpty() && state.lastSession == null -> EmptyState(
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
                val last = state.lastSession?.current
                if (last != null && currentMediaId == null) {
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
    trailing: @Composable () -> Unit = {},
    /** When set, a long press opens the queue menu. */
    onQueue: ((QueueMode) -> Unit)? = null,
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
            Text(
                title,
                Modifier.weight(1f).padding(end = 8.dp),
                fontSize = 16.sp,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                color = p.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            trailing()
            if (onQueue != null) QueueMenu(menu, onDismiss = { menu = false }, onAdd = onQueue)
        }
        InkDivider(Modifier.padding(horizontal = 20.dp))
    }
}
