package com.sanddogfx.sdsound.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

/** Custom commands between the UI (MediaController) and [PlaybackService]. */
object SessionCommands {
    const val ACTION_SLEEP = "sd.sleep"
    const val ACTION_SEEK_BY = "sd.seek_by"

    /** Argument for [ACTION_SLEEP]: minutes; 0 = off, -1 = end of track, -5 = add 5 minutes. */
    const val ARG_MINUTES = "minutes"
    const val ARG_DELTA_MS = "delta_ms"

    const val SLEEP_OFF = 0
    const val SLEEP_END_OF_TRACK = -1
    const val SLEEP_ADD_5 = -5

    /** Session extras: wall clock time when the sleep timer fires (Long), or absent. */
    const val EXTRA_SLEEP_ENDS_AT = "sleep_ends_at"
    const val EXTRA_SLEEP_END_OF_TRACK = "sleep_eot"

    val sleep = SessionCommand(ACTION_SLEEP, Bundle.EMPTY)
    val seekBy = SessionCommand(ACTION_SEEK_BY, Bundle.EMPTY)

    fun sleepArgs(minutes: Int) = Bundle().apply { putInt(ARG_MINUTES, minutes) }
    fun seekArgs(deltaMs: Long) = Bundle().apply { putLong(ARG_DELTA_MS, deltaMs) }
}
