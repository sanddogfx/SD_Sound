package com.sanddogfx.sdsound.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The app is drawn in exactly two colours, like electronic ink: "paper" and "ink".
 * The user tints the backlight with a hue (0–360°) and saturation (0–100 %).
 * By day the paper is tinted; at night the ink (the light text) is tinted.
 */
object InkColors {
    const val DAY_INK: Int = 0xFF111111.toInt()
    const val NIGHT_PAPER: Int = 0xFF0D0D0D.toInt()

    fun paper(night: Boolean, hue: Int, saturation: Int): Int {
        if (night) return NIGHT_PAPER
        val s = saturation.coerceIn(0, 100)
        return hsl(hue.toFloat(), s * 0.60f / 100f, (95f - s * 0.13f) / 100f)
    }

    fun ink(night: Boolean, hue: Int, saturation: Int): Int {
        if (!night) return DAY_INK
        val s = saturation.coerceIn(0, 100)
        return hsl(hue.toFloat(), s * 0.70f / 100f, (88f - s * 0.14f) / 100f)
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
