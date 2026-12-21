package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanddogfx.sdsound.EpisodeDownload
import com.sanddogfx.sdsound.PodcastDetailState
import com.sanddogfx.sdsound.PodcastListState
import com.sanddogfx.sdsound.PodcastSection
import com.sanddogfx.sdsound.PodcastsUiState
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.Episode
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.sanddogfx.sdsound.core.HistoryEntry
import com.sanddogfx.sdsound.core.ListenState
import com.sanddogfx.sdsound.core.Podcast
import com.sanddogfx.sdsound.core.PodcastCountries
import com.sanddogfx.sdsound.core.PodcastGenre
import com.sanddogfx.sdsound.core.PodcastUpdates
import com.sanddogfx.sdsound.core.QueueMode
import com.sanddogfx.sdsound.core.TimeFormat
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Callbacks of the podcasts tab; defaults make previews and screenshots easy. */
data class PodcastActions(
    val onSection: (PodcastSection) -> Unit = {},
    val onRefreshNew: () -> Unit = {},
    val onMarkAllSeen: () -> Unit = {},
    val onCountry: (String) -> Unit = {},
    val onGenre: (Int?) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onSearch: () -> Unit = {},
    val onCloseSearch: () -> Unit = {},
    val onLoadTop: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpenPodcast: (Podcast) -> Unit = {},
    val onBack: () -> Unit = {},
    val onToggleSubscribe: (Podcast) -> Unit = {},
    /** Episode and the name of its podcast. */
    val onPlay: (Episode, String) -> Unit = { _, _ -> },
    val onDownload: (Episode) -> Unit = {},
    val onRemoveDownload: (Episode) -> Unit = {},
    /** Long press on an episode: play it next or add it to the end of the queue. */
    val onQueue: (Episode, QueueMode) -> Unit = { _, _ -> },
    /** Long press: mark an episode as listened or not. */
    val onSetFinished: (Episode, Boolean) -> Unit = { _, _ -> },
)

/** Listening history by audio URL, for the marks on episodes. */
private val LocalHistory = staticCompositionLocalOf<Map<String, HistoryEntry>> { emptyMap() }

@Composable
fun PodcastsScreen(
    state: PodcastsUiState,
    subscriptions: List<Podcast>,
    downloads: Map<String, EpisodeDownload>,
    currentMediaId: String?,
    actions: PodcastActions = PodcastActions(),
    /** Which drop-down starts open (previews and screenshots). */
    initialMenu: PodcastMenu? = null,
    history: Map<String, HistoryEntry> = emptyMap(),
) = CompositionLocalProvider(LocalHistory provides history) {
    val detail = state.detail
    if (detail != null) {
        val subscribed = subscriptions.any { it.feedUrl != null && it.feedUrl == detail.podcast.feedUrl }
        PodcastDetail(detail, subscribed, downloads, currentMediaId, actions)
    } else {
        PodcastHome(state, subscriptions, downloads, currentMediaId, actions, initialMenu)
    }
}

enum class PodcastMenu { COUNTRY, TOPIC }

// ---- Home: search, subscriptions, charts ----

