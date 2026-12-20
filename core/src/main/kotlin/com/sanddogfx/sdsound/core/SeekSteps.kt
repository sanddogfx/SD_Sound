package com.sanddogfx.sdsound.core

object SeekSteps {
    const val SHORT_MS = 10_000L
    const val LONG_MS = 30_000L

    /** New position after seeking by [deltaMs], kept inside the file. */
    fun target(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
        val t = (positionMs + deltaMs).coerceAtLeast(0L)
        return if (durationMs > 0) t.coerceAtMost(durationMs) else t
    }
}

/**
 * Fine scrubbing on the timeline: the further the finger goes down from the line,
 * the slower the knob follows it (like iOS). Up or level with the line = normal speed.
 */
object FineScrub {
    /** Distance (dp) below the line for each next level. */
    const val STEP_DP = 40f

    /** Slow-down factors: 1 (normal), then ×2, ×4, ×8, ×16. */
    val FACTORS = intArrayOf(1, 2, 4, 8, 16)

    /** Factor for a finger [belowDp] dp below the line (negative = above). */
    fun factor(belowDp: Float): Int {
        if (belowDp < STEP_DP) return 1
        val level = (belowDp / STEP_DP).toInt().coerceAtMost(FACTORS.size - 1)
        return FACTORS[level]
    }

    /** New fraction (0..1) after the finger moved [dxPx] sideways on a line [widthPx] wide. */
    fun move(fraction: Float, dxPx: Float, widthPx: Float, factor: Int): Float {
        if (widthPx <= 0f) return fraction
        return (fraction + dxPx / widthPx / factor).coerceIn(0f, 1f)
    }
}

/**
 * Holding −30/−10/+10/+30: after [START_MS] the player keeps seeking every [TICK_MS],
 * and each step grows the longer the button is held.
 */
object HoldSeek {
    const val START_MS = 400L
    const val TICK_MS = 250L

    /** Step for a button of [baseMs] after it has been repeating for [heldMs]. */
    fun step(baseMs: Long, heldMs: Long): Long = baseMs * multiplier(heldMs)

    fun multiplier(heldMs: Long): Int = when {
        heldMs < 1_500 -> 1
        heldMs < 3_000 -> 2
        heldMs < 5_000 -> 4
        else -> 8
    }
}
