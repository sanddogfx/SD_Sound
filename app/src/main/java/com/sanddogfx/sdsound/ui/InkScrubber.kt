package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sanddogfx.sdsound.core.FineScrub
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Player timeline with fine scrubbing. Looks like [InkSlider] (thin line, thick line up to the
 * value, round knob, bookmarks as rings), but while dragging, moving the finger down from the
 * line slows the knob down (×2, ×4, ×8, ×16), so a long audiobook can be moved by seconds.
 *
 * Touching the knob itself starts from where it is (no jump); touching elsewhere on the line jumps
 * there first. [bubble] gets the current slow-down factor (1 = normal speed).
 * [previewFactor] shows the bubble without a finger (screenshots).
 */
@Composable
fun InkScrubber(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    knob: Dp = 24.dp,
    markers: List<Float> = emptyList(),
    contentDescription: String? = null,
    previewFactor: Int? = null,
    bubble: @Composable (factor: Int) -> Unit,
) {
    val p = palette
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    val finish by rememberUpdatedState(onValueChangeFinished)
    var active by remember { mutableStateOf(false) }
    var factor by remember { mutableIntStateOf(1) }
    val fraction = value.coerceIn(0f, 1f)
    val knobOuter = knob + 8.dp

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .semantics {
                    if (contentDescription != null) this.contentDescription = contentDescription
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    setProgress { v -> change(v.coerceIn(0f, 1f)); finish(); true }
                }
                .pointerInput(Unit) {
                    val knobPx = knobOuter.toPx()
                    val grabPx = 28.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val usable = (size.width - knobPx).coerceAtLeast(1f)
                        val lineY = size.height / 2f
                        val knobX = knobPx / 2f + usable * current
                        var f = if (abs(down.position.x - knobX) <= grabPx) current
                        else ((down.position.x - knobPx / 2f) / usable).coerceIn(0f, 1f)
                        var lastX = down.position.x
                        active = true
                        factor = 1
                        down.consume()
                        change(f)
                        while (true) {
                            val event = awaitPointerEvent()
                            val c = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            val newFactor = FineScrub.factor((c.position.y - lineY).toDp().value)
                            if (newFactor != factor) {
                                factor = newFactor
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            f = FineScrub.move(f, c.position.x - lastX, usable, factor)
                            lastX = c.position.x
                            c.consume()
                            change(f)
                        }
                        active = false
                        factor = 1
                        finish()
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height / 2f
                val kOuter = knobOuter.toPx()
                val usable = size.width - kOuter
                val start = kOuter / 2f
                val x = start + usable * fraction
                drawLine(p.ink, Offset(start, y), Offset(start + usable, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(p.ink, Offset(start, y), Offset(x, y), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                val r = 6.dp.toPx()
                markers.forEach { m ->
                    val c = Offset(start + usable * m.coerceIn(0f, 1f), y)
                    drawCircle(p.paper, radius = r, center = c)
                    drawCircle(p.ink, radius = r - 1.25.dp.toPx(), center = c, style = Stroke(width = 2.5.dp.toPx()))
                }
                drawCircle(p.paper, radius = kOuter / 2f, center = Offset(x, y))
                drawCircle(p.ink, radius = knob.toPx() / 2f, center = Offset(x, y))
            }
        }
        if (active || previewFactor != null) {
            val knobPx = with(LocalDensity.current) { knobOuter.toPx() }
            val centerX = knobPx / 2f + (widthPx - knobPx) * fraction
            Box(
                Modifier
                    .zIndex(2f)
                    .layout { measurable, c ->
                        val placeable = measurable.measure(c.copy(minWidth = 0, minHeight = 0))
                        layout(0, 0) {
                            val x = (centerX - placeable.width / 2f).roundToInt()
                                .coerceIn(0, (widthPx - placeable.width).coerceAtLeast(0))
                            placeable.place(x, -placeable.height + 2.dp.roundToPx())
                        }
                    }
                    .background(p.paper, RoundedCornerShape(12.dp))
                    .border(2.dp, p.ink, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) { bubble(previewFactor ?: factor) }
        }
    }
}
