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
