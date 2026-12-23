package com.retroamp.player

import android.Manifest
import android.content.ComponentName
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.retroamp.player.data.ImportResult
import com.retroamp.player.data.LocalMediaDb
import com.retroamp.player.data.MediaImporter
import com.retroamp.player.data.Track
import com.retroamp.player.service.PlaybackService
import com.retroamp.player.ui.WinampScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var db: LocalMediaDb
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller by mutableStateOf<MediaController?>(null)

    private var tracks by mutableStateOf<List<Track>>(emptyList())
    private var currentIndex by mutableIntStateOf(-1)
    private var selectedIndex by mutableIntStateOf(-1)
    private var isPlaying by mutableStateOf(false)
    private var positionMs by mutableLongStateOf(0L)
    private var durationMs by mutableLongStateOf(0L)
    private var shuffleEnabled by mutableStateOf(false)
    private var repeatEnabled by mutableStateOf(false)
    private var showVideo by mutableStateOf(false)
    private var isImporting by mutableStateOf(false)
    private var pendingDeleteTrack by mutableStateOf<Track?>(null)

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            importSelectedFiles(uris)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncPlayerIndices(autoOpenVideo = true)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncPlayerIndices(autoOpenVideo = false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = LocalMediaDb(this)
        val stored = db.getAllTracks()
        val valid = mutableListOf<Track>()
        for (t in stored) {
            if (File(t.filePath).exists()) {
                valid.add(t)
            } else {
                db.deleteTrackByHash(t.sha256)
            }
        }
        tracks = valid

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            LaunchedEffect(controller, isPlaying) {
                while (true) {
                    val c = controller
                    if (c != null) {
                        positionMs = c.currentPosition.coerceAtLeast(0L)
                        durationMs = c.duration.coerceAtLeast(0L)
                        isPlaying = c.isPlaying
                    }
                    delay(350L)
                }
            }

            WinampScreen(
                tracks = tracks,
                currentIndex = currentIndex,
                selectedIndex = selectedIndex,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                shuffleEnabled = shuffleEnabled,
                repeatEnabled = repeatEnabled,
                showVideo = showVideo,
                isImporting = isImporting,
                pendingDeleteTrack = pendingDeleteTrack,
                player = controller,
                onSelectTrack = { idx -> selectedIndex = idx },
                onPlayTrack = { idx -> playAtIndex(idx) },
                onPrev = {
                    val c = controller ?: return@WinampScreen
                    if (c.hasPreviousMediaItem()) c.seekToPreviousMediaItem() else c.seekTo(0)
                },
                onPlay = {
                    val c = controller ?: return@WinampScreen
                    if (selectedIndex in tracks.indices && selectedIndex != currentIndex) {
                        playAtIndex(selectedIndex)
                    } else if (c.mediaItemCount == 0 && tracks.isNotEmpty()) {
                        playAtIndex(0)
                    } else {
                        c.play()
                    }
                },
                onPause = { controller?.pause() },
                onStop = {
                    controller?.let { c ->
                        c.pause()
                        c.seekTo(0)
                        positionMs = 0L
                    }
                },
                onNext = {
                    val c = controller ?: return@WinampScreen
                    if (c.hasNextMediaItem()) c.seekToNextMediaItem()
                },
                onSeek = { targetMs ->
                    controller?.seekTo(targetMs)
                    positionMs = targetMs
                },
                onToggleShuffle = {
                    shuffleEnabled = !shuffleEnabled
                    controller?.shuffleModeEnabled = shuffleEnabled
                },
                onToggleRepeat = {
                    repeatEnabled = !repeatEnabled
                    controller?.repeatMode = if (repeatEnabled) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
                },
                onToggleVideo = { showVideo = !showVideo },
                onAddFiles = {
                    if (!isImporting) {
                        filePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                    }
                },
                onDeleteSelected = { requestDeleteSelectedTrack() },
                onConfirmDelete = { track -> confirmDeleteTrack(track) },
                onDismissDelete = { pendingDeleteTrack = null }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture?.addListener({
            val c = controllerFuture?.get() ?: return@addListener
            controller = c
            c.addListener(playerListener)
            shuffleEnabled = c.shuffleModeEnabled
            repeatEnabled = c.repeatMode == Player.REPEAT_MODE_ALL
            if (c.mediaItemCount == 0 && tracks.isNotEmpty()) {
                c.setMediaItems(tracks.map { it.toMediaItem() })
                c.prepare()
            }
            syncPlayerIndices()
        }, MoreExecutors.directExecutor())
    }

    override fun onStop() {
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
        super.onStop()
    }

    override fun onDestroy() {
        db.close()
        super.onDestroy()
    }

    private fun syncPlayerIndices(autoOpenVideo: Boolean = false) {
        val c = controller ?: return
        val activeId = c.currentMediaItem?.mediaId
        val matched = tracks.indexOfFirst { it.sha256 == activeId }
        currentIndex = matched
        if (autoOpenVideo && matched in tracks.indices) {
            showVideo = tracks[matched].isVideo
        }
        durationMs = c.duration.coerceAtLeast(0L)
        isPlaying = c.isPlaying
    }

    private fun playAtIndex(index: Int) {
        val c = controller ?: return
        if (index !in tracks.indices) return
        val target = tracks[index]
        val queueMatches = c.mediaItemCount == tracks.size &&
            c.getMediaItemAt(index).mediaId == target.sha256
        if (!queueMatches) {
            c.setMediaItems(tracks.map { it.toMediaItem() }, index, 0L)
            c.prepare()
        } else {
            c.seekToDefaultPosition(index)
        }
        c.play()
        currentIndex = index
        selectedIndex = index
        showVideo = tracks[index].isVideo
    }

    private fun importSelectedFiles(uris: List<Uri>) {
        if (isImporting) return
        lifecycleScope.launch {
            isImporting = true
            var addedCount = 0
            var dupCount = 0
            var failCount = 0
            val newlyAdded = mutableListOf<Track>()

            try {
                withContext(Dispatchers.IO) {
                    for (uri in uris) {
                        when (val res = MediaImporter.importUri(applicationContext, db, uri)) {
                            is ImportResult.Added -> {
                                addedCount++
                                newlyAdded.add(res.track)
                            }
                            is ImportResult.Duplicate -> dupCount++
                            is ImportResult.Failed -> failCount++
                        }
                    }
                }
            } finally {
                isImporting = false
            }

            tracks = db.getAllTracks()
            if (newlyAdded.isNotEmpty()) {
                controller?.let { c ->
                    val wasEmpty = c.mediaItemCount == 0
                    c.addMediaItems(newlyAdded.map { it.toMediaItem() })
                    if (wasEmpty) c.prepare()
                }
            }

            val msg = buildString {
                append("Added $addedCount")
                if (dupCount > 0) append(" | $dupCount duplicate(s) skipped")
                if (failCount > 0) append(" | $failCount failed")
            }
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestDeleteSelectedTrack() {
        val targetIdx = when {
            selectedIndex in tracks.indices -> selectedIndex
            currentIndex in tracks.indices -> currentIndex
            else -> -1
        }
        if (targetIdx !in tracks.indices) {
            Toast.makeText(this, "Tap a track in the playlist first", Toast.LENGTH_SHORT).show()
            return
        }
        pendingDeleteTrack = tracks[targetIdx]
    }

    private fun confirmDeleteTrack(track: Track) {
        pendingDeleteTrack = null
        MediaImporter.deleteTrack(db, track)
        tracks = db.getAllTracks()

        controller?.let { c ->
            for (i in 0 until c.mediaItemCount) {
                if (c.getMediaItemAt(i).mediaId == track.sha256) {
                    c.removeMediaItem(i)
                    break
                }
            }
        }
        selectedIndex = -1
        syncPlayerIndices(autoOpenVideo = false)
        Toast.makeText(this, "Deleted: ${track.title}", Toast.LENGTH_SHORT).show()
    }

    private fun Track.toMediaItem(): MediaItem {
        return MediaItem.Builder()
            .setMediaId(sha256)
            .setUri(Uri.fromFile(File(filePath)))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .build()
            )
            .build()
    }
}
