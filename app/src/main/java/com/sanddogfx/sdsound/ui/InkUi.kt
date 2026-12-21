package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.sanddogfx.sdsound.library.CoverLoader
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/** Outlined button: paper background, ink border. [strong] makes the border thicker (main action). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InkButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    shape: Shape = RoundedCornerShape(14.dp),
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val p = palette
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .border(if (strong) 2.5.dp else 1.5.dp, p.ink, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, role = Role.Button)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun InkDivider(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 1.dp, color = palette.ink)

/** Small uppercase label above a group. */
@Composable
fun InkSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        color = palette.ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Big screen title (Library, Bookmarks, Settings). */
@Composable
fun InkScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = palette.ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Slider in the e-ink style: a thin ink line, a thick ink line up to the value and a round ink knob.
 * [markers] (0..1) are drawn as rings on the line (bookmarks).
 * [bubble] is shown above the knob while it is dragged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InkSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    knob: Dp = 24.dp,
    markers: List<Float> = emptyList(),
    contentDescription: String? = null,
    bubble: (@Composable () -> Unit)? = null,
) {
    val p = palette
    val interaction = remember { MutableInteractionSource() }
    val dragged by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
            interactionSource = interaction,
            colors = SliderDefaults.colors(thumbColor = p.ink, activeTrackColor = p.ink, inactiveTrackColor = p.ink),
            modifier = Modifier.fillMaxWidth().then(
                if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier,
            ),
            thumb = {
                Box(
                    Modifier.size(knob + 8.dp).background(p.paper, CircleShape).padding(4.dp)
                        .background(p.ink, CircleShape),
                )
            },
            track = {
                Canvas(Modifier.fillMaxWidth().height(32.dp)) {
                    val y = size.height / 2f
                    val x = size.width * fraction
                    drawLine(p.ink, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(p.ink, Offset(0f, y), Offset(x, y), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                    val r = 6.dp.toPx()
                    markers.forEach { m ->
                        val c = Offset(size.width * m.coerceIn(0f, 1f), y)
                        drawCircle(p.paper, radius = r, center = c)
                        drawCircle(p.ink, radius = r - 1.25.dp.toPx(), center = c, style = Stroke(width = 2.5.dp.toPx()))
                    }
                }
            },
        )
        if (bubble != null && (dragged || pressed)) {
            val knobPx = with(LocalDensity.current) { (knob + 8.dp).toPx() }
            val centerX = knobPx / 2f + (widthPx - knobPx) * fraction
            Box(
                Modifier
                    .zIndex(2f)
                    .layout { measurable, c ->
                        val placeable = measurable.measure(c.copy(minWidth = 0, minHeight = 0))
                        layout(0, 0) {
                            val x = (centerX - placeable.width / 2f).roundToInt().coerceIn(0, (widthPx - placeable.width).coerceAtLeast(0))
                            placeable.place(x, -placeable.height - 6.dp.roundToPx())
                        }
                    }
                    .background(p.paper, RoundedCornerShape(12.dp))
                    .border(2.dp, p.ink, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) { bubble() }
        }
    }
}

/**
 * Cover picture. Real covers are shown in shades between the two colours: the darkest parts in the
 * dark one (ink by day, the background at night) and the lightest in the light one, so the picture
 * takes on the backlight tint. Without a cover we draw a two-colour placeholder with the title.
 *
 * [pages] adds that many "page edge" lines down-right of the cover, like the side of a thick book.
 * They are separate strokes with a gap: they never touch the cover's outline and their ends stop
 * short of the edges. The composable then takes [size] plus [pageRoom] for them.
 */
@Composable
fun InkCover(bitmap: ImageBitmap?, title: String, size: Dp, modifier: Modifier = Modifier, pages: Int = 0) {
    val p = palette
    // Small thumbnails get smaller corners.
    val corner = minOf(CoverCorner, size / 5)
    val shape = RoundedCornerShape(corner)
    val extra = pageRoom(pages)
    Box(modifier.size(size + extra)) {
        if (pages > 0) {
            Canvas(Modifier.matchParentSize()) {
                val s = size.toPx()
                val step = PageStep.toPx()
                val sw = 1.5.dp.toPx()
                val c = corner.toPx()
                // Free ends: each line stops a little before the cover's far corners, and starts a bit lower
                // the further out it is, so it never touches the cover's outline.
                val start = 6.dp.toPx()
                for (i in 1..pages) {
                    val d = i * step
                    val r = c + d // concentric with the cover's corner
                    val path = Path().apply {
                        moveTo(s + d, d + start)
                        lineTo(s + d, s - c)
                        arcTo(Rect(s - c - r, s - c - r, s - c + r, s - c + r), 0f, 90f, false)
                        lineTo(d + start, s + d)
                    }
                    drawPath(path, p.ink, style = Stroke(width = sw, cap = StrokeCap.Round))
                }
            }
        }
        if (bitmap != null) {
            val dark = if (p.night) p.paper else p.ink
            val light = if (p.night) p.ink else p.paper
            val tint = remember(dark, light) { ColorFilter.colorMatrix(ColorMatrix(coverMatrix(dark, light))) }
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = tint,
                modifier = Modifier.size(size).clip(shape).border(1.5.dp, p.ink, shape),
            )
        } else {
            Box(Modifier.size(size).clip(shape).background(p.ink)) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = this.size.width
                    drawCircle(p.paper, radius = w * 0.39f, center = Offset(w * 0.83f, w * 0.83f), style = Stroke(width = (w / 60f).coerceAtLeast(2f)))
                    drawCircle(p.paper, radius = w * 0.25f, center = Offset(w * 0.83f, w * 0.83f))
                }
                Column(Modifier.padding(size / 12)) {
                    Text(
                        title.uppercase(),
                        color = p.paper,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value / 11f).sp,
                        lineHeight = (size.value / 9.5f).sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** A podcast cover from the web, in the same tones as other covers; the placeholder shows while it loads or when there is none. */
@Composable
fun WebCover(url: String, size: Dp, modifier: Modifier = Modifier, title: String = "") {
    val context = LocalContext.current
    val preview = LocalWebCoverPreview.current
    val bitmap by produceState<ImageBitmap?>(preview, url) {
        value = preview ?: if (url.isBlank()) null else CoverLoader.get(context).loadUrl(url)?.asImageBitmap()
    }
    InkCover(bitmap, title, size, modifier)
}

/** Screenshot tests have no network: they put a picture here to stand in for downloaded covers. */
val LocalWebCoverPreview = compositionLocalOf<ImageBitmap?> { null }

private val CoverCorner = 10.dp
private val PageStep = 4.5.dp

/** Space the page lines of [pages] take right of and below the cover. */
fun pageRoom(pages: Int): Dp = PageStep * pages.coerceAtLeast(0) + if (pages > 0) 1.dp else 0.dp

/**
 * Colour matrix that turns a picture into shades between [dark] and [light]:
 * brightness (Rec. 709 luma) 0 gives [dark], 1 gives [light].
 */
internal fun coverMatrix(dark: Color, light: Color): FloatArray {
    fun row(d: Float, l: Float): FloatArray {
        val k = l - d
        return floatArrayOf(0.2126f * k, 0.7152f * k, 0.0722f * k, 0f, d * 255f)
    }
    return row(dark.red, light.red) + row(dark.green, light.green) + row(dark.blue, light.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f)
}
