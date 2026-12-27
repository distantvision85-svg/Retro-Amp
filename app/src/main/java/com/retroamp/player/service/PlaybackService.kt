package com.retroamp.player.service

import android.util.Log
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.retroamp.player.MainActivity
import com.retroamp.player.data.RetroAmpPrefs
import java.util.Random

class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    private var codecReclaimRetries = 0
    private var lastCodecReclaimMs = 0L
    private val recoveryHandler = Handler(Looper.getMainLooper())

    private val servicePlayerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            codecReclaimRetries = 0
            updateWakeModeForItem(mediaItem)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                codecReclaimRetries = 0
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastCodecReclaimMs > 30_000L) {
                    codecReclaimRetries = 0
                }
                if (codecReclaimRetries < 3) {
                    codecReclaimRetries++
                    lastCodecReclaimMs = now
                    val p = exoPlayer ?: return
                    val savedPos = p.currentPosition.coerceAtLeast(0L)
                    val shouldPlay = p.playWhenReady
                    Log.w("PlaybackService", "Decoder resources reclaimed; auto-recovering (attempt $codecReclaimRetries) at ${savedPos}ms")
                    recoveryHandler.removeCallbacksAndMessages(null)
                    recoveryHandler.postDelayed({
                        val player = exoPlayer ?: return@postDelayed
                        try {
                            player.prepare()
                            if (savedPos > 0L) {
                                player.seekTo(savedPos)
                            }
                            if (shouldPlay) {
                                player.play()
                            }
                        } catch (e: Exception) {
                            Log.w("PlaybackService", "Codec reclaim recovery failed: ${e.message}")
                        }
                    }, 300L)
                }
            }
        }
    }

    private fun updateWakeModeForItem(mediaItem: MediaItem?) {
        val player = exoPlayer ?: return
        val scheme = mediaItem?.localConfiguration?.uri?.scheme?.lowercase()
        val mode = if (scheme == "http" || scheme == "https") C.WAKE_MODE_NETWORK else C.WAKE_MODE_LOCAL
        player.setWakeMode(mode)
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setNotificationId(NOTIF_ID)
                .setChannelId(CHANNEL_ID)
                .build()
        )

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(AudioEqController.audioProcessor))
                    .build()
            }
        }

        renderersFactory.setEnableDecoderFallback(true)

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        // Default to continuous playlist looping; user's REP button toggles single-track repeat
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.addListener(servicePlayerListener)
        exoPlayer = player
        activePlayerRef = player
        activeServiceRef = this

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionPendingIntent)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_SHUTDOWN_APP) {
            performFullShutdown()
            return START_NOT_STICKY
        }
        super.onStartCommand(intent, flags, startId)
        return START_NOT_STICKY
    }

    internal fun performFullShutdown() {
        cancelSleepTimer()
        recoveryHandler.removeCallbacksAndMessages(null)
        try {
            exoPlayer?.let { p ->
                p.removeListener(servicePlayerListener)
                p.playWhenReady = false
                p.pause()
                p.stop()
                p.clearMediaItems()
                p.setWakeMode(C.WAKE_MODE_NONE)
            }
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        try {
            AudioVisAnalyzer.reset()
            AudioEqController.release()
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        try {
            mediaSession?.run {
                release()
            }
            mediaSession = null
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        try {
            exoPlayer?.release()
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        if (activePlayerRef === exoPlayer) {
            activePlayerRef = null
        }
        exoPlayer = null
        if (activeServiceRef === this) {
            activeServiceRef = null
        }
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_ID)
            nm.cancelAll()
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        stopSelf()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep background playback alive when actively playing; stop cleanly when idle/paused
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        cancelSleepTimer()
        recoveryHandler.removeCallbacksAndMessages(null)
        if (activeServiceRef === this) {
            activeServiceRef = null
        }
        if (activePlayerRef === exoPlayer) {
            activePlayerRef = null
        }
        try {
            exoPlayer?.removeListener(servicePlayerListener)
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        try {
            AudioVisAnalyzer.reset()
            AudioEqController.release()
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        try {
            mediaSession?.run {
                release()
            }
            mediaSession = null
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        try {
            exoPlayer?.release()
        } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        exoPlayer = null
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Retro-Amp Playback",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps Retro-Amp audio active in the background and with screen off"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    companion object {
        const val ACTION_SHUTDOWN_APP = "com.retroamp.player.ACTION_SHUTDOWN_APP"
        private const val CHANNEL_ID = "retro_amp_playback_channel"
        private const val NOTIF_ID = 1001

        fun shutdownNow(context: Context) {
            cancelSleepTimer()
            val svc = activeServiceRef
            if (svc != null) {
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    svc.performFullShutdown()
                } else {
                    Handler(Looper.getMainLooper()).post { svc.performFullShutdown() }
                }
            } else {
                activePlayerRef?.let { p ->
                    try {
                        Handler(p.applicationLooper).post {
                            try {
                                p.playWhenReady = false
                                p.stop()
                                p.clearMediaItems()
                            } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
                        }
                    } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
                }
            }
            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIF_ID)
                nm.cancelAll()
            } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
            try {
                context.stopService(Intent(context, PlaybackService::class.java))
            } catch (e: Exception) { Log.w("PlaybackService", "Ignored non-fatal error: ${e.message}") }
        }

        @Volatile
        private var activeServiceRef: PlaybackService? = null

        @Volatile
        private var activePlayerRef: ExoPlayer? = null

        private val sleepHandler = Handler(Looper.getMainLooper())
        @Volatile
        private var sleepDeadlineElapsedMs: Long = 0L
        private val sleepExpireRunnable: Runnable = object : Runnable {
            override fun run() {
                val deadline = sleepDeadlineElapsedMs
                if (deadline <= 0L) return
                val remMs = deadline - SystemClock.elapsedRealtime()
                if (remMs <= 250L) {
                    sleepDeadlineElapsedMs = 0L
                    val player = activePlayerRef
                    if (player != null) {
                        Handler(player.applicationLooper).post {
                            player.pause()
                        }
                    }
                } else {
                    // Re-check in <= 30s slices against monotonic elapsedRealtime to avoid uptimeMillis drift
                    sleepHandler.postDelayed(this, remMs.coerceAtMost(30_000L))
                }
            }
        }

        fun setSleepTimerMinutes(minutes: Int) {
            sleepHandler.removeCallbacks(sleepExpireRunnable)
            if (minutes <= 0) {
                sleepDeadlineElapsedMs = 0L
                return
            }
            val delayMs = minutes.toLong() * 60_000L
            sleepDeadlineElapsedMs = SystemClock.elapsedRealtime() + delayMs
            sleepHandler.postDelayed(sleepExpireRunnable, delayMs.coerceAtMost(30_000L))
        }

        fun cancelSleepTimer() {
            sleepHandler.removeCallbacks(sleepExpireRunnable)
            sleepDeadlineElapsedMs = 0L
        }

        fun getSleepTimerRemainingSec(): Int {
            val deadline = sleepDeadlineElapsedMs
            if (deadline <= 0L) return 0
            val remMs = deadline - SystemClock.elapsedRealtime()
            return if (remMs <= 0L) 0 else ((remMs + 999L) / 1000L).toInt()
        }

        /**
         * Generates a fresh Fisher-Yates shuffle order on the active ExoPlayer,
         * pinning the currently playing track at index 0 so playback continues seamlessly.
         */
        @OptIn(UnstableApi::class)
        fun reshuffle(keepCurrentIndex: Int = -1) {
            val player = activePlayerRef ?: return
            Handler(player.applicationLooper).post {
                val count = player.mediaItemCount
                if (count <= 1) return@post
                val rng = Random(System.nanoTime())
                val pinned = if (keepCurrentIndex in 0 until count) {
                    keepCurrentIndex
                } else {
                    player.currentMediaItemIndex.takeIf { it in 0 until count } ?: -1
                }
                val others = (0 until count).filter { it != pinned }.toMutableList()
                for (i in others.lastIndex downTo 1) {
                    val j = rng.nextInt(i + 1)
                    val tmp = others[i]
                    others[i] = others[j]
                    others[j] = tmp
                }
                val order = if (pinned >= 0) {
                    IntArray(count) { idx -> if (idx == 0) pinned else others[idx - 1] }
                } else {
                    others.toIntArray()
                }
                player.setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(order, rng.nextLong()))
            }
        }
    }
}
