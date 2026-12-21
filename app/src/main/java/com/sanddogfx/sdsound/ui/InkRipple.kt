package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The press ripple for every clickable. Material's own ripple waits inside scrollable lists until it knows
 * the touch is not a scroll, and a quick tap barely shows it. This one starts on the touch itself and always
 * stays visible for a moment, so taps look the same on tabs, buttons and list rows. Strength comes from
 * [InkPalette.press] (Settings, 0 = off). Frames are requested only while the ripple moves.
 */
object InkRippleIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = RippleNode()
    override fun equals(other: Any?) = other === this
    override fun hashCode() = -2

    private const val SPREAD_NANOS = 280_000_000L
    private const val MIN_HOLD_NANOS = 140_000_000L
    private const val FADE_NANOS = 260_000_000L
    private const val RISE_NANOS = 60_000_000L

    private class RippleNode : Modifier.Node(), DrawModifierNode, PointerInputModifierNode, CompositionLocalConsumerModifierNode {
        private var pointer: PointerId? = null
        private var origin = Offset.Zero
        private var down = 0L
        private var up = 0L          // 0 while the finger is down
        private var hasDown = false
        private var downPending = false
        private var upPending = false
        private var size = IntSize.Zero
        private var now by mutableLongStateOf(0L)
        private var job: Job? = null

        override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
            if (pass != PointerEventPass.Initial) return
            size = bounds
            val id = pointer
            if (id == null) {
                val c = pointerEvent.changes.firstOrNull { it.pressed && !it.previousPressed } ?: return
                pointer = c.id
                origin = c.position
                downPending = true; upPending = false
                start()
                return
            }
            val c = pointerEvent.changes.firstOrNull { it.id == id }
            if (c == null || !c.pressed) { release(); return }
            // A drag (scroll) is not a tap: let the ripple fade.
            val slop = currentValueOf(LocalViewConfiguration).touchSlop
            if (hypot(c.position.x - origin.x, c.position.y - origin.y) > slop) release()
        }

        override fun onCancelPointerInput() = release()

        private fun release() {
            if (pointer == null) return
            pointer = null
            upPending = true
            start()
        }

        private fun start() {
            if (job?.isActive == true) return
            job = coroutineScope.launch {
                while (true) {
                    // Times come from the frame clock, so they match what is drawn.
                    withFrameNanos { t ->
                        if (downPending) { down = t; up = 0L; hasDown = true; downPending = false }
                        if (upPending) { up = t; upPending = false }
                        now = t
                    }
                    val t = now
                    if (downPending || upPending) continue
                    if (up != 0L && t - max(up, down + MIN_HOLD_NANOS) > FADE_NANOS) break
                    // Finger resting: the spread is done, the picture no longer changes.
                    if (pointer != null && t - down > SPREAD_NANOS + RISE_NANOS) break
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (!hasDown) return
            val strength = currentValueOf(LocalInk).press
            if (strength <= 0f) return
            val t = now
            val age = (t - down).coerceAtLeast(0L)
            val rise = min(1f, age.toFloat() / RISE_NANOS)
            val fade = if (up == 0L) 1f
            else (1f - (t - max(up, down + MIN_HOLD_NANOS)).toFloat() / FADE_NANOS).coerceIn(0f, 1f)
            val alpha = strength * rise * fade
            if (alpha <= 0f) return
            val spread = min(1f, age.toFloat() / SPREAD_NANOS)
            val w = this.size.width; val h = this.size.height
            val far = hypot(max(origin.x, w - origin.x), max(origin.y, h - origin.y))
            // The centre drifts from the touch point to the middle, as in Material.
            val centre = Offset(origin.x + (w / 2f - origin.x) * spread, origin.y + (h / 2f - origin.y) * spread)
            val radius = max(8.dp.toPx(), far * (0.35f + 0.65f * spread))
            clipRect { drawCircle(currentValueOf(LocalInk).ink.copy(alpha = alpha.coerceAtMost(1f)), radius, centre) }
        }
    }
}
