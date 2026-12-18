package com.sanddogfx.sdsound.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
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
import com.sanddogfx.sdsound.core.TimeFormat

enum class Tab(val label: Int) {
    LIBRARY(R.string.tab_library),
    PLAYER(R.string.tab_player),
    BOOKMARKS(R.string.tab_bookmarks),
    SETTINGS(R.string.tab_settings),
}

@Composable
fun AppScaffold(
    tab: Tab,
    player: PlayerUiState,
    onTab: (Tab) -> Unit = {},
    onTogglePlay: () -> Unit = {},
    onBacklight: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val p = palette
    Scaffold(
        containerColor = p.paper,
        contentColor = p.ink,
        topBar = { HeaderBar(p.night, onBacklight) },
        bottomBar = {
            Column(Modifier.background(p.paper)) {
                if (player.hasMedia && tab != Tab.PLAYER) MiniPlayer(player, onOpen = { onTab(Tab.PLAYER) }, onTogglePlay)
                InkDivider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    Tab.entries.forEach { t -> NavItem(stringResource(t.label), t == tab, Modifier.weight(1f)) { onTab(t) } }
                }
                // Android's own buttons always sit on black, so they stay visible in Day mode too.
                Spacer(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars).background(Color.Black))
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { content() }
    }
}

@Composable
private fun HeaderBar(night: Boolean, onBacklight: () -> Unit) {
    val p = palette
    Row(
        Modifier.fillMaxWidth().background(p.paper).statusBarsPadding().padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("SD_Sound", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.weight(1f))
        Row(
            Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.backlight), onClick = onBacklight)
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
private fun NavItem(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = palette
    Box(
        modifier.heightIn(min = 56.dp).clickable(role = Role.Tab, onClick = onClick).semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = p.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp).drawBehind {
                if (selected) {
                    val y = size.height + 5.dp.toPx()
                    drawLine(p.ink, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                }
            },
        )
    }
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
