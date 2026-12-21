package com.sanddogfx.sdsound.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.core.InkColors

/**
 * Electronic-ink look: the whole app uses exactly two colours, [paper] and [ink].
 * There are no greys and no transparency; hierarchy comes from size, weight and outlines.
 */
@Immutable
data class InkPalette(
    val paper: Color,
    val ink: Color,
    val night: Boolean,
    val dim: Float = 1f,
    /** LCD shadow strength 0..1; 0 turns it off. */
    val shadow: Float = 0f,
    /** LCD shadow shift, in dp. */
    val shadowOffset: Float = 3f,
    /** Direction the shadow falls, degrees clockwise from straight up (135 = down-right). */
    val shadowAngle: Int = 135,
    /** Alpha of the press ripple, 0..1 (Material's own default is 0.10); 0 = no ripple. */
    val press: Float = 0.10f,
)

val LocalInk = staticCompositionLocalOf { InkPalette(Color(0xFFF2F2F2), Color(InkColors.DAY_INK), false) }

/** Shortcut for the two colours inside composables. */
val palette: InkPalette @Composable get() = LocalInk.current

val Golos = FontFamily(
    Font(R.font.golos_text_regular, FontWeight.Normal),
    Font(R.font.golos_text_medium, FontWeight.Medium),
    Font(R.font.golos_text_semibold, FontWeight.SemiBold),
    Font(R.font.golos_text_bold, FontWeight.Bold),
)

/** Digits of equal width, so running time does not jump. */
val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

/** The current text style with equal-width digits. */
val tabular: TextStyle @Composable get() = LocalTextStyle.current.merge(TabularNumbers)

private val AppTypography: Typography = Typography().let { t ->
    fun TextStyle.g() = copy(fontFamily = Golos)
    Typography(
        displayLarge = t.displayLarge.g(),
        displayMedium = t.displayMedium.g(),
        displaySmall = t.displaySmall.g(),
        headlineLarge = t.headlineLarge.g(),
        headlineMedium = t.headlineMedium.g(),
        headlineSmall = t.headlineSmall.g(),
        titleLarge = t.titleLarge.g(),
        titleMedium = t.titleMedium.g(),
        titleSmall = t.titleSmall.g(),
        bodyLarge = t.bodyLarge.g(),
        bodyMedium = t.bodyMedium.g(),
        bodySmall = t.bodySmall.g(),
        labelLarge = t.labelLarge.g(),
        labelMedium = t.labelMedium.g(),
        labelSmall = t.labelSmall.g(),
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
)

private fun twoColourScheme(p: InkPalette): ColorScheme {
    val paper = p.paper
    val ink = p.ink
    val base = if (p.night) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = ink, onPrimary = paper,
        primaryContainer = paper, onPrimaryContainer = ink,
        inversePrimary = paper,
        secondary = ink, onSecondary = paper,
        secondaryContainer = paper, onSecondaryContainer = ink,
        tertiary = ink, onTertiary = paper,
        tertiaryContainer = paper, onTertiaryContainer = ink,
        background = paper, onBackground = ink,
        surface = paper, onSurface = ink,
        surfaceVariant = paper, onSurfaceVariant = ink,
        surfaceTint = paper,
        inverseSurface = ink, inverseOnSurface = paper,
        error = ink, onError = paper,
        errorContainer = paper, onErrorContainer = ink,
        outline = ink, outlineVariant = ink,
        surfaceBright = paper, surfaceDim = paper,
        surfaceContainer = paper, surfaceContainerHigh = paper, surfaceContainerHighest = paper,
        surfaceContainerLow = paper, surfaceContainerLowest = paper,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SdTheme(
    night: Boolean,
    hue: Int = 40,
    saturation: Int = 0,
    brightness: Int = -1,
    inkTint: Int = InkColors.DEFAULT_INK_TINT,
    /** LCD shadow strength in percent, 0 = off. */
    shadow: Int = 0,
    shadowOffset: Int = 3,
    shadowAngle: Int = 135,
    /** Press ripple strength in percent (10 = Material's default), 0 = off. */
    press: Int = 10,
    content: @Composable () -> Unit,
) {
    val palette = remember(night, hue, saturation, brightness, inkTint, shadow, shadowOffset, shadowAngle, press) {
        InkPalette(
            paper = Color(InkColors.dim(InkColors.paper(night, hue, saturation, inkTint), brightness)),
            ink = Color(InkColors.dim(InkColors.ink(night, hue, saturation, inkTint), brightness)),
            night = night,
            dim = if (brightness < 0) 1f else brightness.coerceIn(InkColors.MIN_BRIGHTNESS, 100) / 100f,
            shadow = shadow.coerceIn(0, 100) / 100f,
            shadowOffset = shadowOffset.toFloat(),
            shadowAngle = shadowAngle,
            press = press.coerceIn(0, 100) / 100f,
        )
    }
    CompositionLocalProvider(LocalInk provides palette) {
        MaterialTheme(
            colorScheme = twoColourScheme(palette),
            typography = AppTypography,
            shapes = AppShapes,
        ) {
            // The usual Material ripple inside the control; Settings scales its strength (0 = no ripple).
            val a = palette.press
            val ripple = if (a <= 0f) null else RippleConfiguration(
                rippleAlpha = RippleAlpha(draggedAlpha = a * 1.6f, focusedAlpha = a, hoveredAlpha = a * 0.8f, pressedAlpha = a),
            )
            CompositionLocalProvider(LocalRippleConfiguration provides ripple, LocalIndication provides InkRippleIndication, content = content)
        }
    }
}