@Composable
private fun PodcastHome(
    state: PodcastsUiState,
    subscriptions: List<Podcast>,
    downloads: Map<String, EpisodeDownload>,
    currentMediaId: String?,
    a: PodcastActions,
    initialMenu: PodcastMenu?,
) {
    val p = palette
    var menu by remember { mutableStateOf(initialMenu) }
    val newCounts = remember(state.newItems) { PodcastUpdates.counts(state.newItems) }
    val showingTop = state.searched == null && state.section == PodcastSection.TOP
    LaunchedEffect(showingTop, state.list.items.isEmpty()) {
        if (showingTop && state.list.items.isEmpty() && !state.list.loading && !state.list.error) a.onLoadTop()
    }
    Column(Modifier.fillMaxSize()) {
        InkScreenTitle(stringResource(R.string.tab_podcasts), Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp))
        SearchBox(state.query, a.onQuery, a.onSearch, Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.padding(top = 8.dp))

        if (state.searched != null) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                InkSectionLabel(stringResource(R.string.podcasts_results), Modifier.weight(1f))
                IconButton(onClick = a.onCloseSearch) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = p.ink)
                }
            }
            InkDivider()
            PodcastList(state.list, ranked = false, a)
            return@Column
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            SectionTab(stringResource(R.string.podcasts_subscriptions) + if (subscriptions.isNotEmpty()) " · ${subscriptions.size}" else "",
                state.section == PodcastSection.SUBSCRIPTIONS) { a.onSection(PodcastSection.SUBSCRIPTIONS) }
            SectionTab(stringResource(R.string.podcasts_new) + if (state.newItems.isNotEmpty()) " · ${state.newItems.size}" else "",
                state.section == PodcastSection.NEW) { a.onSection(PodcastSection.NEW) }
            SectionTab(stringResource(R.string.podcasts_top), state.section == PodcastSection.TOP) { a.onSection(PodcastSection.TOP) }
        }
        InkDivider()

        if (state.section == PodcastSection.SUBSCRIPTIONS) {
            if (subscriptions.isEmpty()) {
                EmptyState(Icons.Outlined.Podcasts, stringResource(R.string.podcasts_subs_empty), stringResource(R.string.podcasts_subs_empty_hint))
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(subscriptions, key = { it.feedUrl ?: it.title }) {
                        PodcastRow(it, rank = null, newCount = newCounts[it.feedUrl] ?: 0) { a.onOpenPodcast(it) }
                    }
                }
            }
            return@Column
        }

        if (state.section == PodcastSection.NEW) {
            NewEpisodes(state, subscriptions.isEmpty(), downloads, currentMediaId, a)
            return@Column
        }

        val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
        val allLabel = stringResource(R.string.podcasts_all_categories)
        val topicName = state.genreId?.let { id -> PodcastGenre.entries.firstOrNull { it.id == id } }?.let { stringResource(genreLabel(it)) } ?: allLabel
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickerButton(stringResource(R.string.podcasts_country), countryName(state.country, locale), menu == PodcastMenu.COUNTRY, Modifier.weight(1f)) {
                menu = if (menu == PodcastMenu.COUNTRY) null else PodcastMenu.COUNTRY
            }
            PickerButton(stringResource(R.string.podcasts_topic), topicName, menu == PodcastMenu.TOPIC, Modifier.weight(1f)) {
                menu = if (menu == PodcastMenu.TOPIC) null else PodcastMenu.TOPIC
            }
        }
        when (menu) {
            PodcastMenu.COUNTRY -> PickerList(
                PodcastCountries.codes.map { Triple(it, countryName(it, locale), it == state.country) },
            ) { menu = null; a.onCountry(it) }
            PodcastMenu.TOPIC -> PickerList(
                listOf(Triple("", allLabel, state.genreId == null)) +
                    PodcastGenre.entries.map { Triple(it.id.toString(), stringResource(genreLabel(it)), state.genreId == it.id) },
            ) { menu = null; a.onGenre(it.toIntOrNull()) }
            null -> {}
        }
        InkDivider()
        PodcastList(state.list, ranked = true, a)
    }
}

@Composable
private fun PodcastList(list: PodcastListState, ranked: Boolean, a: PodcastActions) {
    when {
        list.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = palette.ink, trackColor = palette.paper, strokeWidth = 3.dp)
        }
        list.error -> Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.podcasts_error), fontSize = 15.sp, color = palette.ink)
            Spacer(Modifier.padding(top = 16.dp))
            InkButton(onClick = a.onRetry) { Text(stringResource(R.string.retry), fontWeight = FontWeight.SemiBold, color = palette.ink) }
        }
        list.items.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.podcasts_no_results), fontSize = 16.sp, color = palette.ink)
        }
        else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            itemsIndexed(list.items) { i, item -> PodcastRow(item, rank = if (ranked) i + 1 else null) { a.onOpenPodcast(item) } }
            item { SourceNote() }
        }
    }
}

@Composable
private fun SourceNote() {
    Text(
        stringResource(R.string.podcasts_source),
        Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        fontSize = 12.sp,
        color = palette.ink,
    )
}

@Composable
private fun PodcastRow(podcast: Podcast, rank: Int?, newCount: Int = 0, onClick: () -> Unit) {
    val p = palette
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (rank != null) {
                Text(rank.toString(), Modifier.width(36.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.ink, style = tabular)
            }
            WebCover(podcast.artworkUrl, 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(podcast.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val sub = listOf(podcast.author, podcast.genre).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, fontSize = 14.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (newCount > 0) {
                Spacer(Modifier.width(8.dp))
                NewBadge(stringResource(R.string.new_badge_count, newCount))
            }
        }
        InkDivider(Modifier.padding(horizontal = 20.dp))
    }
}

/** Ink-filled label: the only accent in a two-colour design. */
@Composable
private fun NewBadge(text: String) {
    val p = palette
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(p.ink).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.paper, maxLines = 1)
    }
}

