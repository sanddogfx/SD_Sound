package com.sanddogfx.sdsound.core

object TimeFormat {
    /** 65_000 -> "1:05", 3_725_000 -> "1:02:05". */
    fun format(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
