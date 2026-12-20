package com.sanddogfx.sdsound.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanddogfx.sdsound.PlayerUiState
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.NavStyle
import com.sanddogfx.sdsound.core.TimeFormat
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit

/** Line icons in one colour; the label is only shown under the active tab. */
enum class Tab(val label: Int, val icon: ImageVector) {
    LIBRARY(R.string.tab_library, Icons.Outlined.LibraryMusic),
    PODCASTS(R.string.tab_podcasts, Icons.Outlined.Podcasts),
    PLAYER(R.string.tab_player, Icons.Outlined.PlayCircle),
    BOOKMARKS(R.string.tab_bookmarks, Icons.Outlined.Bookmarks),
    SETTINGS(R.string.tab_settings, Icons.Outlined.Settings),
}

@Composable
fun AppScaffold(
    tab: Tab,
    player: PlayerUiState,
    onTab: (Tab) -> Unit = {},
    onTogglePlay: () -> Unit = {},
    onBacklight: () -> Unit = {},
    /** Header mode button: a tap switches Day/Night, a long press opens the backlight panel. */
    onToggleNight: () -> Unit = {},
    /** A dot on the podcasts icon: there are new episodes. */
    podcastsBadge: Boolean = false,
    navStyle: NavStyle = NavStyle.ICONS_LABEL,
    content: @Composable () -> Unit,
) {
    val p = palette
    Scaffold(
        modifier = Modifier.lcdShadow(),
        containerColor = p.paper,
        contentColor = p.ink,
        topBar = { HeaderBar(p.night, onToggleNight, onBacklight) },
        bottomBar = {
            Column(Modifier.background(p.paper).navigationBarsPadding()) {
                if (player.hasMedia && tab != Tab.PLAYER) MiniPlayer(player, onOpen = { onTab(Tab.PLAYER) }, onTogglePlay)
                InkDivider()
                // One font size for every label in the row, picked so the longest word (in bold) fits its cell.
                val labels = Tab.entries.map { stringResource(it.label) }
                val measurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val baseStyle = LocalTextStyle.current
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cellPx = with(density) { (maxWidth / Tab.entries.size - 4.dp).roundToPx() }
                    val start = if (navStyle == NavStyle.TEXT) 13f else 11f
                    val fitted = remember(labels, cellPx, navStyle, density.fontScale, baseStyle) {
                        var size = start
                        while (size > 8f && labels.any { l ->
                                measurer.measure(l, baseStyle.merge(TextStyle(fontSize = size.sp, fontWeight = FontWeight.Bold)), maxLines = 1, softWrap = false).size.width > cellPx
                            }) size -= 0.5f
                        size.sp
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Tab.entries.forEach { t -> NavItem(t, t == tab, t == Tab.PODCASTS && podcastsBadge, navStyle, fitted, Modifier.weight(1f)) { onTab(t) } }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { content() }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun HeaderBar(night: Boolean, onToggleNight: () -> Unit, onBacklight: () -> Unit) {
    val p = palette
    Row(
        Modifier.fillMaxWidth().background(p.paper).statusBarsPadding().padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Wordmark(p.ink, p.paper, Modifier.weight(1f))
        Row(
            Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.toggle_day_night),
                    onClick = onToggleNight,
                    onLongClickLabel = stringResource(R.string.backlight),
                    onLongClick = onBacklight,
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(if (night) Icons.Outlined.DarkMode else Icons.Outlined.LightMode, null, tint = p.ink, modifier = Modifier.size(20.dp))
            Text(
                stringResource(if (night) R.string.mode_night else R.string.mode_day),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.ink,
            )
        }
    }
}

@Composable
private fun NavItem(tab: Tab, selected: Boolean, badge: Boolean, style: NavStyle, labelSize: TextUnit, modifier: Modifier, onClick: () -> Unit) {
    val p = palette
    val label = stringResource(tab.label)
    Column(
        modifier.heightIn(min = 56.dp)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected; contentDescription = label }
            .padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when (style) {
            NavStyle.TEXT -> Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
                Box {
                    FitLabel(label, selected, visible = true, labelSize, underline = selected)
                    if (badge) BadgeDot(Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-2).dp))
                }
            }
            NavStyle.ICONS -> {
                NavIcon(tab, selected, badge)
                // Active tab: a short ink line under the icon, no text.
                Spacer(Modifier.height(5.dp))
                Box(Modifier.width(24.dp).height(2.dp).background(if (selected) p.ink else p.paper))
            }
            NavStyle.ICONS_LABEL -> {
                NavIcon(tab, selected, badge)
                Spacer(Modifier.height(2.dp))
                // Every tab lays out its label so all icons sit at the same height;
                // only the active one is drawn. The slot grows with the font, so it never cuts letters.
                FitLabel(label, selected, visible = selected, labelSize, underline = true)
            }
        }
    }
}

@Composable
private fun NavIcon(tab: Tab, selected: Boolean, badge: Boolean) {
    val p = palette
    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
        Icon(tab.icon, null, tint = p.ink, modifier = Modifier.size(if (selected) 26.dp else 24.dp))
        if (badge) BadgeDot(Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun BadgeDot(modifier: Modifier) {
    val p = palette
    Box(modifier.size(9.dp).clip(CircleShape).background(p.paper).padding(1.5.dp).clip(CircleShape).background(p.ink))
}

/** One-line tab label at the row's common size. Hidden labels still take their place, so icons stay level. */
@Composable
private fun FitLabel(text: String, bold: Boolean, visible: Boolean, fontSize: TextUnit, underline: Boolean) {
    val p = palette
    Text(
        text,
        fontSize = fontSize,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        color = p.ink,
        maxLines = 1,
        softWrap = false,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .padding(bottom = 4.dp)
            .drawWithContent {
                if (!visible) return@drawWithContent
                drawContent()
                if (underline) {
                    val y = size.height + 2.dp.toPx()
                    drawLine(p.ink, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                }
            },
    )
}

@Composable
private fun MiniPlayer(player: PlayerUiState, onOpen: () -> Unit, onTogglePlay: () -> Unit) {
    val p = palette
    val fraction = if (player.durationMs > 0) (player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f) else 0f
    Column {
        InkDivider()
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(p.ink))
        }
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(player.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    TimeFormat.format(player.positionMs) + " / " + TimeFormat.format(player.durationMs),
                    fontSize = 13.sp,
                    color = p.ink,
                    style = tabular,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(48.dp).clip(CircleShape).border(2.dp, p.ink, CircleShape)
                    .clickable(role = Role.Button, onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    stringResource(if (player.isPlaying) R.string.pause else R.string.play),
                    tint = p.ink,
                )
            }
        }
    }
}

/** Each next letter of the name is paler (ink → paper), like a fading echo: «водгук». */
private val WORDMARK_STEPS = floatArrayOf(1f, 0.78f, 0.6f, 0.45f, 0.32f, 0.2f)

@Composable
private fun Wordmark(ink: Color, paper: Color, modifier: Modifier = Modifier) {
    val word = "vodhuk"
    val text = remember(ink, paper) {
        buildAnnotatedString {
            word.forEachIndexed { i, c ->
                withStyle(SpanStyle(color = lerp(paper, ink, WORDMARK_STEPS[i.coerceAtMost(WORDMARK_STEPS.lastIndex)]))) { append(c) }
            }
        }
    }
    Text(
        text,
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.02).em,
        maxLines = 1,
        modifier = modifier.semantics { contentDescription = "Vodhuk" },
    )
}