@Composable
private fun NewEpisodes(
    state: PodcastsUiState,
    noSubscriptions: Boolean,
    downloads: Map<String, EpisodeDownload>,
    currentMediaId: String?,
    a: PodcastActions,
) {
    val p = palette
    if (noSubscriptions) {
        EmptyState(Icons.Outlined.Podcasts, stringResource(R.string.podcasts_subs_empty), stringResource(R.string.podcasts_subs_empty_hint))
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InkButton(onClick = a.onRefreshNew, modifier = Modifier.weight(1f)) {
            Text(stringResource(if (state.checking) R.string.podcasts_checking else R.string.podcasts_refresh), fontWeight = FontWeight.SemiBold, color = p.ink, maxLines = 1)
        }
        if (state.newItems.isNotEmpty()) {
            InkButton(onClick = a.onMarkAllSeen, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.podcasts_mark_all_seen), fontWeight = FontWeight.SemiBold, color = p.ink, maxLines = 1)
            }
        }
    }
    InkDivider()
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    when {
        state.newItems.isEmpty() && state.checking -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = p.ink, trackColor = p.paper, strokeWidth = 3.dp)
        }
        state.newItems.isEmpty() -> EmptyState(Icons.Outlined.Podcasts, stringResource(R.string.podcasts_new_empty), stringResource(R.string.podcasts_new_empty_hint))
        else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            items(state.newItems, key = { (it.podcast.feedUrl ?: "") + it.episode.guid + it.episode.audioUrl }) { item ->
                EpisodeRow(
                    item.episode, downloads[item.episode.audioUrl], item.episode.audioUrl == currentMediaId, dateFormat, a,
                    isNew = true, podcastTitle = item.podcast.title, onOpenPodcast = { a.onOpenPodcast(item.podcast) },
                )
            }
        }
    }
}

/** One of the two filters: label and current value, opens a list below. */
@Composable
private fun PickerButton(label: String, value: String, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(14.dp)
    val fg = if (open) p.paper else p.ink
    Row(
        modifier.heightIn(min = 56.dp).clip(shape)
            .then(if (open) Modifier.background(p.ink) else Modifier.border(1.5.dp, p.ink, shape))
            .clickable(role = Role.DropdownList, onClick = onClick)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 12.sp, color = fg, maxLines = 1)
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = fg)
    }
}

/** Drop-down list drawn inside the page: thin ink frame, no shadow, no grey. Items are (key, text, selected). */
@Composable
private fun PickerList(options: List<Triple<String, String, Boolean>>, onPick: (String) -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp).fillMaxWidth().clip(shape).border(1.5.dp, p.ink, shape)) {
        LazyColumn(Modifier.heightIn(max = 288.dp)) {
            itemsIndexed(options) { i, (key, text, selected) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { onPick(key) }
                        .semantics { this.selected = selected }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text, Modifier.weight(1f), fontSize = 16.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (selected) Icon(Icons.Outlined.Check, null, tint = p.ink)
                }
                if (i < options.lastIndex) InkDivider()
            }
        }
    }
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    val p = palette
    val shape = RoundedCornerShape(14.dp)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(shape).border(1.5.dp, p.ink, shape).padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = p.ink, fontSize = 16.sp),
                cursorBrush = SolidColor(p.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (value.isEmpty()) Text(stringResource(R.string.podcasts_search_hint), fontSize = 16.sp, color = p.ink)
                    inner()
                },
            )
        }
        InkButton(onClick = onSearch, strong = true) {
            Text(stringResource(R.string.podcasts_search), fontWeight = FontWeight.Bold, color = p.ink)
        }
    }
}

@Composable
private fun SectionTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = palette
    Box(
        Modifier.heightIn(min = 48.dp).clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 8.dp).semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = p.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.drawBehind {
                if (selected) {
                    val y = size.height + 5.dp.toPx()
                    drawLine(p.ink, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                }
            },
        )
    }
}

// ---- Detail: episodes ----

