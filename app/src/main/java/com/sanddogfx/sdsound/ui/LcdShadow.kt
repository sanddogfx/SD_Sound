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
 * LCD look, like the screen of an old handheld console: the liquid crystals cast a faint
 * shadow on the backing. The content is drawn a second time, shifted the way the user chose, as a
 * film of ink whose opacity follows how "inky" each pixel is: paper casts nothing, ink casts
 * [InkPalette.shadow]. The film goes over the content, so it only shows on paper (ink over
 * ink changes nothing), and the screen's paper backgrounds need no changes.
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

/**
 * Turns each pixel into the ink colour with alpha = strength × (how far it is from paper towards ink).
 * Works on 0..255 channels; alpha uses the A column so transparent pixels stay transparent.
 */
private fun shadowMatrix(p: InkPalette): ColorMatrix {
    val pl = p.paper.luma()
    val span = (p.ink.luma() - pl).let { if (kotlin.math.abs(it) < 0.01f) 0.01f else it }
    val k = p.shadow / span
    return ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, p.ink.red * 255f,
            0f, 0f, 0f, 0f, p.ink.green * 255f,
            0f, 0f, 0f, 0f, p.ink.blue * 255f,
            k * 0.2126f, k * 0.7152f, k * 0.0722f, -k * pl, 0f,
        ),
    )
}
