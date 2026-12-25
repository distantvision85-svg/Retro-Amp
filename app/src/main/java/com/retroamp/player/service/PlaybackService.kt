package com.retroamp.player.service

import com.retroamp.player.data.RetroAmpPrefs

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.MediaSession
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.retroamp.player.MainActivity
import java.util.Random

class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    private val servicePlayerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            BassHapticEngine.setPlaying(isPlaying)
            updateForegroundNotification()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            BassHapticEngine.attachAudioSession(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            updateForegroundNotification()
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        BassHapticEngine.init(
            this,
            RetroAmpPrefs.getBassHapticEnabled(this),
            RetroAmpPrefs.getBassHapticIntensity(this),
            RetroAmpPrefs.getBassHapticMode(this),
            RetroAmpPrefs.getBassHapticDelayMs(this),
            RetroAmpPrefs.getBassHapticResonance(this),
            RetroAmpPrefs.getBassHapticResonanceHz(this),
            RetroAmpPrefs.getBassHapticThudPunch(this),
            RetroAmpPrefs.getBassHapticNativeDsp(this)
        )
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

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        // Default to continuous playlist looping; user's REP button toggles single-track repeat
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.addListener(servicePlayerListener)
        exoPlayer = player
        activePlayerRef = player
        BassHapticEngine.attachAudioSession(player.audioSessionId)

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

        promoteToForeground("Retro-Amp Ready", false)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val p = exoPlayer
        when (intent?.action) {
            ACTION_PREV -> p?.let {
                if (it.currentPosition > 3000L) {
                    it.seekTo(0)
                } else if (it.hasPreviousMediaItem()) {
                    it.seekToPreviousMediaItem()
                } else {
                    it.seekTo(0)
                }
            }
            ACTION_TOGGLE_PLAY -> p?.let {
                if (it.isPlaying) it.pause() else it.play()
            }
            ACTION_NEXT -> p?.let {
                if (it.hasNextMediaItem()) {
                    it.seekToNextMediaItem()
                } else if (it.mediaItemCount > 0) {
                    it.seekToDefaultPosition(0)
                }
            }
        }
        updateForegroundNotification()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Stay running when screen is off, Back is pressed, or switching apps;
        // stop cleanly only when the user explicitly closes the app from Recents.
        mediaSession?.player?.stop()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (activePlayerRef === exoPlayer) {
            activePlayerRef = null
        }
        mediaSession?.player?.removeListener(servicePlayerListener)
        BassHapticEngine.release()
        AudioEqController.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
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

    private fun updateForegroundNotification() {
        val player = mediaSession?.player
        val title = player?.currentMediaItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
            ?: "Retro-Amp"
        val playing = player?.isPlaying == true
        promoteToForeground(title, playing)
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val i = Intent(this, PlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    @OptIn(UnstableApi::class)
    private fun promoteToForeground(title: String, isPlaying: Boolean) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            1,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val statusText = if (isPlaying) "Playing in background" else "Paused — tap to open"
        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (isPlaying) "Pause" else "Play"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(statusText)
            .setSmallIcon(playPauseIcon)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", actionPendingIntent(ACTION_PREV, 10))
            .addAction(playPauseIcon, playPauseLabel, actionPendingIntent(ACTION_TOGGLE_PLAY, 11))
            .addAction(android.R.drawable.ic_media_next, "Next", actionPendingIntent(ACTION_NEXT, 12))

        mediaSession?.let { session ->
            builder.setStyle(
                MediaStyleNotificationHelper.MediaStyle(session)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        }

        val notification: Notification = builder.build()

        try {
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIF_ID, notification, fgType)
        } catch (_: Exception) {
            // Safe fallback if OS background start restriction transiently blocks promotion
        }
    }

    companion object {
        private const val CHANNEL_ID = "retro_amp_playback_channel"
        private const val NOTIF_ID = 1001
        const val ACTION_PREV = "com.retroamp.player.ACTION_PREV"
        const val ACTION_TOGGLE_PLAY = "com.retroamp.player.ACTION_TOGGLE_PLAY"
        const val ACTION_NEXT = "com.retroamp.player.ACTION_NEXT"

        @Volatile
        private var activePlayerRef: ExoPlayer? = null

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
