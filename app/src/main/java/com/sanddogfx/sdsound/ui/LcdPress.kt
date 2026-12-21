package com.sanddogfx.sdsound.ui

import android.content.Context
import android.os.PowerManager
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.unit.dp

/** Buttons and rows show nothing themselves: the touch effect is drawn once for the whole screen. */
object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node(), DrawModifierNode {
        override fun ContentDrawScope.draw() = drawContent()
    }
    override fun equals(other: Any?) = other === this
    override fun hashCode() = -1
}

private const val WAVE_NANOS = 300_000_000L
private const val RISE_NANOS = 80_000_000L
private const val FADE_NANOS = 450_000_000L
private val DAY_SHIFT = Color(0xFF286E78)
private val NIGHT_SHIFT = Color(0xFFFFBE5A)

private class PressState {
    var x = 0f
    var y = 0f
    var down = 0L
    var up = 0L
    var held by mutableStateOf(false)
    var active by mutableStateOf(false)
    /** Frame clock; read only while drawing, so a tick redraws just this layer. */
    var now by mutableLongStateOf(0L)
}

/**
 * LCD "pressure" under the finger: a soft colour-shifted patch bigger than the finger, plus one short
 * ring that spreads out once; on release it fades away. Drawn on top of everything, without touching the
 * content or the LCD shadow layer. Frames are requested only while something moves: a resting finger and
 * an idle screen cost nothing. Off when strength is 0 or Battery Saver is on.
 */
@Composable
fun Modifier.lcdPress(): Modifier {
    val p = palette
    if (p.press <= 0f) return this
    val ctx = LocalContext.current
    val s = remember { PressState() }
    LaunchedEffect(s.active) {
        // Runs frames only while the effect is moving.
        while (s.active) {
            withFrameNanos { t ->
                s.now = t
                val age = t - s.down
                val settled = s.held && age > WAVE_NANOS + RISE_NANOS
                val gone = !s.held && t - s.up > FADE_NANOS
                if (settled || gone) s.active = false
            }
        }
    }
    return this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial) // watch only, never consume
                    val first = e.changes.firstOrNull { it.pressed }
                    if (first != null) {
                        s.x = first.position.x; s.y = first.position.y
                        if (!s.held) {
                            val saver = (ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
                            if (!saver) {
                                s.held = true
                                s.down = System.nanoTime()
                                s.now = s.down
                                s.active = true
                            }
                        }
                    } else if (s.held) {
                        s.held = false
                        s.up = System.nanoTime()
                        s.now = s.up
                        s.active = true
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            if (s.held || s.active) drawPress(s, p)
        }
}

private fun DrawScope.drawPress(s: PressState, p: InkPalette) {
    // Choreographer frame times and System.nanoTime share a clock base.
    val now = s.now
    val age = (now - s.down).coerceAtLeast(0L)
    val level = if (s.held) (age.toFloat() / RISE_NANOS).coerceIn(0f, 1f)
    else (1f - (now - s.up).toFloat() / FADE_NANOS).coerceIn(0f, 1f)
    if (level <= 0f) return
    val strength = (p.press * 5f).coerceAtMost(1.5f) * level
    val centre = Offset(s.x, s.y)
    val r = 90.dp.toPx() * (0.8f + 0.5f * (age / 1e9f).coerceAtMost(0.8f))
    val shift = if (p.night) NIGHT_SHIFT else DAY_SHIFT
    fun a(v: Float) = (v * strength).coerceIn(0f, 1f)
    drawCircle(
        Brush.radialGradient(
            0f to shift.copy(alpha = a(0.38f)), 0.45f to shift.copy(alpha = a(0.22f)), 1f to shift.copy(alpha = 0f),
            center = centre, radius = r * 1.6f,
        ),
        radius = r * 1.6f, center = centre,
    )
    drawCircle(
        Brush.radialGradient(0f to p.ink.copy(alpha = a(0.22f)), 1f to p.ink.copy(alpha = 0f), center = centre, radius = r * 0.7f),
        radius = r * 0.7f, center = centre,
    )
    // One ring, spreading once.
    val k = age.toFloat() / WAVE_NANOS
    if (k in 0f..1f) {
        val band = 14.dp.toPx()
        val rr = r * 0.35f + k * r * 1.7f
        val outer = rr + band
        val inner = (rr - band).coerceAtLeast(0f) / outer
        drawCircle(
            Brush.radialGradient(
                inner to p.ink.copy(alpha = 0f), (rr / outer) to p.ink.copy(alpha = a(0.3f * (1f - k))), 1f to p.ink.copy(alpha = 0f),
                center = centre, radius = outer,
            ),
            radius = outer, center = centre,
        )
    }
}
