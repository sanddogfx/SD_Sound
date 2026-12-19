package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.HistoryEntry
import com.sanddogfx.sdsound.core.ListenState
import com.sanddogfx.sdsound.core.TimeFormat

/**
 * "Listened" tick, or "12:40 left", for a file or an episode. Nothing for one never started.
 * Two colours only: the text and the tick are ink.
 */
@Composable
fun ListenLabel(entry: HistoryEntry?, modifier: Modifier = Modifier) {
    if (entry == null) return
    val p = palette
    when (entry.state) {
        ListenState.NEW -> Unit
        ListenState.FINISHED -> Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Outlined.TaskAlt, null, Modifier.size(15.dp), tint = p.ink)
            Text(stringResource(R.string.listened), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.ink, maxLines = 1)
        }
        ListenState.STARTED -> {
            val left = entry.remainingMs
            if (left != null) {
                Text(stringResource(R.string.time_left, TimeFormat.format(left)), modifier, fontSize = 13.sp, color = p.ink, style = tabular, maxLines = 1)
            }
        }
    }
}

/** Thin ink line with a thick part up to where the user is, like the player's timeline. Only for started items. */
@Composable
fun ListenProgress(entry: HistoryEntry?, modifier: Modifier = Modifier) {
    val progress = entry?.takeIf { it.state == ListenState.STARTED }?.progress ?: return
    val ink = palette.ink
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        val y = size.height / 2
        drawLine(ink, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        if (progress > 0f) {
            drawLine(ink, Offset(0f, y), Offset(size.width * progress, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Butt)
        }
    }
}
