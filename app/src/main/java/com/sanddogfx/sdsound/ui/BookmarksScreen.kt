package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.Bookmark
import com.sanddogfx.sdsound.core.BookmarkRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    bookmarks: List<Bookmark>,
    onOpen: (Bookmark) -> Unit = {},
    onEdit: (Bookmark) -> Unit = {},
) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(stringResource(R.string.tab_bookmarks)) })
        if (bookmarks.isEmpty()) {
            EmptyState(Icons.Filled.Bookmarks, stringResource(R.string.bookmarks_empty), stringResource(R.string.bookmarks_empty_hint))
            return
        }
        val groups = remember(bookmarks) { BookmarkRepository.group(bookmarks) }
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            groups.forEach { (fileTitle, list) ->
                item(key = "h:" + list.first().mediaUri) {
                    Text(
                        fileTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(list, key = { it.id }) { b ->
                    BookmarkRow(b, showFile = false, onClick = { onOpen(b) }, onEdit = { onEdit(b) })
                }
            }
        }
    }
}
