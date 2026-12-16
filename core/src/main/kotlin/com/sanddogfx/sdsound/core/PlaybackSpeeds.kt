package com.sanddogfx.sdsound.core

object PlaybackSpeeds {
    const val MIN = 0.5f
    const val MAX = 3.0f
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.1f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)

    fun clamp(speed: Float): Float = speed.coerceIn(MIN, MAX)

    /** Next/previous step for +/- buttons, 0.05 granularity. */
    fun step(speed: Float, up: Boolean): Float {
        val raw = if (up) speed + 0.05f else speed - 0.05f
        return clamp(Math.round(raw * 20f) / 20f)
    }

    fun label(speed: Float): String {
        val rounded = Math.round(speed * 100f) / 100f
        val text = if (rounded == rounded.toInt().toFloat()) rounded.toInt().toString() + ".0"
        else rounded.toString().trimEnd('0')
        return text + "×"
    }
}