@Composable
private fun PodcastDetail(
    detail: PodcastDetailState,
    subscribed: Boolean,
    downloads: Map<String, EpisodeDownload>,
    currentMediaId: String?,
    a: PodcastActions,
) {
    val p = palette
    val podcast = detail.podcast
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = a.onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), tint = p.ink)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WebCover(podcast.artworkUrl, 88.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(podcast.title, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (podcast.author.isNotBlank()) Text(podcast.author, fontSize = 15.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.padding(top = 12.dp))
            InkButton(onClick = { a.onToggleSubscribe(podcast) }, strong = !subscribed, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(if (subscribed) R.string.unsubscribe else R.string.subscribe),
                    fontWeight = FontWeight.Bold,
                    color = p.ink,
                )
            }
            Spacer(Modifier.padding(top = 12.dp))
        }
        InkDivider()
        when {
            detail.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = p.ink, trackColor = p.paper, strokeWidth = 3.dp)
            }
            detail.error -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.podcasts_error), fontSize = 15.sp, color = p.ink)
            }
            detail.episodes.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.podcasts_no_episodes), fontSize = 16.sp, color = p.ink)
            }
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(detail.episodes, key = { it.guid + it.audioUrl }) { ep ->
                    EpisodeRow(
                        ep, downloads[ep.audioUrl], ep.audioUrl == currentMediaId, dateFormat, a,
                        isNew = ep.publishedAt > detail.newSince, playTitle = podcast.title,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeRow(
    ep: Episode,
    download: EpisodeDownload?,
    current: Boolean,
    dateFormat: DateFormat,
    a: PodcastActions,
    isNew: Boolean = false,
    podcastTitle: String? = null,
    onOpenPodcast: (() -> Unit)? = null,
    /** Podcast name noted in "Recent" when this episode is played. */
    playTitle: String = podcastTitle.orEmpty(),
) {
    val p = palette
    val listen = LocalHistory.current[ep.audioUrl]
    var menu by remember { mutableStateOf(false) }
    Column {
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(
                    onClick = { a.onPlay(ep, playTitle) },
                    onLongClick = { menu = true },
                    onLongClickLabel = stringResource(R.string.add_to_queue),
                )
                .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (podcastTitle != null) {
                WebCover(ep.imageUrl, 48.dp)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                if (podcastTitle != null) {
                    Text(
                        podcastTitle,
                        Modifier.then(if (onOpenPodcast != null) Modifier.clickable(role = Role.Button, onClick = onOpenPodcast) else Modifier)
                            .padding(vertical = 4.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    ep.title,
                    fontSize = 16.sp,
                    fontWeight = if (current) FontWeight.Bold else FontWeight.SemiBold,
                    color = p.ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val started = listen?.state == ListenState.STARTED && listen.remainingMs != null
                val meta = listOfNotNull(
                    ep.publishedAt.takeIf { it > 0 }?.let { dateFormat.format(Date(it)) },
                    // Once started, "12:40 left" below says more than the full length.
                    ep.durationMs.takeIf { it > 0 && !started }?.let { TimeFormat.format(it) },
                    if (download == EpisodeDownload.Done) stringResource(R.string.episode_downloaded) else null,
                ).joinToString(" · ")
                if (meta.isNotEmpty() || isNew) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isNew) NewBadge(stringResource(R.string.new_badge))
                    if (meta.isNotEmpty()) Text(meta, fontSize = 13.sp, color = p.ink, style = tabular)
                }
                if (listen != null && listen.state != ListenState.NEW) {
                    ListenLabel(listen, Modifier.padding(top = 2.dp))
                    ListenProgress(listen, Modifier.padding(top = 4.dp, end = 8.dp))
                }
            }
            when (download) {
                null -> IconButton(onClick = { a.onDownload(ep) }) {
                    Icon(Icons.Outlined.Download, stringResource(R.string.download_episode), tint = p.ink)
                }
                is EpisodeDownload.Active -> Box(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.cancel_download)) { a.onRemoveDownload(ep) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("${download.percent}%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.ink, style = tabular) }
                EpisodeDownload.Done -> IconButton(onClick = { a.onRemoveDownload(ep) }) {
                    Icon(Icons.Outlined.Delete, stringResource(R.string.delete_download), tint = p.ink)
                }
            }
            QueueMenu(
                menu,
                onDismiss = { menu = false },
                finished = listen?.finished == true,
                onFinished = { a.onSetFinished(ep, it) },
            ) { mode -> a.onQueue(ep, mode) }
        }
        InkDivider(Modifier.padding(horizontal = 20.dp))
    }
}

private fun countryName(code: String, locale: Locale): String =
    Locale("", code).getDisplayCountry(locale).ifBlank { code }.replaceFirstChar { it.uppercase() }

private fun genreLabel(g: PodcastGenre): Int = when (g) {
    PodcastGenre.ARTS -> R.string.genre_arts
    PodcastGenre.COMEDY -> R.string.genre_comedy
    PodcastGenre.EDUCATION -> R.string.genre_education
    PodcastGenre.KIDS -> R.string.genre_kids
    PodcastGenre.HEALTH -> R.string.genre_health
    PodcastGenre.TV_FILM -> R.string.genre_tv_film
    PodcastGenre.MUSIC -> R.string.genre_music
    PodcastGenre.NEWS -> R.string.genre_news
    PodcastGenre.SCIENCE -> R.string.genre_science
    PodcastGenre.SPORTS -> R.string.genre_sports
    PodcastGenre.TECHNOLOGY -> R.string.genre_technology
    PodcastGenre.BUSINESS -> R.string.genre_business
    PodcastGenre.SOCIETY -> R.string.genre_society
    PodcastGenre.FICTION -> R.string.genre_fiction
    PodcastGenre.HISTORY -> R.string.genre_history
    PodcastGenre.TRUE_CRIME -> R.string.genre_true_crime
}
