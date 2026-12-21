package com.sanddogfx.sdsound.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.sanddogfx.sdsound.MainActivity
import com.sanddogfx.sdsound.R
import com.sanddogfx.sdsound.container
import com.sanddogfx.sdsound.core.LastSession
import com.sanddogfx.sdsound.core.QueueItem
import com.sanddogfx.sdsound.core.SeekSteps
import com.sanddogfx.sdsound.core.SleepTimer
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

/**
 * Background playback. The service only lives while there is something to play;
 * it does no polling except a cheap position save every 15 s while audio is playing.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val scope = MainScope()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var sleepTimer: SleepTimer
    private var sleepEndOfTrack = false

    private val saveTick = object : Runnable {
        override fun run() {
            saveCurrentPosition()
            handler.postDelayed(this, SAVE_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val c = container
        // Podcast links often hop between http and https (trackers, CDNs), so allow that.
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("Vodhuk-Android")
            .setAllowCrossProtocolRedirects(true)
        // DefaultDataSource reads files from folders (content://, file://) and hands web addresses to [http].
        // Passing [http] alone made every file from a folder fail to play.
        val dataSource = DefaultDataSource.Factory(this, http)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones are unplugged
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(SeekSteps.SHORT_MS)
            .setSeekForwardIncrementMs(SeekSteps.LONG_MS)
            .build()
        player.playbackParameters = PlaybackParameters(c.settings.settings.value.speed)
        player.addListener(playerListener)

        sleepTimer = SleepTimer(
            scope = scope,
            now = { System.currentTimeMillis() },
            onVolume = { player.volume = it },
            onExpire = { player.pause() },
        )

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val back = CommandButton.Builder(CommandButton.ICON_SKIP_BACK_10)
            .setDisplayName(getString(R.string.rewind_10))
            .setSessionCommand(SessionCommand(ACTION_BACK, Bundle.EMPTY))
            .build()
        val forward = CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_30)
            .setDisplayName(getString(R.string.forward_30))
            .setSessionCommand(SessionCommand(ACTION_FORWARD, Bundle.EMPTY))
            .build()

        @Suppress("DEPRECATION")
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(SessionCallback())
            .setCustomLayout(ImmutableList.of(back, forward))
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /**
     * The user swiped the app away from recents: stop playing, remember the place, drop the notification.
     * (Minimising or a dark screen never gets here, so background playback is unaffected.)
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        handler.removeCallbacks(saveTick)
        saveCurrentPosition()
        pauseAllPlayersAndStopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(saveTick)
        saveCurrentPosition()
        sleepTimer.cancel()
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private fun saveCurrentPosition() {
        if (!::player.isInitialized) return
        val item = player.currentMediaItem ?: return
        // A file that failed to load reports position 0; saving it would wipe the remembered place.
        if (player.playerError != null || player.playbackState == Player.STATE_IDLE) return
        val c = container
        c.positions.save(item.mediaId, player.currentPosition, player.duration.coerceAtLeast(0))
        c.history.record(item.mediaId, item.title(), player.currentPosition, player.duration.coerceAtLeast(0))
        val items = (0 until player.mediaItemCount).map {
            val mi = player.getMediaItemAt(it)
            QueueItem(mi.mediaId, mi.mediaMetadata.title?.toString().orEmpty())
        }
        c.positions.saveSession(LastSession(items, player.currentMediaItemIndex))
    }

    private fun publishSleepState() {
        val extras = Bundle()
        sleepTimer.endsAt.value?.let { extras.putLong(SessionCommands.EXTRA_SLEEP_ENDS_AT, it) }
        if (sleepEndOfTrack) extras.putBoolean(SessionCommands.EXTRA_SLEEP_END_OF_TRACK, true)
        session?.setSessionExtras(extras)
    }

    private fun setSleep(minutes: Int) {
        when (minutes) {
            SessionCommands.SLEEP_OFF -> {
                sleepTimer.cancel()
                sleepEndOfTrack = false
            }
            SessionCommands.SLEEP_END_OF_TRACK -> {
                sleepTimer.cancel()
                sleepEndOfTrack = true
            }
            SessionCommands.SLEEP_ADD_5 -> {
                sleepEndOfTrack = false
                sleepTimer.extend(5 * 60_000L)
            }
            else -> {
                sleepEndOfTrack = false
                sleepTimer.start(minutes * 60_000L)
            }
        }
        player.pauseAtEndOfMediaItems = sleepEndOfTrack
        publishSleepState()
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            handler.removeCallbacks(saveTick)
            if (isPlaying) {
                player.currentMediaItem?.let { container.history.started(it.mediaId, it.title()) }
                handler.postDelayed(saveTick, SAVE_INTERVAL_MS)
            } else saveCurrentPosition()
            if (!isPlaying && sleepTimer.endsAt.value == null && sleepEndOfTrack &&
                player.playbackState != Player.STATE_BUFFERING
            ) {
                // "End of track" timer did its job.
                sleepEndOfTrack = false
                player.pauseAtEndOfMediaItems = false
                publishSleepState()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val oldItem = oldPosition.mediaItem ?: return
            // Compare by file, not by index: opening another single file keeps index 0.
            if (oldItem.mediaId == newPosition.mediaItem?.mediaId) return
            val positions = container.positions
            val history = container.history
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                positions.clear(oldItem.mediaId) // finished
                history.ended(oldItem.mediaId, oldItem.title())
            } else {
                positions.save(oldItem.mediaId, oldPosition.positionMs, 0)
                history.record(oldItem.mediaId, oldItem.title(), oldPosition.positionMs, 0)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (mediaItem == null) return
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) return
            // Resume where the user stopped last time in this file.
            val saved = container.positions.get(mediaItem.mediaId)
            if (saved > 0) player.seekTo(saved)
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            container.settings.update { it.copy(speed = playbackParameters.speed) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                player.currentMediaItem?.let {
                    container.positions.clear(it.mediaId)
                    container.history.ended(it.mediaId, it.title())
                }
            }
        }
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommands.sleep)
                .add(SessionCommands.seekBy)
                .add(SessionCommand(ACTION_BACK, Bundle.EMPTY))
                .add(SessionCommand(ACTION_FORWARD, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
            publishSleepState()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                SessionCommands.ACTION_SLEEP -> setSleep(args.getInt(SessionCommands.ARG_MINUTES))
                SessionCommands.ACTION_SEEK_BY -> seekBy(args.getLong(SessionCommands.ARG_DELTA_MS))
                ACTION_BACK -> seekBy(-SeekSteps.SHORT_MS)
                ACTION_FORWARD -> seekBy(SeekSteps.LONG_MS)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        /** Items from the UI carry the file URI in mediaId; rebuild the playable item here. */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                val uri = item.requestMetadata.mediaUri ?: Uri.parse(item.mediaId)
                item.buildUpon().setUri(uri).build()
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }

    private fun seekBy(deltaMs: Long) {
        player.seekTo(SeekSteps.target(player.currentPosition, deltaMs, player.duration.coerceAtLeast(0)))
    }

    private fun MediaItem.title(): String = mediaMetadata.title?.toString().orEmpty()

    companion object {
        private const val SAVE_INTERVAL_MS = 15_000L
        private const val ACTION_BACK = "sd.back10"
        private const val ACTION_FORWARD = "sd.fwd30"
    }
}
