package com.sanddogfx.sdsound.core

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.roundToInt

/**
 * The app is drawn in exactly two colours, like electronic ink: "paper" and "ink".
 * The user tints the backlight with a hue (0–360°) and saturation (0–100 %).
 * By day the paper is tinted; at night the ink (the light text) is tinted.
 */
object InkColors {
    /** Untinted (saturation 0) dark colours. */
    const val DAY_INK: Int = 0xFF111111.toInt()
    const val NIGHT_PAPER: Int = 0xFF0D0D0D.toInt()

    /**
     * Saturation goes all the way to a pure colour. Lightness falls with saturation towards 50 %
     * (the most vivid), but never so low that the text loses contrast: dark hues such as blue
     * stay lighter than bright ones such as yellow.
     */
    fun paper(night: Boolean, hue: Int, saturation: Int, inkTint: Int = DEFAULT_INK_TINT): Int {
        if (night) return dark(hue, saturation, inkTint, base = 0.051f, light = tinted(hue, saturation, startLightness = 0.88f), fullTintContrast = CONTRAST_FULL_TINT_NIGHT)
        return tinted(hue, saturation, startLightness = 0.95f)
    }

    fun ink(night: Boolean, hue: Int, saturation: Int, inkTint: Int = DEFAULT_INK_TINT): Int {
        if (!night) return dark(hue, saturation, inkTint, base = 0.067f, light = tinted(hue, saturation, startLightness = 0.95f), fullTintContrast = CONTRAST_FULL_TINT_DAY)
        return tinted(hue, saturation, startLightness = 0.88f)
    }

    /** How strongly the dark colour takes the hue, 0..100 (0 = neutral black). */
    const val DEFAULT_INK_TINT = 50

    /** Contrast the dark colour keeps against the light one when it is barely tinted. */
    private const val CONTRAST_UNTINTED = 7f

    /**
     * Contrast at full tint. By day the ink may then be a clearly coloured, fairly light tone (3:1 is
     * the WCAG bar for large text; small text reads weaker, which is the price of a strong effect).
     * At night the dark colour is the whole screen background, so the floor is milder: a darker
     * background is easier on the eyes and on an OLED battery.
     */
    private const val CONTRAST_FULL_TINT_DAY = 3f
    private const val CONTRAST_FULL_TINT_NIGHT = 4f

    /** Up to this tint level the contrast floor falls gently; above it, it falls faster towards the full-tint value. */
    private const val TINT_KNEE = 0.5f

    /**
     * The dark colour (ink by day, background at night) in the backlight's hue, like the crystals of
     * an old handheld LCD: with orange paper the text is a dark brown-orange, not black. The crystals are
     * black lit by the same backlight, so the tint follows the paper: grey paper gives neutral ink,
     * the more colourful the paper, the more colourful the ink. [inkTint] sets how much the backlight
     * shows through: 0 is neutral black; 100 is a clearly coloured tone, as light as the contrast
     * allows (never below [fullTintContrast] against [light]).
     */
    private fun dark(hue: Int, saturation: Int, inkTint: Int, base: Float, light: Int, fullTintContrast: Float): Int {
        val t = inkTint.coerceIn(0, 100) / 100f * sqrt(saturation.coerceIn(0, 100) / 100f)
        if (t == 0f) return hsl(0f, 0f, base)
        val h = hue.toFloat()
        // Gentle slope up to the knee (so the lower half of the slider keeps its look), then faster to the full-tint floor.
        val beyond = ((t - TINT_KNEE) / (1f - TINT_KNEE)).coerceAtLeast(0f)
        val minContrast = CONTRAST_UNTINTED - 2.5f * t - (CONTRAST_UNTINTED - 2.5f - fullTintContrast) * beyond * beyond
        // Lightest allowed lightness for this hue and tint; contrast only drops as lightness grows.
        var lo = base
        var hi = 0.5f
        if (contrast(light, hsl(h, t, hi)) < minContrast) {
            repeat(20) {
                val mid = (lo + hi) / 2f
                if (contrast(light, hsl(h, t, mid)) >= minContrast) lo = mid else hi = mid
            }
            hi = lo
        }
        return hsl(h, t, base + (hi - base) * t.pow(0.7f))
    }

    /** WCAG contrast ratio of two opaque colours, 1..21. */
    fun contrast(a: Int, b: Int): Float {
        val x = luminance(a)
        val y = luminance(b)
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }

    /** Lowest relative luminance of the tinted colour: about 8:1 contrast against the near-black one. */
    private const val MIN_LUMINANCE = 0.40f

    private fun tinted(hue: Int, saturation: Int, startLightness: Float): Int {
        val s = saturation.coerceIn(0, 100) / 100f
        val h = hue.toFloat()
        val wanted = startLightness - (startLightness - 0.5f) * s
        // Smallest lightness (between 50 % and the start) that keeps enough luminance; it only grows with lightness.
        var lo = 0.5f
        var hi = startLightness
        if (luminance(hsl(h, s, lo)) < MIN_LUMINANCE) {
            repeat(20) {
                val mid = (lo + hi) / 2f
                if (luminance(hsl(h, s, mid)) >= MIN_LUMINANCE) hi = mid else lo = mid
            }
            lo = hi
        }
        return hsl(h, s, maxOf(wanted, lo))
    }

    /** WCAG relative luminance of an opaque ARGB colour, 0..1. */
    fun luminance(argb: Int): Float {
        fun lin(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return (0.2126 * lin(16) + 0.7152 * lin(8) + 0.0722 * lin(0)).toFloat()
    }

    /** Lowest backlight level the user can choose, so the text never disappears completely. */
    const val MIN_BRIGHTNESS = 20

    /**
     * Backlight level done by the app itself (not the system screen brightness):
     * both colours are darkened by the same factor. [brightness] is 0..100, or -1 for full.
     */
    fun dim(argb: Int, brightness: Int): Int {
        if (brightness < 0 || brightness >= 100) return argb
        val f = brightness.coerceAtLeast(MIN_BRIGHTNESS) / 100f
        fun ch(shift: Int) = (((argb shr shift) and 0xFF) * f).roundToInt().coerceIn(0, 255)
        return (argb and (0xFF shl 24)) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** HSL to opaque ARGB. h in degrees, s and l in 0..1. */
    fun hsl(h: Float, s: Float, l: Float): Int {
        val hh = ((h % 360f) + 360f) % 360f
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((hh / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            hh < 60f -> Triple(c, x, 0f)
            hh < 120f -> Triple(x, c, 0f)
            hh < 180f -> Triple(0f, c, x)
            hh < 240f -> Triple(0f, x, c)
            hh < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun ch(v: Float) = ((v + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }
}
