package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.QueuePlayNext
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.QueueItem
import com.sanddogfx.sdsound.core.QueueMode
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Stable keys for rows: the address plus how many times it occurred before (a queue normally holds a file once). */
private fun keysOf(items: List<QueueItem>): List<String> {
    val seen = HashMap<String, Int>()
    return items.map { val n = seen.merge(it.uri, 1, Int::plus)!!; "${it.uri}#$n" }
}

/**
 * The play queue: the file playing now and what follows. Drag the handle to change the order,
 * the cross removes a file, a tap plays it.
 */
@Composable
fun QueueScreen(
    items: List<QueueItem>,
    currentIndex: Int,
    onBack: () -> Unit = {},
    onPlay: (Int) -> Unit = {},
    onMove: (from: Int, to: Int) -> Unit = { _, _ -> },
    onRemove: (Int) -> Unit = {},
    onClearUpcoming: () -> Unit = {},
) {
    val p = palette
    // A local copy follows the finger at once; the player gets each step as it happens.
    var rows by remember { mutableStateOf(items.zip(keysOf(items))) }
    var currentKey by remember { mutableStateOf(rows.getOrNull(currentIndex)?.second) }
    LaunchedEffect(items, currentIndex) {
        rows = items.zip(keysOf(items))
        currentKey = rows.getOrNull(currentIndex)?.second
    }
    val current = rows.indexOfFirst { it.second == currentKey }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0))
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val f = rows.indexOfFirst { it.second == from.key }
        val t = rows.indexOfFirst { it.second == to.key }
        if (f >= 0 && t >= 0) {
            rows = rows.toMutableList().apply { add(t, removeAt(f)) }
            onMove(f, t)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = p.ink)
            }
            Text(
                stringResource(R.string.queue_title),
                Modifier.weight(1f),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = p.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (current >= 0 && current < rows.lastIndex) {
                Text(
                    stringResource(R.string.queue_clear_upcoming),
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onClearUpcoming).padding(horizontal = 12.dp, vertical = 14.dp),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.ink,
                )
            }
        }
        Text(
            stringResource(R.string.queue_hint),
            Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            fontSize = 13.sp,
            color = p.ink,
        )
        InkDivider()
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
            itemsIndexed(rows, key = { _, r -> r.second }) { i, (item, key) ->
                ReorderableItem(reorder, key = key) { dragging ->
                    val playing = key == currentKey
                    Column(Modifier.background(p.paper)) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .clickable(enabled = !playing) { onPlay(i) }
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.widthIn(min = 40.dp), contentAlignment = Alignment.Center) {
                                if (playing) {
                                    Icon(Icons.Outlined.PlayCircle, stringResource(R.string.queue_now_playing), tint = p.ink)
                                } else {
                                    Text("${i + 1}", fontSize = 14.sp, color = p.ink, style = tabular)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                item.title,
                                Modifier.weight(1f).padding(vertical = 8.dp),
                                fontSize = 16.sp,
                                fontWeight = if (playing || dragging) FontWeight.Bold else FontWeight.Normal,
                                color = p.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!playing) {
                                IconButton(onClick = { onRemove(i) }) {
                                    Icon(Icons.Outlined.Close, stringResource(R.string.queue_remove), tint = p.ink)
                                }
                            }
                            IconButton(onClick = {}, modifier = Modifier.draggableHandle()) {
                                Icon(Icons.Outlined.DragHandle, stringResource(R.string.queue_drag), tint = p.ink)
                            }
                        }
                        InkDivider(if (dragging) Modifier else Modifier.padding(start = 60.dp))
                    }
                }
            }
        }
    }
}

/** Long-press menu on a file or an episode: put it into the queue. */
@Composable
fun QueueMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    /** Listened mark of the item, or null to leave the mark out of the menu. */
    finished: Boolean? = null,
    onFinished: (Boolean) -> Unit = {},
    /** When set, the menu offers to take the item off the Recent list. */
    onRemoveRecent: (() -> Unit)? = null,
    onAdd: (QueueMode) -> Unit,
) {
    val p = palette
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(14.dp),
        containerColor = p.paper,
        border = BorderStroke(1.5.dp, p.ink),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.play_next), color = p.ink, fontSize = 16.sp) },
            leadingIcon = { Icon(Icons.Outlined.QueuePlayNext, null, tint = p.ink, modifier = Modifier.size(22.dp)) },
            onClick = { onDismiss(); onAdd(QueueMode.NEXT) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.add_to_queue_end), color = p.ink, fontSize = 16.sp) },
            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, null, tint = p.ink, modifier = Modifier.size(22.dp)) },
            onClick = { onDismiss(); onAdd(QueueMode.END) },
        )
        if (finished != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(if (finished) R.string.unmark_listened else R.string.mark_listened),
                        color = p.ink,
                        fontSize = 16.sp,
                    )
                },
                leadingIcon = {
                    Icon(
                        if (finished) Icons.Outlined.RemoveDone else Icons.Outlined.TaskAlt,
                        null,
                        tint = p.ink,
                        modifier = Modifier.size(22.dp),
                    )
                },
                onClick = { onDismiss(); onFinished(!finished) },
            )
        }
        if (onRemoveRecent != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.remove_from_recent), color = p.ink, fontSize = 16.sp) },
                leadingIcon = { Icon(Icons.Outlined.Close, null, tint = p.ink, modifier = Modifier.size(22.dp)) },
                onClick = { onDismiss(); onRemoveRecent() },
            )
        }
    }
}
