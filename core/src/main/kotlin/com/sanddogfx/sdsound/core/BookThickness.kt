package com.sanddogfx.sdsound.core

/**
 * "Thickness" of a book: lines like the edges of pages drawn beside the cover.
 * A short file is flat; longer books get more lines, growing step by step: 1, 5 and 12 hours, at most three lines (more looked too thick).
 */
object BookThickness {
    private const val HOUR = 3_600_000L

    /** Hours from which each next page line appears. */
    val thresholdsHours = listOf(1, 5, 12)

    val maxPages: Int get() = thresholdsHours.size

    /** How many page lines a book of [totalMs] gets, 0..[maxPages]. */
    fun pages(totalMs: Long): Int = thresholdsHours.count { totalMs >= it * HOUR }

    /**
     * Length of the whole book when only the current file's length is known: a book of [count] files
     * is about [count] times its current chapter. A single file is just itself.
     */
    fun estimateTotal(durationMs: Long, count: Int): Long =
        if (durationMs <= 0) 0 else durationMs * count.coerceAtLeast(1)
}
