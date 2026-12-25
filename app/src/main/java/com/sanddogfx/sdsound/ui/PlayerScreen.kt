package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.onClick
import com.sanddogfx.sdsound.core.HoldSeek
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanddogfx.sdsound.PlayerUiState
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.Bookmark
import com.sanddogfx.sdsound.core.BookThickness
import com.sanddogfx.sdsound.core.PlaybackSpeeds
import com.sanddogfx.sdsound.core.SeekSteps
import com.sanddogfx.sdsound.core.TimeFormat

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    bookmarks: List<Bookmark>,
    now: Long,
    cover: ImageBitmap? = null,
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
    onOpenQueue: () -> Unit = {},
    initiallyShowBookmarks: Boolean = false,
    previewScrub: Pair<Float, Int>? = null,
) {
    if (!state.hasMedia) {
        EmptyState(Icons.Outlined.Headphones, stringResource(R.string.player_nothing), stringResource(R.string.player_nothing_hint))
        return
    }
    val p = palette
    var dragFraction by remember { mutableStateOf(previewScrub?.first) }
    var showList by rememberSaveable { mutableStateOf(initiallyShowBookmarks) }
    val duration = state.durationMs.coerceAtLeast(1)
    val shownPos = dragFraction?.let { (it * duration).toLong() } ?: state.positionMs

    // The pieces of the screen. Portrait stacks them in one column; a phone on its side puts the
    // cover and title on the left and the controls on the right, so nothing falls off the bottom.
    val info: @Composable (Modifier) -> Unit = { mod ->
        // Cover, titles and the big clock; the bookmark list opens over them.
        BoxWithConstraints(mod.fillMaxWidth()) {
            // Page lines for long books; podcasts (web links) count only their own episode.
            val isBook = state.mediaId?.startsWith("http") == false
            val pages = BookThickness.pages(if (isBook) BookThickness.estimateTotal(state.durationMs, state.count) else state.durationMs)
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // The text below is measured first (Column measures children without weight first),
                // so the cover only gets what is left. A long title or a large system font can never
                // push the text down onto the bookmarks row; the cover shrinks or hides instead.
                BoxWithConstraints(Modifier.weight(1f, fill = false), contentAlignment = Alignment.Center) {
                    val room = pageRoom(pages)
                    val coverSize = minOf(220.dp, maxHeight - room - 14.dp, maxWidth - room).coerceAtLeast(0.dp)
                    if (coverSize >= 72.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            // Moved right by half the page lines so the cover itself stays centred.
                            InkCover(cover, state.title, coverSize, Modifier.offset(x = room / 2), pages = pages)
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }
                if (state.count > 1) {
                    Text(
                        stringResource(R.string.queue_position, state.index + 1, state.count),
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onOpenQueue).padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 13.sp,
                        color = p.ink,
                    )
                }
                Text(
                    state.title,
                    fontSize = 21.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.ink,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                    Text(TimeFormat.format(shownPos), fontSize = 46.sp, lineHeight = 52.sp, color = p.ink, style = tabular)
                    Text(
                        " / " + TimeFormat.format(state.durationMs),
                        fontSize = 16.sp,
                        color = p.ink,
                        style = tabular,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            if (showList && bookmarks.isNotEmpty()) {
                BookmarkOverlay(
                    bookmarks,
                    onOpen = { onOpenBookmark(it); showList = false },
                    onEdit = onEditBookmark,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                )
            }
        }
    }
    val bookmarksToggle: @Composable () -> Unit = { BookmarksToggle(bookmarks.size, showList) { showList = !showList } }
    val scrubber: @Composable () -> Unit = {
        InkScrubber(
            value = dragFraction ?: (state.positionMs.toFloat() / duration).coerceIn(0f, 1f),
            onValueChange = { dragFraction = it },
            onValueChangeFinished = {
                dragFraction?.let { onSeekTo((it * duration).toLong()) }
                dragFraction = null
            },
            markers = bookmarks.map { it.positionMs.toFloat() / duration },
            contentDescription = stringResource(R.string.scrub_position),
            previewFactor = previewScrub?.second,
            bubble = { factor ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(TimeFormat.format(shownPos), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink, style = tabular)
                    Text(
                        if (factor > 1) stringResource(R.string.scrub_fine, factor) else stringResource(R.string.scrub_hint),
                        fontSize = 12.sp,
                        fontWeight = if (factor > 1) FontWeight.Bold else FontWeight.Normal,
                        color = p.ink,
                        maxLines = 1,
                    )
                }
            },
        )
        Row(Modifier.fillMaxWidth()) {
            Text(TimeFormat.format(0), fontSize = 14.sp, color = p.ink, style = tabular, modifier = Modifier.weight(1f))
            Text("−" + TimeFormat.format((state.durationMs - shownPos).coerceAtLeast(0)), fontSize = 14.sp, color = p.ink, style = tabular)
        }
    }
    val seekRow: @Composable (Modifier) -> Unit = { mod ->
        Row(
            mod.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SeekButton("−30", stringResource(R.string.rewind_30), -SeekSteps.LONG_MS, onSeekBy)
            SeekButton("−10", stringResource(R.string.rewind_10), -SeekSteps.SHORT_MS, onSeekBy)
            Box(
                Modifier.size(76.dp).clip(CircleShape).border(2.5.dp, p.ink, CircleShape)
                    .clickable(role = Role.Button, onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                    tint = p.ink,
                    modifier = Modifier.size(38.dp),
                )
            }
            SeekButton("+10", stringResource(R.string.forward_10), SeekSteps.SHORT_MS, onSeekBy)
            SeekButton("+30", stringResource(R.string.forward_30), SeekSteps.LONG_MS, onSeekBy)
        }
    }
    val speedButton: @Composable (Modifier) -> Unit = { m ->
            InkButton(onClick = onSpeedClick, modifier = m) {
                // Icon instead of the word, like the sleep button: "1.25×" never wraps on narrow screens.
                Icon(Icons.Outlined.Speed, stringResource(R.string.speed), tint = p.ink, modifier = Modifier.size(20.dp))
                Text(
                    PlaybackSpeeds.label(state.speed),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.ink,
                    style = tabular,
                    maxLines = 1,
                    softWrap = false,
                )
            }
    }
    val sleepButton: @Composable (Modifier) -> Unit = { m ->
            val sleepLabel = when {
                state.sleepEndsAt != null -> TimeFormat.format((state.sleepEndsAt - now).coerceAtLeast(0))
                state.sleepEndOfTrack -> stringResource(R.string.sleep_end_of_track)
                else -> stringResource(R.string.sleep_short)
            }
            val sleepActive = state.sleepEndsAt != null || state.sleepEndOfTrack
            InkButton(onClick = onSleepClick, modifier = m) {
                Icon(Icons.Outlined.Bedtime, stringResource(R.string.sleep_timer), tint = p.ink, modifier = Modifier.size(20.dp))
                Text(
                    sleepLabel,
                    fontSize = 15.sp,
                    fontWeight = if (sleepActive) FontWeight.Bold else FontWeight.Normal,
                    color = p.ink,
                    style = tabular,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
    }
    // Previous file, add bookmark, queue, next file: four equal icon-only buttons,
    // so no label can wrap on narrow screens or in long languages.
    val iconButtons: @Composable RowScope.(Modifier) -> Unit = { cell ->
        val icon = Modifier.size(26.dp)
        val pad = PaddingValues(0.dp)
            InkButton(onClick = onPrevious, modifier = cell, contentPadding = pad) {
                Icon(Icons.Filled.SkipPrevious, stringResource(R.string.previous), tint = p.ink, modifier = icon)
            }
            InkButton(onClick = onAddBookmark, strong = true, modifier = cell, contentPadding = pad) {
                Icon(Icons.Outlined.BookmarkAdd, stringResource(R.string.add_bookmark), tint = p.ink, modifier = icon)
            }
            InkButton(onClick = onOpenQueue, modifier = cell, contentPadding = pad) {
                Icon(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.queue_open), tint = p.ink, modifier = icon)
            }
            InkButton(onClick = onNext, modifier = cell, contentPadding = pad) {
                Icon(Icons.Filled.SkipNext, stringResource(R.string.next), tint = p.ink, modifier = icon)
            }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    info(Modifier.weight(1f))
                    bookmarksToggle()
                    Spacer(Modifier.height(8.dp))
                }
                Column(
                    Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    scrubber()
                    seekRow(Modifier.padding(top = 2.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        speedButton(Modifier.weight(1f))
                        sleepButton(Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        iconButtons(Modifier.weight(1f).height(52.dp))
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                info(Modifier.weight(1f))
                bookmarksToggle()
                Spacer(Modifier.height(18.dp))
                scrubber()
                seekRow(Modifier.padding(top = 6.dp))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    speedButton(Modifier.weight(1f))
                    sleepButton(Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    iconButtons(Modifier.weight(1f).height(52.dp))
                }
            }
        }
    }
}

/**
 * Tap: one step. Hold: keeps seeking, and the steps grow the longer it is held ([HoldSeek]).
 */
@Composable
private fun SeekButton(label: String, description: String, stepMs: Long, onSeekBy: (Long) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var repeated by remember { mutableStateOf(false) }
    val seek by rememberUpdatedState(onSeekBy)
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        repeated = false
        delay(HoldSeek.START_MS)
        repeated = true
        var held = 0L
        while (isActive) {
            seek(if (stepMs < 0) -HoldSeek.step(-stepMs, held) else HoldSeek.step(stepMs, held))
            delay(HoldSeek.TICK_MS)
            held += HoldSeek.TICK_MS
        }
    }
    Box(
        Modifier.size(56.dp).clip(CircleShape)
            .clickable(interactionSource = interaction, indication = LocalIndication.current) {
                // A hold already seeked; the release must not add one more step.
                if (!repeated) seek(stepMs)
            }
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { seek(stepMs); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palette.ink, style = tabular)
    }
}

@Composable
private fun BookmarksToggle(count: Int, open: Boolean, onToggle: () -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape).border(1.5.dp, p.ink, shape)
            .then(if (count > 0) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (count == 0) {
            Text(stringResource(R.string.bookmarks_empty), fontSize = 14.sp, color = p.ink)
        } else {
            Text(stringResource(R.string.bookmarks_count, count), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.weight(1f))
            Text(stringResource(if (open) R.string.hide_list else R.string.show_list), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
        }
    }
}

@Composable
private fun BookmarkOverlay(
    bookmarks: List<Bookmark>,
    onOpen: (Bookmark) -> Unit,
    onEdit: (Bookmark) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = palette
    val shape = RoundedCornerShape(12.dp)
    LazyColumn(
        modifier.fillMaxWidth().heightIn(max = 320.dp).clip(shape).background(p.paper).border(1.5.dp, p.ink, shape),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
    ) {
        items(bookmarks, key = { it.id }) { b ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { onOpen(b) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    TimeFormat.format(b.positionMs),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.ink,
                    style = tabular,
                    modifier = Modifier.widthIn(min = 56.dp),
                )
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text(b.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (b.note.isNotBlank()) {
                        Text(b.note, fontSize = 13.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(onClick = { onEdit(b) }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_bookmark), tint = p.ink) }
            }
            InkDivider()
        }
    }
}

/** One bookmark row in lists (Bookmarks tab). */
@Composable
fun BookmarkRow(b: Bookmark, showFile: Boolean, onClick: () -> Unit, onEdit: () -> Unit) {
    val p = palette
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            TimeFormat.format(b.positionMs),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = p.ink,
            style = tabular,
            modifier = Modifier.widthIn(min = 64.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(b.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (showFile) {
                Text(b.mediaTitle, fontSize = 13.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (b.note.isNotBlank()) {
                Text(b.note, fontSize = 14.sp, color = p.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_bookmark), tint = p.ink) }
    }
}
