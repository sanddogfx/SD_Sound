package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.LibraryUiState
import com.sanddogfx.sdsound.core.AudioFiles
import com.sanddogfx.sdsound.core.LibraryFolder
import com.sanddogfx.sdsound.library.DocEntry

@OptIn(ExperimentalMaterial3Api::class)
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
) {
    Column(Modifier.fillMaxSize()) {
        val inFolder = state.path.isNotEmpty()
        TopAppBar(
            title = {
                Text(
                    if (inFolder) state.path.last().name else stringResource(R.string.tab_library),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                if (inFolder) IconButton(onClick = onUp) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                }
            },
            actions = {
                if (!inFolder) {
                    IconButton(onClick = onOpenFile) { Icon(Icons.Filled.FileOpen, stringResource(R.string.open_file)) }
                    IconButton(onClick = onAddFolder) { Icon(Icons.Filled.CreateNewFolder, stringResource(R.string.add_folder)) }
                }
            },
        )
        when {
            inFolder && state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            inFolder && state.entries.isEmpty() -> EmptyState(
                Icons.Filled.Folder, stringResource(R.string.folder_empty), "",
            )
            inFolder -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(state.entries, key = { it.uri }) { e ->
                    val playing = e.uri == currentMediaId
                    ListItem(
                        modifier = Modifier.clickable { onOpenEntry(e) },
                        leadingContent = {
                            Icon(
                                if (e.isFolder) Icons.Filled.Folder else if (playing) Icons.Filled.PlayArrow else Icons.Filled.AudioFile,
                                null,
                                tint = if (e.isFolder || playing) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        headlineContent = {
                            Text(
                                if (e.isFolder) e.name else AudioFiles.displayTitle(e.name),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                    )
                }
            }
            state.folders.isEmpty() && state.lastSession == null -> EmptyState(
                Icons.Filled.LibraryMusic,
                stringResource(R.string.library_empty_title),
                stringResource(R.string.library_empty_text),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onAddFolder) { Text(stringResource(R.string.add_folder)) }
                    FilledTonalButton(onClick = onOpenFile) { Text(stringResource(R.string.open_file)) }
                }
            }
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                val last = state.lastSession?.current
                if (last != null && currentMediaId == null) {
                    item {
                        Card(
                            onClick = onContinue,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(
                                        stringResource(R.string.continue_listening),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        last.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
                items(state.folders, key = { it.uri }) { f ->
                    ListItem(
                        modifier = Modifier.clickable { onOpenFolder(f) },
                        leadingContent = { Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary) },
                        headlineContent = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            IconButton(onClick = { onRemoveFolder(f) }) {
                                Icon(Icons.Outlined.Delete, stringResource(R.string.remove_folder))
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                    )
                }
            }
        }
    }
}
