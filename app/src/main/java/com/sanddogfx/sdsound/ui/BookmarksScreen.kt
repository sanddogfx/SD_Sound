package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.Bookmark
import com.sanddogfx.sdsound.core.BookmarkRepository

@Composable
fun BookmarksScreen(
    bookmarks: List<Bookmark>,
    onOpen: (Bookmark) -> Unit = {},
    onEdit: (Bookmark) -> Unit = {},
) {
    Column(Modifier.fillMaxSize()) {
        InkScreenTitle(stringResource(R.string.tab_bookmarks), Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp))
        if (bookmarks.isEmpty()) {
            EmptyState(Icons.Outlined.Bookmarks, stringResource(R.string.bookmarks_empty), stringResource(R.string.bookmarks_empty_hint))
            return
        }
        val groups = remember(bookmarks) { BookmarkRepository.group(bookmarks) }
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            groups.forEach { (fileTitle, list) ->
                item(key = "h:" + list.first().mediaUri) {
                    InkSectionLabel(fileTitle, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp))
                }
                items(list, key = { it.id }) { b ->
                    BookmarkRow(b, showFile = false, onClick = { onOpen(b) }, onEdit = { onEdit(b) })
                    InkDivider(Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }
}
