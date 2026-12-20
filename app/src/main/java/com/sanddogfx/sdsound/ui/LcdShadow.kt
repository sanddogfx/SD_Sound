package com.sanddogfx.sdsound.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * LCD look, like the screen of an old handheld console.
 *
 * Day: the dark crystals lie on a light backing and cast a shadow outwards. The content is drawn a
 * second time, shifted the way the user chose, as a film of ink whose opacity follows how "inky"
 * each pixel is. The film goes over the content, so it only shows on paper (ink over ink changes nothing).
 *
 * Night: the dark layer is on top and the light text shows through it, so the shadow falls inwards,
 * from the edge of the dark layer onto the light strokes. Same trick mirrored: the shifted copy is a
 * film of the background colour whose opacity follows how dark each pixel is, and it only shows on
 * the light strokes.
 *
 * One extra offscreen layer, redrawn only when the content redraws.
 */
@Composable
fun Modifier.lcdShadow(): Modifier {
    val p = palette
    if (p.shadow <= 0f) return this
    val paint = remember(p) { Paint().apply { colorFilter = ColorFilter.colorMatrix(shadowMatrix(p)) } }
    return drawWithContent {
        drawContent()
        val d = p.shadowOffset.dp.toPx()
        val a = Math.toRadians(p.shadowAngle.toDouble())
        translate((d * sin(a)).toFloat(), (-d * cos(a)).toFloat()) {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
                this@drawWithContent.drawContent()
                canvas.restore()
            }
        }
    }
}

private fun Color.luma() = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** The inner (night) shadow sits on thin light strokes, so it is drawn a bit stronger to read as clearly. */
private const val NIGHT_GAIN = 1.5f

/**
 * Day: each pixel becomes the ink colour with alpha = strength × (how far it is from paper towards ink).
 * Night: each pixel becomes the background colour with alpha = strength × (how far it is from ink towards paper).
 * Works on 0..255 channels; alpha uses the A column so transparent pixels stay transparent.
 */
private fun shadowMatrix(p: InkPalette): ColorMatrix {
    // "from" casts nothing, "to" casts the full shadow; the film is painted in the colour of "to".
    val from = if (p.night) p.ink else p.paper
    val to = if (p.night) p.paper else p.ink
    val fl = from.luma()
    val span = (to.luma() - fl).let { if (kotlin.math.abs(it) < 0.01f) 0.01f else it }
    val k = (if (p.night) (p.shadow * NIGHT_GAIN).coerceAtMost(1f) else p.shadow) / span
    return ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, to.red * 255f,
            0f, 0f, 0f, 0f, to.green * 255f,
            0f, 0f, 0f, 0f, to.blue * 255f,
            k * 0.2126f, k * 0.7152f, k * 0.0722f, -k * fl, 0f,
        ),
    )
}
