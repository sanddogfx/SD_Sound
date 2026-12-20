package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.PlaybackSpeeds
import com.sanddogfx.sdsound.core.SleepTimer
import com.sanddogfx.sdsound.core.TimeFormat
import com.sanddogfx.sdsound.core.UpdateInfo
import com.sanddogfx.sdsound.playback.SessionCommands

/** Dialogs in the e-ink style: paper with a 2dp ink frame. */
val InkDialogShape: Shape = RoundedCornerShape(18.dp)

@Composable
fun inkDialogModifier(): Modifier = Modifier.lcdShadow().border(2.dp, palette.ink, InkDialogShape)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedDialog(speed: Float, onSpeed: (Float) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = inkDialogModifier(),
        shape = InkDialogShape,
        onDismissRequest = onDismiss,
        title = { DialogSystemBars(); Text(stringResource(R.string.speed)) },
        text = {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InkButton(onClick = { onSpeed(PlaybackSpeeds.step(speed, up = false)) }, shape = CircleShape, contentPadding = PaddingValues(12.dp)) {
                        Icon(Icons.Filled.Remove, "−", tint = palette.ink)
                    }
                    Text(PlaybackSpeeds.label(speed), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = palette.ink, style = tabular)
                    InkButton(onClick = { onSpeed(PlaybackSpeeds.step(speed, up = true)) }, shape = CircleShape, contentPadding = PaddingValues(12.dp)) {
                        Icon(Icons.Filled.Add, "+", tint = palette.ink)
                    }
                }
                Spacer(Modifier.height(16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlaybackSpeeds.presets.forEach { p ->
                        val selected = kotlin.math.abs(p - speed) < 0.001f
                        InkButton(onClick = { onSpeed(p) }, strong = selected, shape = RoundedCornerShape(12.dp)) {
                            Text(
                                PlaybackSpeeds.label(p),
                                color = palette.ink,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                style = tabular,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
fun SleepDialog(
    endsAt: Long?,
    endOfTrack: Boolean,
    now: Long,
    onChoose: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = inkDialogModifier(),
        shape = InkDialogShape,
        onDismissRequest = onDismiss,
        title = { DialogSystemBars(); Text(stringResource(R.string.sleep_timer)) },
        text = {
            Column {
                if (endsAt != null) {
                    Text(
                        stringResource(R.string.sleep_remaining, TimeFormat.format((endsAt - now).coerceAtLeast(0))),
                        color = palette.ink,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                } else if (endOfTrack) {
                    Text(
                        stringResource(R.string.sleep_until_end),
                        color = palette.ink,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                val options = buildList {
                    if (endsAt != null || endOfTrack) add(SessionCommands.SLEEP_OFF to stringResource(R.string.sleep_off))
                    if (endsAt != null) add(SessionCommands.SLEEP_ADD_5 to stringResource(R.string.sleep_add_5))
                    SleepTimer.presetsMinutes.forEach { add(it to stringResource(R.string.sleep_minutes, it)) }
                    add(SessionCommands.SLEEP_END_OF_TRACK to stringResource(R.string.sleep_end_of_track))
                }
                options.forEach { (minutes, label) ->
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { onChoose(minutes); onDismiss() }.padding(vertical = 10.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
fun BookmarkDialog(
    editing: Boolean,
    initialTitle: String,
    initialNote: String,
    positionMs: Long,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var note by remember { mutableStateOf(initialNote) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            modifier = inkDialogModifier(),
            shape = InkDialogShape,
            onDismissRequest = { confirmDelete = false },
            title = { DialogSystemBars(); Text(stringResource(R.string.delete_bookmark_q)) },
            confirmButton = { TextButton(onClick = { onDelete(); onDismiss() }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
        return
    }
    AlertDialog(
        modifier = inkDialogModifier(),
        shape = InkDialogShape,
        onDismissRequest = onDismiss,
        title = {
            DialogSystemBars()
            Text(stringResource(if (editing) R.string.edit_bookmark else R.string.add_bookmark) + " · " + TimeFormat.format(positionMs))
        },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.bookmark_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.bookmark_note)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title.ifBlank { initialTitle }, note); onDismiss() }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            Row {
                if (editing) TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.delete), color = palette.ink)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
fun UpdateDialog(info: UpdateInfo, percent: Int?, onDownload: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = inkDialogModifier(),
        shape = InkDialogShape,
        onDismissRequest = onDismiss,
        title = { DialogSystemBars(); Text(stringResource(R.string.update_available, info.version.toString())) },
        text = {
            Column {
                if (info.notes.isNotBlank()) Text(info.notes.take(600), style = MaterialTheme.typography.bodyMedium)
                if (percent != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.update_downloading, percent), textAlign = TextAlign.Start)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.ink,
                        trackColor = palette.paper,
                        drawStopIndicator = {},
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDownload, enabled = percent == null) { Text(stringResource(R.string.update_download)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
