package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanddogfx.sdsound.PlayerUiState
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.Bookmark
import com.sanddogfx.sdsound.core.PlaybackSpeeds
import com.sanddogfx.sdsound.core.SeekSteps
import com.sanddogfx.sdsound.core.TimeFormat

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    bookmarks: List<Bookmark>,
    now: Long,
    onTogglePlay: () -> Unit = {},
    onSeekBy: (Long) -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onSpeedClick: () -> Unit = {},
    onSleepClick: () -> Unit = {},
    onAddBookmark: () -> Unit = {},
    onOpenBookmark: (Bookmark) -> Unit = {},
    onEditBookmark: (Bookmark) -> Unit = {},
) {
    if (!state.hasMedia) {
        EmptyState(
            Icons.Filled.Headphones,
            stringResource(R.string.player_nothing),
            stringResource(R.string.player_nothing_hint),
            Modifier.statusBarsPadding(),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item { PlayerHeader(state) }
        item { ProgressBlock(state, onSeekTo) }
        item { MainControls(state, onTogglePlay, onSeekBy) }
        item { SecondaryControls(state, now, onPrevious, onNext, onSpeedClick, onSleepClick, onAddBookmark) }
        item {
            HorizontalDivider(Modifier.padding(top = 20.dp))
            Text(
                stringResource(R.string.bookmarks_in_file),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
            )
        }
        if (bookmarks.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.bookmarks_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        items(bookmarks, key = { it.id }) { b ->
            BookmarkRow(b, showFile = false, onClick = { onOpenBookmark(b) }, onEdit = { onEditBookmark(b) })
        }
    }
}

@Composable
private fun PlayerHeader(state: PlayerUiState) {
    Column(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(150.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Headphones, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            state.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.count > 1) {
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.queue_position, state.index + 1, state.count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProgressBlock(state: PlayerUiState, onSeekTo: (Long) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(1)
    val fraction = dragging ?: (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Slider(
            value = fraction,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { onSeekTo((it * duration).toLong()) }
                dragging = null
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shownPos = dragging?.let { (it * duration).toLong() } ?: state.positionMs
            Text(TimeFormat.format(shownPos), style = MaterialTheme.typography.labelMedium)
            Text(
                "-" + TimeFormat.format((state.durationMs - shownPos).coerceAtLeast(0)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MainControls(state: PlayerUiState, onTogglePlay: () -> Unit, onSeekBy: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onSeekBy(-SeekSteps.LONG_MS) }, Modifier.size(56.dp)) {
            Icon(Icons.Filled.Replay30, stringResource(R.string.rewind_30), Modifier.size(32.dp))
        }
        IconButton(onClick = { onSeekBy(-SeekSteps.SHORT_MS) }, Modifier.size(56.dp)) {
            Icon(Icons.Filled.Replay10, stringResource(R.string.rewind_10), Modifier.size(32.dp))
        }
        FilledIconButton(
            onClick = onTogglePlay,
            modifier = Modifier.size(80.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(),
        ) {
            Icon(
                if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                Modifier.size(44.dp),
            )
        }
        IconButton(onClick = { onSeekBy(SeekSteps.SHORT_MS) }, Modifier.size(56.dp)) {
            Icon(Icons.Filled.Forward10, stringResource(R.string.forward_10), Modifier.size(32.dp))
        }
        IconButton(onClick = { onSeekBy(SeekSteps.LONG_MS) }, Modifier.size(56.dp)) {
            Icon(Icons.Filled.Forward30, stringResource(R.string.forward_30), Modifier.size(32.dp))
        }
    }
}

@Composable
private fun SecondaryControls(
    state: PlayerUiState,
    now: Long,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSpeedClick: () -> Unit,
    onSleepClick: () -> Unit,
    onAddBookmark: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, enabled = state.count > 1) {
            Icon(Icons.Filled.SkipPrevious, stringResource(R.string.previous))
        }
        AssistChip(
            onClick = onSpeedClick,
            label = { Text(PlaybackSpeeds.label(state.speed)) },
            leadingIcon = { Icon(Icons.Filled.Speed, stringResource(R.string.speed), Modifier.size(18.dp)) },
        )
        val sleepActive = state.sleepEndsAt != null || state.sleepEndOfTrack
        val sleepLabel = when {
            state.sleepEndsAt != null -> TimeFormat.format((state.sleepEndsAt - now).coerceAtLeast(0))
            state.sleepEndOfTrack -> "⏹"
            else -> stringResource(R.string.sleep_off)
        }
        AssistChip(
            onClick = onSleepClick,
            label = { Text(sleepLabel) },
            leadingIcon = { Icon(Icons.Filled.Bedtime, stringResource(R.string.sleep_timer), Modifier.size(18.dp)) },
            colors = if (sleepActive) AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                leadingIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) else AssistChipDefaults.assistChipColors(),
        )
        IconButton(onClick = onAddBookmark) {
            Icon(Icons.Filled.BookmarkAdd, stringResource(R.string.add_bookmark), tint = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = onNext, enabled = state.count > 1 && state.index < state.count - 1) {
            Icon(Icons.Filled.SkipNext, stringResource(R.string.next))
        }
    }
}

@Composable
fun BookmarkRow(b: Bookmark, showFile: Boolean, onClick: () -> Unit, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                TimeFormat.format(b.positionMs),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(b.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (showFile) {
                Text(
                    b.mediaTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (b.note.isNotBlank()) {
                Text(
                    b.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_bookmark)) }
    }
}
