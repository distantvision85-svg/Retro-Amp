package com.retroamp.player

import android.util.Log
import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.OnBackPressedCallback
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.retroamp.player.data.CatalogItem
import com.retroamp.player.data.ImportResult
import com.retroamp.player.data.LocalMediaDb
import com.retroamp.player.data.MediaImporter
import com.retroamp.player.data.DeviceMediaFile
import com.retroamp.player.data.DeviceMediaScanner
import com.retroamp.player.data.Playlist
import com.retroamp.player.data.AppUpdateChecker
import com.retroamp.player.data.PlayUpdateHelper
import com.retroamp.player.data.ReadyUpdateApk
import com.retroamp.player.data.BundledDeckLoader
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.RemotePlayerPackManager
import com.retroamp.player.data.CustomPaintThemeStore
import com.retroamp.player.data.UltraAmpPrefs
import com.retroamp.player.data.ChatDmThread
import com.retroamp.player.data.ChatMessage
import com.retroamp.player.data.ChatRoom
import com.retroamp.player.data.ChatEcKeyPair
import com.retroamp.player.data.ChatSessionExpiredException
import com.retroamp.player.data.ChatUser
import com.retroamp.player.data.UltraAmpChatClient
import com.retroamp.player.data.UltraAmpChatCrypto
import com.retroamp.player.data.Track
import com.retroamp.player.data.VisCustomConfig
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.retroamp.player.service.AudioEqController
import com.retroamp.player.service.AudioVisAnalyzer
import com.retroamp.player.service.PlaybackService
import com.retroamp.player.ui.VIS_PRESET_NAMES
import com.retroamp.player.ui.UltraAmpColors
import com.retroamp.player.ui.UltraAmpHaptics
import com.retroamp.player.ui.UltraAmpScreen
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
    private var volume by mutableFloatStateOf(1f)
    private var shuffleEnabled by mutableStateOf(false)
    private var repeatOneEnabled by mutableStateOf(false)
    private var showVideo by mutableStateOf(false)
    private var lastNonZeroVolume = 0.85f
    private var pendingPlayTrackHash: String? = null
    private var pendingResumeAutoPlay: Boolean = false
    private var pendingRestoreVolume: Float? = null

    // Online Chat Room & Direct Messenger state
    private val chatSessionLock = Any()
    private var showChat by mutableStateOf(false)
    private var chatClientId by mutableStateOf("")
    private var chatHandle by mutableStateOf("Listener")
    private var chatServerUrl by mutableStateOf(UltraAmpPrefs.DEFAULT_CHAT_SERVER_URL)
    private var chatRoom by mutableStateOf("#lounge")
    private var chatRoomLabel by mutableStateOf("#lounge")
    private var chatOnline by mutableStateOf(false)
    private var chatError by mutableStateOf<String?>(null)
    private var chatRooms by mutableStateOf<List<ChatRoom>>(emptyList())
    private var chatMessages by mutableStateOf<List<ChatMessage>>(emptyList())
    private var chatOnlineUsers by mutableStateOf<List<ChatUser>>(emptyList())
    private var chatDmThreads by mutableStateOf<List<ChatDmThread>>(emptyList())
    private var chatSessionToken by mutableStateOf("")
    private var chatKeyPair: ChatEcKeyPair? = null
    private var chatPeerPublicKey by mutableStateOf("")
    private var chatRoomPassphrase by mutableStateOf("")
    private var chatMutedUserIds by mutableStateOf<Set<String>>(emptySet())
    private var chatLatestId = 0L
    private var fullscreenVideo by mutableStateOf(false)
    private var showEq by mutableStateOf(false)
    private var showVis by mutableStateOf(false)
    private var fullscreenVis by mutableStateOf(false)
    private var fullscreenHudVisible by mutableStateOf(true)
    private var visPresetIndex by mutableIntStateOf(0)
    private var visAutoCycle by mutableStateOf(false)
    private var visCycleSeconds by mutableIntStateOf(15)
    private var visSensitivity by mutableFloatStateOf(1.0f)
    private var visEcoFps by mutableStateOf(false)
    private var visBrightness by mutableFloatStateOf(1.0f)
    private var visSpeed by mutableFloatStateOf(1.0f)
    private var visTrails by mutableFloatStateOf(1.0f)
    private var visColorMode by mutableIntStateOf(0)
    private var visParticlesMode by mutableIntStateOf(1)
    private var vis3dMode by mutableStateOf(false)
    private var visCustomConfig by mutableStateOf(VisCustomConfig())
    private var skinId by mutableIntStateOf(0)
    private var playerStyleId by mutableIntStateOf(0)
    private var activeRemotePackSlug by mutableStateOf("")
    private var activeRemotePack by mutableStateOf<InstalledRemotePack?>(null)
    @Volatile private var dbClosed: Boolean = false
    private var customPrimaryHue by mutableFloatStateOf(215f)
    private var customAccentHue by mutableFloatStateOf(135f)
    private var customSaturation by mutableFloatStateOf(0.85f)
    private var liveSkinEffect by mutableIntStateOf(0)
    private var liveSkinSpeed by mutableFloatStateOf(1.0f)
    private var videoFitMode by mutableIntStateOf(0)
    private var tilt3dSensitivity by mutableFloatStateOf(0.85f)
    private var video3dCurve by mutableFloatStateOf(1.0f)
    private var video3dFillMode by mutableIntStateOf(1)
    private var allow3dAutoRotate by mutableStateOf(true)
    private var hapticTouchEnabled by mutableStateOf(true)
    private var isActivityStarted by mutableStateOf(false)
    private var copyLocalFiles by mutableStateOf(false)
    private var eqPreamp by mutableFloatStateOf(0f)
    private var stereoBalance by mutableFloatStateOf(0f)
    private var playlistSortMode by mutableIntStateOf(0)
    private var playbackSpeed by mutableFloatStateOf(1.0f)
    private var sleepTimerMinutesRemaining by mutableIntStateOf(0)
    private var keepScreenAwake by mutableStateOf(true)
    private var resumeLastTrack by mutableStateOf(true)
    private var offlineStorageMb by mutableStateOf("0.0")
    private var showPrefsDialog by mutableStateOf(false)
    private var readyUpdateApk by mutableStateOf<ReadyUpdateApk?>(null)
    private var playUpdateReady by mutableStateOf(false)
    private var playUpdateHelper: PlayUpdateHelper? = null
    private var updateBannerDismissed by mutableStateOf(false)
    private var batteryUnrestricted by mutableStateOf(false)
    private var eqEnabled by mutableStateOf(false)
    private var eqPresetIndex by mutableIntStateOf(0)
    private var eqBandLabels by mutableStateOf(AudioEqController.bandLabels)
    private var eqBandLevels by mutableStateOf(AudioEqController.normalizedLevels.toList())
    private var activeOutputRoute by mutableStateOf(UltraAmpPrefs.AudioOutputRoute.SPEAKER)
    private var autoOutputEqEnabled by mutableStateOf(true)
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private var isImporting by mutableStateOf(false)
    private var pendingDeleteTrack by mutableStateOf<Track?>(null)
    private var showUrlDialog by mutableStateOf(false)
    private var previewPlayer: ExoPlayer? = null
    private var previewingItemId by mutableStateOf<String?>(null)
    private var previewingTitle by mutableStateOf<String?>(null)
    private var downloadingItemIds by mutableStateOf<Set<String>>(emptySet())
    private var savedItemIds by mutableStateOf<Set<String>>(emptySet())
    private var allTracks by mutableStateOf<List<Track>>(emptyList())
    private var playlists by mutableStateOf<List<Playlist>>(emptyList())
    private var activePlaylistId by mutableStateOf<Long?>(null)
    private var showPlaylistDialog by mutableStateOf(false)
    private var showDeviceScannerDialog by mutableStateOf(false)
    private var deviceMediaFiles by mutableStateOf<List<DeviceMediaFile>>(emptyList())
    private var isScanningDevice by mutableStateOf(false)

    private val presetNames = AudioEqController.presets.keys.toList() + "CUSTOM"

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val mediaPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        scanDeviceStorage()
    }

    private val playUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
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

        override fun onPlayerError(error: PlaybackException) {
            isPlaying = false
            val msg = if (error.errorCode == PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED) {
                "Audio decoder reclaimed by system — recovering..."
            } else {
                "Playback error: ${error.errorCodeName}"
            }
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        db = LocalMediaDb(this)

        skinId = UltraAmpPrefs.getSkinId(this)
        playerStyleId = UltraAmpPrefs.getPlayerStyleId(this)
        val savedPackSlug = UltraAmpPrefs.getActiveRemotePackSlug(this).trim()
        if (savedPackSlug.isNotEmpty() && BundledDeckLoader.loadBundledDeck(this, savedPackSlug) != null) {
            activeRemotePackSlug = savedPackSlug
        } else {
            activeRemotePackSlug = ""
            UltraAmpPrefs.setActiveRemotePackSlug(this, "")
        }
        customPrimaryHue = UltraAmpPrefs.getCustomPrimaryHue(this)
        customAccentHue = UltraAmpPrefs.getCustomAccentHue(this)
        customSaturation = UltraAmpPrefs.getCustomSaturation(this)
        liveSkinEffect = UltraAmpPrefs.getLiveSkinEffect(this)
        liveSkinSpeed = UltraAmpPrefs.getLiveSkinSpeed(this)
        videoFitMode = UltraAmpPrefs.getVideoFitMode(this)
        tilt3dSensitivity = UltraAmpPrefs.getTilt3dSensitivity(this)
        video3dCurve = UltraAmpPrefs.getVideo3dCurve(this)
        video3dFillMode = UltraAmpPrefs.getVideo3dFillMode(this)
        allow3dAutoRotate = UltraAmpPrefs.getAllow3dAutoRotate(this)
        hapticTouchEnabled = UltraAmpPrefs.getHapticTouchEnabled(this)
        UltraAmpHaptics.enabled = hapticTouchEnabled
        copyLocalFiles = UltraAmpPrefs.getCopyLocalFiles(this)
        playlistSortMode = UltraAmpPrefs.getPlaylistSortMode(this)
        CustomPaintThemeStore.loadConfig(this)
        UltraAmpColors.applySkin(skinId, customPrimaryHue, customAccentHue, customSaturation, liveSkinEffect)
        playbackSpeed = UltraAmpPrefs.getPlaybackSpeed(this)
        shuffleEnabled = UltraAmpPrefs.getShuffleEnabled(this)
        repeatOneEnabled = UltraAmpPrefs.getRepeatOne(this)
        keepScreenAwake = UltraAmpPrefs.getKeepScreenAwake(this)
        resumeLastTrack = UltraAmpPrefs.getResumeLastTrack(this)
        visPresetIndex = UltraAmpPrefs.getVisPresetIndex(this) % VIS_PRESET_NAMES.size
        visAutoCycle = UltraAmpPrefs.getVisAutoCycle(this)
        visCycleSeconds = UltraAmpPrefs.getVisCycleSeconds(this)
        visSensitivity = UltraAmpPrefs.getVisSensitivity(this)
        visEcoFps = UltraAmpPrefs.getVisEcoFps(this)
        visBrightness = UltraAmpPrefs.getVisBrightness(this)
        visSpeed = UltraAmpPrefs.getVisSpeed(this)
        visTrails = UltraAmpPrefs.getVisTrails(this)
        visColorMode = UltraAmpPrefs.getVisColorMode(this)
        visParticlesMode = UltraAmpPrefs.getVisParticlesMode(this)
        vis3dMode = UltraAmpPrefs.getVis3dMode(this)
        visCustomConfig = UltraAmpPrefs.getVisCustomConfig(this)
        val savedClose = UltraAmpPrefs.getSavedCloseState(this)
        if (savedClose.hasSavedState) {
            activePlaylistId = savedClose.activePlaylistId
            selectedIndex = savedClose.selectedIndex
            showEq = savedClose.showEq
            showVis = savedClose.showVis
            showVideo = savedClose.showVideo
            showChat = savedClose.showChat
            fullscreenVis = savedClose.fullscreenVis
            fullscreenVideo = savedClose.fullscreenVideo
            volume = savedClose.volume
            pendingRestoreVolume = savedClose.volume
            pendingResumeAutoPlay = savedClose.wasPlaying
            if (savedClose.wasPlaying) {
                UltraAmpPrefs.clearSavedWasPlaying(this)
            }
        }
        val savedEqEnabled = UltraAmpPrefs.getEqEnabled(this)
        val savedEqPreset = UltraAmpPrefs.getEqPresetIndex(this).coerceIn(0, presetNames.lastIndex)
        val savedEqBands = UltraAmpPrefs.getEqBands(this)
        val savedEqPreamp = UltraAmpPrefs.getEqPreamp(this)
        val savedEqBalance = UltraAmpPrefs.getEqBalance(this)
        AudioEqController.setAllBands(savedEqBands)
        AudioEqController.setPreampNormalized(savedEqPreamp)
        AudioEqController.setStereoBalance(savedEqBalance)
        AudioEqController.setEnabled(savedEqEnabled)
        eqEnabled = savedEqEnabled
        eqPresetIndex = savedEqPreset
        eqBandLevels = AudioEqController.normalizedLevels.toList()
        eqPreamp = savedEqPreamp
        stereoBalance = savedEqBalance

        // Automatic background update check: Google Play In-App Updates on Play builds, GitHub Releases on direct builds
        if (BuildConfig.IS_PLAY_BUILD) {
            val helper = PlayUpdateHelper(applicationContext) {
                runOnUiThread {
                    playUpdateReady = true
                    updateBannerDismissed = false
                }
            }
            playUpdateHelper = helper
            if (UltraAmpPrefs.getAutoUpdateEnabled(applicationContext)) {
                helper.checkForUpdate(playUpdateLauncher)
            }
        } else {
            lifecycleScope.launch {
                val cached = withContext(Dispatchers.IO) {
                    AppUpdateChecker.findReadyCachedUpdate(applicationContext)
                }
                if (cached != null) {
                    readyUpdateApk = cached
                }
                while (true) {
                    if (UltraAmpPrefs.getAutoUpdateEnabled(applicationContext)) {
                        val nowMs = System.currentTimeMillis()
                        val lastMs = UltraAmpPrefs.getLastUpdateCheckMs(applicationContext)
                        if (nowMs - lastMs >= 15L * 60_000L) {
                            UltraAmpPrefs.setLastUpdateCheckMs(applicationContext, nowMs)
                            val prepared = withContext(Dispatchers.IO) {
                                AppUpdateChecker.checkAndPrepareBackgroundUpdate(applicationContext).getOrNull()
                            }
                            if (prepared != null && prepared.versionName != readyUpdateApk?.versionName) {
                                readyUpdateApk = prepared
                                updateBannerDismissed = false
                                AppUpdateChecker.postUpdateReadyNotification(applicationContext, prepared)
                            }
                        }
                    }
                    delay(4L * 60L * 60_000L) // Re-check every 4 hours while running
                }
            }
        }

                autoOutputEqEnabled = UltraAmpPrefs.getAutoOutputEqEnabled(this)
        activeOutputRoute = UltraAmpPrefs.detectAudioOutputRoute(this)
        if (autoOutputEqEnabled && UltraAmpPrefs.hasEqProfileForRoute(this, activeOutputRoute)) {
            val routeBands = UltraAmpPrefs.getEqBandsForRoute(this, activeOutputRoute)
            val routePreset = UltraAmpPrefs.getEqPresetForRoute(this, activeOutputRoute).coerceIn(0, presetNames.lastIndex)
            AudioEqController.setAllBands(routeBands)
            eqBandLevels = AudioEqController.normalizedLevels.toList()
            eqPresetIndex = routePreset
        }
        val audioMgr = getSystemService(AUDIO_SERVICE) as? AudioManager
        if (audioMgr != null) {
            val cb = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    handleAudioOutputRouteChanged()
                }
                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    handleAudioOutputRouteChanged()
                }
            }
            audioDeviceCallback = cb
            audioMgr.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
        }

        lifecycleScope.launch {
            val (valid, pls) = withContext(Dispatchers.IO) {
                val stored = db.getAllTracks()
                val kept = mutableListOf<Track>()
                for (t in stored) {
                    if (MediaImporter.isTrackSourceAvailable(applicationContext, t)) {
                        kept.add(t)
                    } else {
                        db.deleteTrackByHash(t.sha256)
                    }
                }
                kept to db.getPlaylists()
            }
            allTracks = valid
            playlists = pls
            val restoredPlId = activePlaylistId?.takeIf { id -> pls.any { it.id == id } }
            activePlaylistId = restoredPlId
            val activeList = if (restoredPlId != null) {
                withContext(Dispatchers.IO) { db.getTracksForPlaylist(restoredPlId) }
            } else {
                valid
            }
            tracks = applyPlaylistSort(activeList)
            if (selectedIndex !in tracks.indices) selectedIndex = -1
            controller?.let { c ->
                if (c.mediaItemCount == 0 && tracks.isNotEmpty()) {
                    val useSaved = resumeLastTrack || savedClose.hasSavedState
                    val lastHash = if (useSaved) UltraAmpPrefs.getLastTrackHash(this@MainActivity) else ""
                    val resumeIdx = if (lastHash.isNotBlank()) {
                        tracks.indexOfFirst { it.sha256 == lastHash }.coerceAtLeast(0)
                    } else {
                        0
                    }
                    val resumePos = if (useSaved && lastHash.isNotBlank() && tracks.getOrNull(resumeIdx)?.isStream == false) {
                        UltraAmpPrefs.getLastPositionMs(this@MainActivity)
                    } else {
                        0L
                    }
                    c.setMediaItems(tracks.map { it.toMediaItem() }, resumeIdx, resumePos)
                    c.prepare()
                    if (pendingResumeAutoPlay) {
                        pendingResumeAutoPlay = false
                        ensurePlaybackServiceStarted()
                        c.play()
                    }
                    if (shuffleEnabled) {
                        PlaybackService.reshuffle(c.currentMediaItemIndex)
                    }
                    syncPlayerIndices(autoOpenVideo = false)
                }
            }
            handleIncomingIntent(intent)
        }

        batteryUnrestricted = isBatteryUnrestricted()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        ensurePlaybackServiceStarted()
        chatClientId = UltraAmpPrefs.getChatClientId(this)
        chatHandle = UltraAmpPrefs.getChatHandle(this)
        chatServerUrl = UltraAmpPrefs.getChatServerUrl(this)
        chatRoom = UltraAmpPrefs.getChatRoom(this)
        chatRoomLabel = if (chatRoom.startsWith("dm:")) "DM" else chatRoom
        chatMutedUserIds = UltraAmpPrefs.getMutedChatUsers(this)
        val initialRoom = chatRoom
        lifecycleScope.launch {
            val (tok, kp, pass) = withContext(Dispatchers.IO) {
                Triple(
                    UltraAmpPrefs.getChatSessionToken(applicationContext),
                    UltraAmpChatCrypto.ensureKeyPair(applicationContext),
                    UltraAmpPrefs.getChatRoomPassphrase(applicationContext, initialRoom)
                )
            }
            chatSessionToken = tok
            chatKeyPair = kp
            if (chatRoom == initialRoom) {
                chatRoomPassphrase = pass
            }
        }

        connectMediaController()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    fullscreenVideo -> fullscreenVideo = false
                    fullscreenVis -> fullscreenVis = false
                    showPrefsDialog -> showPrefsDialog = false
                    pendingDeleteTrack != null -> pendingDeleteTrack = null
                    showPlaylistDialog -> showPlaylistDialog = false
                    showDeviceScannerDialog -> showDeviceScannerDialog = false
                    showUrlDialog -> { stopPreview(); showUrlDialog = false }
                    showChat -> showChat = false
                    else -> moveTaskToBack(true)
                }
            }
        })

        setContent {
            BindLifecycleEffects()
            RenderUltraAmpScreen()
        }
    }

    private inner class ScreenCallbacks {
        val onSelectTrack: (Int) -> Unit = { idx -> selectedIndex = idx }
        val onPlayTrack: (Int) -> Unit = { idx -> playAtIndex(idx) }
        val onPrev: () -> Unit = l@{
                    val c = controller ?: return@l
                    if (c.currentPosition > 3000L) {
                        c.seekTo(0)
                    } else if (c.hasPreviousMediaItem()) {
                        c.seekToPreviousMediaItem()
                    } else {
                        c.seekTo(0)
                    }
                }
        val onPlayPause: () -> Unit = l@{
                    val c = controller ?: return@l
                    if (selectedIndex in tracks.indices && selectedIndex != currentIndex) {
                        playAtIndex(selectedIndex)
                    } else if (c.isPlaying) {
                        c.pause()
                    } else if (c.mediaItemCount == 0 && tracks.isNotEmpty()) {
                        val startIdx = if (shuffleEnabled && tracks.size > 1) {
                            kotlin.random.Random.nextInt(tracks.size)
                        } else {
                            0
                        }
                        playAtIndex(startIdx)
                    } else {
                        ensurePlaybackServiceStarted()
                        c.play()
                    }
                }
        val onStop: () -> Unit = {
                    controller?.let { c ->
                        c.pause()
                        c.seekTo(0)
                        positionMs = 0L
                    }
                }
        val onNext: () -> Unit = l@{
                    val c = controller ?: return@l
                    if (c.hasNextMediaItem()) {
                        c.seekToNextMediaItem()
                    } else if (c.mediaItemCount > 0) {
                        c.seekToDefaultPosition(0)
                    }
                }
        val onSeek: (Long) -> Unit = { targetMs ->
                    controller?.seekTo(targetMs)
                    positionMs = targetMs
                }
        val onVolumeChange: (Float) -> Unit = { v ->
                    volume = v.coerceIn(0f, 1f)
                    controller?.volume = volume
                }
        val onToggleShuffle: () -> Unit = {
                    shuffleEnabled = !shuffleEnabled
                    UltraAmpPrefs.setShuffleEnabled(this@MainActivity, shuffleEnabled)
                    controller?.shuffleModeEnabled = shuffleEnabled
                    if (shuffleEnabled) {
                        PlaybackService.reshuffle(currentIndex)
                    }
                }
        val onToggleRepeat: () -> Unit = {
                    repeatOneEnabled = !repeatOneEnabled
                    UltraAmpPrefs.setRepeatOne(this@MainActivity, repeatOneEnabled)
                    controller?.repeatMode = if (repeatOneEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
                }
        val onToggleVideo: () -> Unit = {
                    showVideo = !showVideo
                    if (showVideo) {
                        showVis = false
                        showChat = false
                    }
                }
        val onOpenFullscreenVideo: () -> Unit = {
                    fullscreenHudVisible = true
                    fullscreenVis = false
                    fullscreenVideo = true
                }
        val onDismissFullscreenVideo: () -> Unit = {
                    fullscreenVideo = false
                    fullscreenHudVisible = true
                }
        val onToggleVisWindow: () -> Unit = {
                    showVis = !showVis
                    if (showVis) {
                        showVideo = false
                        showChat = false
                    }
                }
        val onPrevVisPreset: () -> Unit = {
                    visPresetIndex = (visPresetIndex - 1 + VIS_PRESET_NAMES.size) % VIS_PRESET_NAMES.size
                    UltraAmpPrefs.setVisPresetIndex(this@MainActivity, visPresetIndex)
                }
        val onCycleVisPreset: () -> Unit = {
                    visPresetIndex = (visPresetIndex + 1) % VIS_PRESET_NAMES.size
                    UltraAmpPrefs.setVisPresetIndex(this@MainActivity, visPresetIndex)
                }
        val onToggleVisAutoCycle: () -> Unit = {
                    visAutoCycle = !visAutoCycle
                    UltraAmpPrefs.setVisAutoCycle(this@MainActivity, visAutoCycle)
                }
        val onOpenFullscreenVis: () -> Unit = {
                    fullscreenHudVisible = true
                    fullscreenVideo = false
                    fullscreenVis = true
                }
        val onDismissFullscreenVis: () -> Unit = {
                    fullscreenVis = false
                    fullscreenHudVisible = true
                }
        val onFullscreenHudVisibilityChanged: (Boolean) -> Unit = { visible ->
                    fullscreenHudVisible = visible
                }
        val onOpenPrefs: () -> Unit = {
                    batteryUnrestricted = isBatteryUnrestricted()
                    showPrefsDialog = true
                    lifecycleScope.launch {
                        val bytes = withContext(Dispatchers.IO) {
                            UltraAmpPrefs.computeOfflineStorageBytes(this@MainActivity)
                        }
                        offlineStorageMb = "%.1f".format(bytes / (1024.0 * 1024.0))
                    }
                }
        val onDismissPrefs: () -> Unit = { showPrefsDialog = false }
        val onCloseApp: () -> Unit = { closeAppAndShutdown() }
        val onSelectSkin: (Int) -> Unit = { id ->
                    if (id == UltraAmpColors.SKIN_LIVE) {
                        // Toggle Live Skin FX overlay without switching away from the active player deck!
                        val nextId = if (skinId == UltraAmpColors.SKIN_LIVE) 0 else UltraAmpColors.SKIN_LIVE
                        skinId = nextId
                        UltraAmpPrefs.setSkinId(this@MainActivity, nextId)
                        UltraAmpColors.setLiveOverlayState(nextId == UltraAmpColors.SKIN_LIVE, liveSkinEffect)
                        if (playerStyleId == 0 && activeRemotePackSlug.isEmpty()) {
                            UltraAmpColors.applySkin(nextId, customPrimaryHue, customAccentHue, customSaturation, liveSkinEffect)
                        }
                    } else {
                        skinId = id
                        UltraAmpColors.setLiveOverlayState(false, liveSkinEffect)
                        if (playerStyleId != 0) {
                            playerStyleId = 0
                            UltraAmpPrefs.setPlayerStyleId(this@MainActivity, 0)
                        }
                        if (activeRemotePackSlug.isNotEmpty()) {
                            activeRemotePackSlug = ""
                            activeRemotePack = null
                            UltraAmpPrefs.setActiveRemotePackSlug(this@MainActivity, "")
                        }
                        UltraAmpColors.applySkin(id, customPrimaryHue, customAccentHue, customSaturation, liveSkinEffect)
                        UltraAmpPrefs.setSkinId(this@MainActivity, id)
                    }
                }
        val onSelectPlayerStyle: (Int) -> Unit = { styleId ->
                    playerStyleId = styleId
                    UltraAmpPrefs.setPlayerStyleId(this@MainActivity, styleId)
                    if (activeRemotePackSlug.isNotEmpty()) {
                        activeRemotePackSlug = ""
                        activeRemotePack = null
                        UltraAmpPrefs.setActiveRemotePackSlug(this@MainActivity, "")
                    }
        }
        val onSelectRemotePack: (String) -> Unit = { slug ->
                    val cleaned = slug.trim()
                    activeRemotePackSlug = cleaned
                    UltraAmpPrefs.setActiveRemotePackSlug(this@MainActivity, cleaned)
                    if (cleaned.isEmpty()) {
                        activeRemotePack = null
                    }
        }
        fun clearDeckOverrideForCustomSkin() {
                    if (playerStyleId != 0) {
                        playerStyleId = 0
                        UltraAmpPrefs.setPlayerStyleId(this@MainActivity, 0)
                    }
                    if (activeRemotePackSlug.isNotEmpty() || activeRemotePack != null) {
                        activeRemotePackSlug = ""
                        activeRemotePack = null
                        UltraAmpPrefs.setActiveRemotePackSlug(this@MainActivity, "")
                    }
                }
        val onChangeCustomPrimaryHue: (Float) -> Unit = { hue ->
                    customPrimaryHue = hue
                    UltraAmpPrefs.setCustomPrimaryHue(this@MainActivity, hue)
                    clearDeckOverrideForCustomSkin()
                    if (skinId != UltraAmpColors.SKIN_CUSTOM) {
                        skinId = UltraAmpColors.SKIN_CUSTOM
                        UltraAmpPrefs.setSkinId(this@MainActivity, UltraAmpColors.SKIN_CUSTOM)
                    }
                    UltraAmpColors.applySkin(skinId, customPrimaryHue, customAccentHue, customSaturation, liveSkinEffect)
                }
        val onChangeCustomAccentHue: (Float) -> Unit = { hue ->
                    customAccentHue = hue
                    UltraAmpPrefs.setCustomAccentHue(this@MainActivity, hue)
                    clearDeckOverrideForCustomSkin()
                    if (skinId != UltraAmpColors.SKIN_CUSTOM) {
                        skinId = UltraAmpColors.SKIN_CUSTOM
                        UltraAmpPrefs.setSkinId(this@MainActivity, UltraAmpColors.SKIN_CUSTOM)
                    }
                    UltraAmpColors.applySkin(skinId, customPrimaryHue, customAccentHue, customSaturation, liveSkinEffect)
                }
        val onChangeCustomSaturation: (Float) -> Unit = { sat ->
                    customSaturation = sat
                    UltraAmpPrefs.setCustomSaturation(this@MainActivity, sat)
                    clearDeckOverrideForCustomSkin()
                    if (skinId != UltraAmpColors.SKIN_CUSTOM) {
                        skinId = UltraAmpColors.SKIN_CUSTOM
                        UltraAmpPrefs.setSkinId(this@MainActivity, UltraAmpColors.SKIN_CUSTOM)
                    }
                    UltraAmpColors.applySkin(skinId, customPrimaryHue, customAccentHue, customSaturation, liveSkinEffect)
                }
        val onSelectLiveSkinEffect: (Int) -> Unit = { effect ->
                    liveSkinEffect = effect
                    UltraAmpPrefs.setLiveSkinEffect(this@MainActivity, effect)
                    if (skinId != UltraAmpColors.SKIN_LIVE) {
                        skinId = UltraAmpColors.SKIN_LIVE
                        UltraAmpPrefs.setSkinId(this@MainActivity, UltraAmpColors.SKIN_LIVE)
                    }
                    UltraAmpColors.setLiveOverlayState(true, effect)
                    if (playerStyleId == 0 && activeRemotePack == null) {
                        UltraAmpColors.applyLiveFrame(effect, UltraAmpColors.livePhase)
                    } else {
                        UltraAmpColors.advanceLiveOverlayPhase(effect, UltraAmpColors.livePhase)
                    }
                }
        val onSelectLiveSkinSpeed: (Float) -> Unit = { spd ->
                    liveSkinSpeed = spd
                    UltraAmpPrefs.setLiveSkinSpeed(this@MainActivity, spd)
                }
        val onSelectVideoFitMode: (Int) -> Unit = { mode ->
                    videoFitMode = mode
                    UltraAmpPrefs.setVideoFitMode(this@MainActivity, mode)
                }
        val onSelectTilt3dSensitivity: (Float) -> Unit = { sens ->
                    tilt3dSensitivity = sens
                    UltraAmpPrefs.setTilt3dSensitivity(this@MainActivity, sens)
                }
        val onSelectVideo3dCurve: (Float) -> Unit = { curve ->
                    video3dCurve = curve
                    UltraAmpPrefs.setVideo3dCurve(this@MainActivity, curve)
                }
        val onSelectVideo3dFillMode: (Int) -> Unit = { mode ->
                    video3dFillMode = mode
                    UltraAmpPrefs.setVideo3dFillMode(this@MainActivity, mode)
                }
        val onToggleAllow3dAutoRotate: () -> Unit = {
                    allow3dAutoRotate = !allow3dAutoRotate
                    UltraAmpPrefs.setAllow3dAutoRotate(this@MainActivity, allow3dAutoRotate)
                }
        val onToggleHapticTouch: () -> Unit = {
                    hapticTouchEnabled = !hapticTouchEnabled
                    UltraAmpHaptics.enabled = hapticTouchEnabled
                    UltraAmpPrefs.setHapticTouchEnabled(this@MainActivity, hapticTouchEnabled)
                }
        val onSelectSpeed: (Float) -> Unit = { sp ->
                    playbackSpeed = sp
                    UltraAmpPrefs.setPlaybackSpeed(this@MainActivity, sp)
                    controller?.setPlaybackSpeed(sp)
                }
        val onSetSleepTimer: (Int) -> Unit = { mins ->
                    PlaybackService.setSleepTimerMinutes(mins)
                    if (mins <= 0) {
                        sleepTimerMinutesRemaining = 0
                        Toast.makeText(this@MainActivity, "Sleep timer cancelled", Toast.LENGTH_SHORT).show()
                    } else {
                        sleepTimerMinutesRemaining = mins
                        Toast.makeText(this@MainActivity, "Sleep timer set for $mins min", Toast.LENGTH_SHORT).show()
                    }
                }
        val onToggleKeepAwake: () -> Unit = {
                    keepScreenAwake = !keepScreenAwake
                    UltraAmpPrefs.setKeepScreenAwake(this@MainActivity, keepScreenAwake)
                }
        val onToggleResumeLast: () -> Unit = {
                    resumeLastTrack = !resumeLastTrack
                    UltraAmpPrefs.setResumeLastTrack(this@MainActivity, resumeLastTrack)
                }
        val onSelectVisCycleSeconds: (Int) -> Unit = { sec ->
                    visCycleSeconds = sec
                    UltraAmpPrefs.setVisCycleSeconds(this@MainActivity, sec)
                }
        val onSelectVisSensitivity: (Float) -> Unit = { sens ->
                    visSensitivity = sens
                    UltraAmpPrefs.setVisSensitivity(this@MainActivity, sens)
                }
        val onToggleVisEcoFps: () -> Unit = {
                    visEcoFps = !visEcoFps
                    UltraAmpPrefs.setVisEcoFps(this@MainActivity, visEcoFps)
                }
        val onSelectVisBrightness: (Float) -> Unit = { b ->
                    visBrightness = b
                    UltraAmpPrefs.setVisBrightness(this@MainActivity, b)
                }
        val onSelectVisSpeed: (Float) -> Unit = { s ->
                    visSpeed = s
                    UltraAmpPrefs.setVisSpeed(this@MainActivity, s)
                }
        val onSelectVisTrails: (Float) -> Unit = { tr ->
                    visTrails = tr
                    UltraAmpPrefs.setVisTrails(this@MainActivity, tr)
                }
        val onSelectVisColorMode: (Int) -> Unit = { mode ->
                    visColorMode = mode
                    UltraAmpPrefs.setVisColorMode(this@MainActivity, mode)
                }
        val onSelectVisParticlesMode: (Int) -> Unit = { mode ->
                    visParticlesMode = mode
                    UltraAmpPrefs.setVisParticlesMode(this@MainActivity, mode)
                }
        val onToggleVis3dMode: () -> Unit = {
                    vis3dMode = !vis3dMode
                    UltraAmpPrefs.setVis3dMode(this@MainActivity, vis3dMode)
                }
        val onSelectVisPreset: (Int) -> Unit = { idx ->
                    visPresetIndex = idx.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
                    UltraAmpPrefs.setVisPresetIndex(this@MainActivity, visPresetIndex)
                }
        val onUpdateVisCustomConfig: (VisCustomConfig) -> Unit = { cfg ->
                    visCustomConfig = cfg
                    UltraAmpPrefs.setVisCustomConfig(this@MainActivity, cfg)
                }
        val onToggleCopyLocalFiles: () -> Unit = {
                    copyLocalFiles = !copyLocalFiles
                    UltraAmpPrefs.setCopyLocalFiles(this@MainActivity, copyLocalFiles)
                }
        val onVerifyLibrary: () -> Unit = { verifyLibraryFiles() }
        val onRequestBatteryUnrestricted: () -> Unit = { requestBatteryUnrestricted() }
        val onResetEq: () -> Unit = {
                    eqPresetIndex = 0
                    eqBandLevels = AudioEqController.applyPreset("FLAT").toList()
                    eqPreamp = 0f
                    stereoBalance = 0f
                    AudioEqController.setPreampNormalized(0f)
                    AudioEqController.setStereoBalance(0f)
                    eqEnabled = false
                    AudioEqController.setEnabled(false)
                    UltraAmpPrefs.setEqPreamp(this@MainActivity, 0f)
                    UltraAmpPrefs.setEqBalance(this@MainActivity, 0f)
                    UltraAmpPrefs.saveEqState(this@MainActivity, eqEnabled, eqPresetIndex, eqBandLevels)
                    if (autoOutputEqEnabled) { UltraAmpPrefs.saveEqStateForRoute(this@MainActivity, activeOutputRoute, eqPresetIndex, eqBandLevels) }
                    Toast.makeText(this@MainActivity, "EQ & Balance reset to FLAT", Toast.LENGTH_SHORT).show()
                }
        val onToggleEqWindow: () -> Unit = {
                    showEq = !showEq
                    eqBandLabels = AudioEqController.bandLabels
                    eqBandLevels = AudioEqController.normalizedLevels.toList()
                    eqPreamp = AudioEqController.preampNormalized
                    stereoBalance = AudioEqController.stereoBalance
                    eqEnabled = AudioEqController.eqEnabled
                }
        val onToggleEqEnabled: () -> Unit = {
                    eqEnabled = !eqEnabled
                    AudioEqController.setEnabled(eqEnabled)
                    UltraAmpPrefs.saveEqState(this@MainActivity, eqEnabled, eqPresetIndex, eqBandLevels)
                    if (autoOutputEqEnabled) { UltraAmpPrefs.saveEqStateForRoute(this@MainActivity, activeOutputRoute, eqPresetIndex, eqBandLevels) }
                }
        val onCycleEqPreset: () -> Unit = {
                    eqPresetIndex = (eqPresetIndex + 1) % presetNames.size
                    val name = presetNames[eqPresetIndex]
                    if (name == "CUSTOM") {
                        val custom = UltraAmpPrefs.getCustomEqBands(this@MainActivity)
                        AudioEqController.setAllBands(custom)
                        eqBandLevels = AudioEqController.normalizedLevels.toList()
                    } else {
                        eqBandLevels = AudioEqController.applyPreset(name).toList()
                    }
                    if (!eqEnabled) {
                        eqEnabled = true
                        AudioEqController.setEnabled(true)
                    }
                    UltraAmpPrefs.saveEqState(this@MainActivity, eqEnabled, eqPresetIndex, eqBandLevels)
                    if (autoOutputEqEnabled) { UltraAmpPrefs.saveEqStateForRoute(this@MainActivity, activeOutputRoute, eqPresetIndex, eqBandLevels) }
                }
        val onEqBandChange: (Int, Float) -> Unit = { bandIdx, value ->
                    AudioEqController.setBandNormalized(bandIdx, value)
                    eqBandLevels = AudioEqController.normalizedLevels.toList()
                    if (!eqEnabled) {
                        eqEnabled = true
                        AudioEqController.setEnabled(true)
                    }
                    UltraAmpPrefs.saveEqState(this@MainActivity, eqEnabled, eqPresetIndex, eqBandLevels)
                    if (autoOutputEqEnabled) { UltraAmpPrefs.saveEqStateForRoute(this@MainActivity, activeOutputRoute, eqPresetIndex, eqBandLevels) }
                }
        val onEqPreampChange: (Float) -> Unit = { value ->
                    eqPreamp = value
                    AudioEqController.setPreampNormalized(value)
                    if (!eqEnabled) {
                        eqEnabled = true
                        AudioEqController.setEnabled(true)
                    }
                    UltraAmpPrefs.setEqPreamp(this@MainActivity, value)
                    UltraAmpPrefs.saveEqState(this@MainActivity, eqEnabled, eqPresetIndex, eqBandLevels)
                    if (autoOutputEqEnabled) { UltraAmpPrefs.saveEqStateForRoute(this@MainActivity, activeOutputRoute, eqPresetIndex, eqBandLevels) }
                }
        val onStereoBalanceChange: (Float) -> Unit = { value ->
                    stereoBalance = value
                    AudioEqController.setStereoBalance(value)
                    UltraAmpPrefs.setEqBalance(this@MainActivity, value)
                }
        val onSaveCustomEqPreset: () -> Unit = {
                    UltraAmpPrefs.saveCustomEqBands(this@MainActivity, eqBandLevels)
                    eqPresetIndex = presetNames.indexOf("CUSTOM").coerceAtLeast(0)
                    UltraAmpPrefs.saveEqState(this@MainActivity, eqEnabled, eqPresetIndex, eqBandLevels)
                    if (autoOutputEqEnabled) { UltraAmpPrefs.saveEqStateForRoute(this@MainActivity, activeOutputRoute, eqPresetIndex, eqBandLevels) }
                    Toast.makeText(this@MainActivity, "Saved CUSTOM 10-band EQ preset", Toast.LENGTH_SHORT).show()
                }
        val onCyclePlaylistSort: () -> Unit = {
                    playlistSortMode = (playlistSortMode + 1) % UltraAmpPrefs.playlistSortModes.size
                    UltraAmpPrefs.setPlaylistSortMode(this@MainActivity, playlistSortMode)
                    tracks = applyPlaylistSort(tracks)
                    syncControllerQueueToActiveTracks(preserveCurrentIfPresent = true)
                    syncPlayerIndices(autoOpenVideo = false)
                }
        val onToggleFavorite: (Track) -> Unit = { track -> toggleFavoriteTrack(track) }
        val onAddFiles: () -> Unit = {
                    if (!isImporting) {
                        filePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                    }
                }
        val onOpenUrlDialog: () -> Unit = { showUrlDialog = true }
        val onDismissUrlDialog: () -> Unit = {
                    stopPreview()
                    showUrlDialog = false
                }
        val onPreviewCatalogItem: (CatalogItem) -> Unit = { item -> togglePreview(item) }
        val onStopPreview: () -> Unit = { stopPreview() }
        val onDownloadCatalogItem: (CatalogItem) -> Unit = { item -> downloadCatalogItem(item) }
        val onSaveRadioCatalogItem: (CatalogItem) -> Unit = { item -> saveRadioCatalogItem(item) }
        val onDownloadUrl: (String, String) -> Unit = { url, title ->
                    stopPreview()
                    showUrlDialog = false
                    downloadFromUrl(url, title)
                }
        val onAddRadioStream: (String, String) -> Unit = { url, name ->
                    stopPreview()
                    showUrlDialog = false
                    addRadioStation(url, name)
                }
        val onOpenPlaylistDialog: () -> Unit = {
                    showPlaylistDialog = true
                    lifecycleScope.launch {
                        val (all, pls) = withContext(Dispatchers.IO) {
                            db.getAllTracks() to db.getPlaylists()
                        }
                        allTracks = all
                        playlists = pls
                    }
                }
        val onDismissPlaylistDialog: () -> Unit = { showPlaylistDialog = false }
        val onSelectPlaylist: (Long?) -> Unit = { id -> switchPlaylist(id) }
        val onCreatePlaylist: (String) -> Unit = { name -> createAndSelectPlaylist(name) }
        val onDeletePlaylist: (Long) -> Unit = { id -> deleteCustomPlaylist(id) }
        val onAddLibraryTracksToActive: (List<String>) -> Unit = { hashes -> addLibraryTracksToActive(hashes) }
        val onOpenDeviceScanner: () -> Unit = { openDeviceScanner() }
        val onDismissDeviceScanner: () -> Unit = { showDeviceScannerDialog = false }
        val onRescanDevice: () -> Unit = { scanDeviceStorage() }
        val onImportDeviceMedia: (List<DeviceMediaFile>) -> Unit = { chosen ->
                    showDeviceScannerDialog = false
                    importSelectedFiles(chosen.map { it.uri })
                }
        val onMoveSelectedUp: () -> Unit = { moveSelectedTrack(-1) }
        val onMoveSelectedDown: () -> Unit = { moveSelectedTrack(1) }
        val onToggleMute: () -> Unit = { toggleMute() }
        val onToggleChat: () -> Unit = {
                    showChat = !showChat
                    if (showChat) {
                        showVis = false
                        showVideo = false
                    }
                }
        val onSelectChatRoom: (String, String) -> Unit = { code, label ->
                    chatRoom = code
                    chatRoomLabel = label
                    chatPeerPublicKey = ""
                    chatRoomPassphrase = UltraAmpPrefs.getChatRoomPassphrase(this@MainActivity, code)
                    if (!code.startsWith("dm:")) {
                        UltraAmpPrefs.setChatRoom(this@MainActivity, code)
                    }
                    chatLatestId = 0L
                    chatMessages = emptyList()
                }
        val onCreatePrivateChatRoom: () -> Unit = { createPrivateChatRoom() }
        val onSetChatRoomPassphrase: (String, String) -> Unit = { roomCode, passphrase ->
                    UltraAmpPrefs.setChatRoomPassphrase(this@MainActivity, roomCode, passphrase)
                    chatRoomPassphrase = passphrase.trim()
                    chatLatestId = 0L
                    chatMessages = emptyList()
                    lifecycleScope.launch { pollChatOnce(fetchDirectory = false) }
                }
        val onOpenChatDm: (ChatUser) -> Unit = { user ->
                    val dmRoom = UltraAmpChatClient.dmRoomId(chatClientId, user.clientId)
                    chatRoom = dmRoom
                    chatRoomLabel = "@${user.handle}"
                    chatPeerPublicKey = user.publicKey
                    chatRoomPassphrase = ""
                    chatLatestId = 0L
                    chatMessages = emptyList()
                }
        val onOpenChatDmThread: (ChatDmThread) -> Unit = { dm ->
                    chatRoom = dm.room
                    chatRoomLabel = "@${dm.peerHandle}"
                    chatPeerPublicKey = dm.peerPublicKey
                    chatRoomPassphrase = ""
                    chatLatestId = 0L
                    chatMessages = emptyList()
                }
        val onToggleMuteChatUser: (String) -> Unit = { userId ->
                    val updated = UltraAmpPrefs.toggleMutedChatUser(this@MainActivity, userId)
                    chatMutedUserIds = updated
                    val msg = if (userId in updated) "User muted locally" else "User unmuted"
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
        val onSendChatMessage: (String) -> Unit = { text -> sendChatMessage(text) }
        val onShareNowPlayingToChat: () -> Unit = { shareNowPlayingToChat() }
        val onPlaySharedTrackFromChat: (String, String) -> Unit = { title, url -> playSharedTrackFromChat(title, url) }
        val onUpdateChatHandle: (String) -> Unit = { newHandle ->
                    chatHandle = newHandle
                    UltraAmpPrefs.setChatHandle(this@MainActivity, newHandle)
                    lifecycleScope.launch { pollChatOnce(fetchDirectory = true) }
                }
        val onRefreshChat: () -> Unit = {
                    lifecycleScope.launch { pollChatOnce(fetchDirectory = true) }
                }
        val onDeleteSelected: () -> Unit = { requestDeleteSelectedTrack() }
        val onConfirmDelete: (Track) -> Unit = { track -> confirmDeleteTrack(track) }
        val onDismissDelete: () -> Unit = { pendingDeleteTrack = null }
    }

    private val screenCallbacks by lazy { ScreenCallbacks() }

    @Composable
    private fun BindLifecycleEffects() {
        LaunchedEffect(isActivityStarted, visAutoCycle, visCycleSeconds, isPlaying, showVis, fullscreenVis) {
            if (!isActivityStarted) return@LaunchedEffect
            while (isActivityStarted && visAutoCycle && isPlaying && (showVis || fullscreenVis)) {
                delay(visCycleSeconds * 1000L)
                visPresetIndex = (visPresetIndex + 1) % VIS_PRESET_NAMES.size
                UltraAmpPrefs.setVisPresetIndex(this@MainActivity, visPresetIndex)
            }
        }

        LaunchedEffect(keepScreenAwake, showVis, showVideo, fullscreenVis, fullscreenVideo, isPlaying) {
            val shouldKeep = keepScreenAwake && isPlaying && (showVis || showVideo || fullscreenVis || fullscreenVideo)
            if (shouldKeep) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        LaunchedEffect(fullscreenVis, fullscreenVideo, fullscreenHudVisible) {
            val inFullscreen = fullscreenVis || fullscreenVideo
            setImmersiveSystemBars(inFullscreen && !fullscreenHudVisible)
        }

        LaunchedEffect(isActivityStarted, skinId, liveSkinEffect, liveSkinSpeed, playerStyleId, activeRemotePack?.spec?.slug) {
            if (!isActivityStarted || !UltraAmpColors.shouldRunLiveSkinTicker(skinId, playerStyleId, activeRemotePack != null)) {
                return@LaunchedEffect
            }
            var phase = UltraAmpColors.livePhase
            while (isActivityStarted && UltraAmpColors.shouldRunLiveSkinTicker(skinId, playerStyleId, activeRemotePack != null)) {
                if (playerStyleId == 0 && activeRemotePack == null) {
                    UltraAmpColors.applyLiveFrame(liveSkinEffect, phase)
                } else {
                    UltraAmpColors.advanceLiveOverlayPhase(liveSkinEffect, phase)
                }
                delay(66L)
                phase = (phase + 0.0066f * liveSkinSpeed) % 1f
            }
        }

        LaunchedEffect(fullscreenVideo, videoFitMode, fullscreenVis, vis3dMode, allow3dAutoRotate) {
            val in3dView = (fullscreenVideo && videoFitMode == 3) || (fullscreenVis && vis3dMode)
            requestedOrientation = when {
                in3dView && !allow3dAutoRotate -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                in3dView && allow3dAutoRotate -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
                fullscreenVideo || fullscreenVis -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
                else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }

        LaunchedEffect(isActivityStarted, showChat, chatRoom, chatHandle) {
            if (!isActivityStarted || !showChat) return@LaunchedEffect
            chatLatestId = 0L
            chatMessages = emptyList()
            while (isActivityStarted && showChat) {
                pollChatOnce(fetchDirectory = chatRooms.isEmpty())
                delay(3500L)
            }
        }

        LaunchedEffect(activeRemotePackSlug) {
            val slug = activeRemotePackSlug
            activeRemotePack = if (slug.isBlank()) null else withContext(Dispatchers.IO) {
                val bundled = BundledDeckLoader.loadBundledDeck(applicationContext, slug)
                val existing = if (bundled != null) {
                    InstalledRemotePack(spec = bundled, localAssets = emptyMap())
                } else {
                    RemotePlayerPackManager.loadInstalledPack(applicationContext, slug)
                }
                if (existing != null) {
                    existing
                } else {
                    // Legacy SKIN_1TO1 cache was purged; fetch and install the rebuilt native BLUEPRINT_V2 pack
                    val catalog = RemotePlayerPackManager.fetchManifest(applicationContext).getOrNull()
                        ?: RemotePlayerPackManager.loadCachedManifest(applicationContext)
                    val matchingSpec = catalog.firstOrNull { it.slug.equals(slug, ignoreCase = true) }
                    if (matchingSpec != null) {
                        RemotePlayerPackManager.downloadAndInstallPack(applicationContext, matchingSpec).getOrNull()
                    } else {
                        null
                    }
                }
            }
        }

        LaunchedEffect(isActivityStarted) {
            if (!isActivityStarted) return@LaunchedEffect
            while (isActivityStarted) {
                val remSec = PlaybackService.getSleepTimerRemainingSec()
                sleepTimerMinutesRemaining = if (remSec > 0) ((remSec + 59) / 60).coerceAtLeast(1) else 0
                delay(5000L)
            }
        }

        LaunchedEffect(isActivityStarted, controller, isPlaying) {
            if (!isActivityStarted) return@LaunchedEffect
            while (isActivityStarted) {
                val c = controller
                if (c != null) {
                    positionMs = c.currentPosition.coerceAtLeast(0L)
                    durationMs = c.duration.coerceAtLeast(0L)
                    isPlaying = c.isPlaying
                }
                delay(350L)
            }
        }
    }

    @Composable
    private fun RenderUltraAmpScreen() {
        UltraAmpScreen(
            tracks = tracks,
            currentIndex = currentIndex,
            selectedIndex = selectedIndex,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            volume = volume,
            shuffleEnabled = shuffleEnabled,
            repeatOneEnabled = repeatOneEnabled,
            showVideo = showVideo,
            fullscreenVideo = fullscreenVideo,
            showEq = showEq,
            showVis = showVis,
            fullscreenVis = fullscreenVis,
            visPresetIndex = visPresetIndex,
            visAutoCycle = visAutoCycle,
            visCycleSeconds = visCycleSeconds,
            visSensitivity = visSensitivity,
            visEcoFps = visEcoFps,
            visBrightness = visBrightness,
            visSpeed = visSpeed,
            visTrails = visTrails,
            visColorMode = visColorMode,
            visParticlesMode = visParticlesMode,
            vis3dMode = vis3dMode,
            visCustomConfig = visCustomConfig,
            skinId = skinId,
            playerStyleId = playerStyleId,
            activeRemotePack = activeRemotePack,
            activeRemotePackSlug = activeRemotePackSlug,
            customPrimaryHue = customPrimaryHue,
            customAccentHue = customAccentHue,
            customSaturation = customSaturation,
            liveSkinEffect = liveSkinEffect,
            liveSkinSpeed = liveSkinSpeed,
            videoFitMode = videoFitMode,
            tilt3dSensitivity = tilt3dSensitivity,
            video3dCurve = video3dCurve,
            video3dFillMode = video3dFillMode,
            allow3dAutoRotate = allow3dAutoRotate,
            hapticTouchEnabled = hapticTouchEnabled,
            playbackSpeed = playbackSpeed,
            sleepTimerMinutesRemaining = sleepTimerMinutesRemaining,
            keepScreenAwake = keepScreenAwake,
            resumeLastTrack = resumeLastTrack,
            copyLocalFiles = copyLocalFiles,
            offlineStorageMb = offlineStorageMb,
            batteryUnrestricted = batteryUnrestricted,
            showPrefsDialog = showPrefsDialog,
            readyUpdateTag = when {
                updateBannerDismissed -> null
                playUpdateReady -> "PLAY UPDATE"
                else -> readyUpdateApk?.tagName
            },
            onInstallReadyUpdate = {
                if (playUpdateReady) {
                    playUpdateHelper?.completeUpdate()
                } else {
                    val staged = readyUpdateApk
                    if (staged != null) {
                        AppUpdateChecker.launchApkInstaller(this@MainActivity, staged.apkFile)
                            .onFailure { err ->
                                Toast.makeText(
                                    this@MainActivity,
                                    "Install failed: ${err.message ?: "Error"}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    }
                }
            },
            onDismissUpdateBanner = { updateBannerDismissed = true },
            eqEnabled = eqEnabled,
            eqPresetName = presetNames.getOrElse(eqPresetIndex) { "FLAT" },
            eqBandLabels = eqBandLabels,
            eqBandLevels = eqBandLevels,
            eqPreamp = eqPreamp,
            stereoBalance = stereoBalance,
            activeOutputRouteLabel = activeOutputRoute.label,
            autoOutputEqEnabled = autoOutputEqEnabled,
            onToggleAutoOutputEq = {
                autoOutputEqEnabled = !autoOutputEqEnabled
                UltraAmpPrefs.setAutoOutputEqEnabled(this@MainActivity, autoOutputEqEnabled)
                if (autoOutputEqEnabled) {
                    UltraAmpPrefs.saveEqStateForRoute(this@MainActivity, activeOutputRoute, eqPresetIndex, eqBandLevels)
                }
                Toast.makeText(
                    this@MainActivity,
                    if (autoOutputEqEnabled) "Auto-EQ per output ON (${activeOutputRoute.label})" else "Auto-EQ per output OFF",
                    Toast.LENGTH_SHORT
                ).show()
            },
            playlistSortMode = playlistSortMode,
            isImporting = isImporting,
            pendingDeleteTrack = pendingDeleteTrack,
            showUrlDialog = showUrlDialog,
            previewingItemId = previewingItemId,
            previewingTitle = previewingTitle,
            downloadingItemIds = downloadingItemIds,
            savedItemIds = savedItemIds,
            playlists = playlists,
            activePlaylistId = activePlaylistId,
            activePlaylistName = playlists.firstOrNull { it.id == activePlaylistId }?.name ?: "ALL TRACKS",
            allTracks = allTracks,
            showPlaylistDialog = showPlaylistDialog,
            showDeviceScannerDialog = showDeviceScannerDialog,
            deviceMediaFiles = deviceMediaFiles,
            isScanningDevice = isScanningDevice,
            player = controller,
            onSelectTrack = screenCallbacks.onSelectTrack,
            onPlayTrack = screenCallbacks.onPlayTrack,
            onPrev = screenCallbacks.onPrev,
            onPlayPause = screenCallbacks.onPlayPause,
            onStop = screenCallbacks.onStop,
            onNext = screenCallbacks.onNext,
            onSeek = screenCallbacks.onSeek,
            onVolumeChange = screenCallbacks.onVolumeChange,
            onToggleShuffle = screenCallbacks.onToggleShuffle,
            onToggleRepeat = screenCallbacks.onToggleRepeat,
            onToggleVideo = screenCallbacks.onToggleVideo,
            onOpenFullscreenVideo = screenCallbacks.onOpenFullscreenVideo,
            onDismissFullscreenVideo = screenCallbacks.onDismissFullscreenVideo,
            onToggleVisWindow = screenCallbacks.onToggleVisWindow,
            onPrevVisPreset = screenCallbacks.onPrevVisPreset,
            onCycleVisPreset = screenCallbacks.onCycleVisPreset,
            onToggleVisAutoCycle = screenCallbacks.onToggleVisAutoCycle,
            onOpenFullscreenVis = screenCallbacks.onOpenFullscreenVis,
            onDismissFullscreenVis = screenCallbacks.onDismissFullscreenVis,
            onFullscreenHudVisibilityChanged = screenCallbacks.onFullscreenHudVisibilityChanged,
            onOpenPrefs = screenCallbacks.onOpenPrefs,
            onDismissPrefs = screenCallbacks.onDismissPrefs,
            onCloseApp = screenCallbacks.onCloseApp,
            onSelectSkin = screenCallbacks.onSelectSkin,
            onSelectPlayerStyle = screenCallbacks.onSelectPlayerStyle,
            onSelectRemotePack = screenCallbacks.onSelectRemotePack,
            onChangeCustomPrimaryHue = screenCallbacks.onChangeCustomPrimaryHue,
            onChangeCustomAccentHue = screenCallbacks.onChangeCustomAccentHue,
            onChangeCustomSaturation = screenCallbacks.onChangeCustomSaturation,
            onSelectLiveSkinEffect = screenCallbacks.onSelectLiveSkinEffect,
            onSelectLiveSkinSpeed = screenCallbacks.onSelectLiveSkinSpeed,
            onSelectVideoFitMode = screenCallbacks.onSelectVideoFitMode,
            onSelectTilt3dSensitivity = screenCallbacks.onSelectTilt3dSensitivity,
            onSelectVideo3dCurve = screenCallbacks.onSelectVideo3dCurve,
            onSelectVideo3dFillMode = screenCallbacks.onSelectVideo3dFillMode,
            onToggleAllow3dAutoRotate = screenCallbacks.onToggleAllow3dAutoRotate,
            onToggleHapticTouch = screenCallbacks.onToggleHapticTouch,
            onSelectSpeed = screenCallbacks.onSelectSpeed,
            onSetSleepTimer = screenCallbacks.onSetSleepTimer,
            onToggleKeepAwake = screenCallbacks.onToggleKeepAwake,
            onToggleResumeLast = screenCallbacks.onToggleResumeLast,
            onSelectVisCycleSeconds = screenCallbacks.onSelectVisCycleSeconds,
            onSelectVisSensitivity = screenCallbacks.onSelectVisSensitivity,
            onToggleVisEcoFps = screenCallbacks.onToggleVisEcoFps,
            onSelectVisBrightness = screenCallbacks.onSelectVisBrightness,
            onSelectVisSpeed = screenCallbacks.onSelectVisSpeed,
            onSelectVisTrails = screenCallbacks.onSelectVisTrails,
            onSelectVisColorMode = screenCallbacks.onSelectVisColorMode,
            onSelectVisParticlesMode = screenCallbacks.onSelectVisParticlesMode,
            onToggleVis3dMode = screenCallbacks.onToggleVis3dMode,
            onSelectVisPreset = screenCallbacks.onSelectVisPreset,
            onUpdateVisCustomConfig = screenCallbacks.onUpdateVisCustomConfig,
            onToggleCopyLocalFiles = screenCallbacks.onToggleCopyLocalFiles,
            onVerifyLibrary = screenCallbacks.onVerifyLibrary,
            onRequestBatteryUnrestricted = screenCallbacks.onRequestBatteryUnrestricted,
            onResetEq = screenCallbacks.onResetEq,
            onToggleEqWindow = screenCallbacks.onToggleEqWindow,
            onToggleEqEnabled = screenCallbacks.onToggleEqEnabled,
            onCycleEqPreset = screenCallbacks.onCycleEqPreset,
            onEqBandChange = screenCallbacks.onEqBandChange,
            onEqPreampChange = screenCallbacks.onEqPreampChange,
            onStereoBalanceChange = screenCallbacks.onStereoBalanceChange,
            onSaveCustomEqPreset = screenCallbacks.onSaveCustomEqPreset,
            onCyclePlaylistSort = screenCallbacks.onCyclePlaylistSort,
            onToggleFavorite = screenCallbacks.onToggleFavorite,
            onAddFiles = screenCallbacks.onAddFiles,
            onOpenUrlDialog = screenCallbacks.onOpenUrlDialog,
            onDismissUrlDialog = screenCallbacks.onDismissUrlDialog,
            onPreviewCatalogItem = screenCallbacks.onPreviewCatalogItem,
            onStopPreview = screenCallbacks.onStopPreview,
            onDownloadCatalogItem = screenCallbacks.onDownloadCatalogItem,
            onSaveRadioCatalogItem = screenCallbacks.onSaveRadioCatalogItem,
            onDownloadUrl = screenCallbacks.onDownloadUrl,
            onAddRadioStream = screenCallbacks.onAddRadioStream,
            onOpenPlaylistDialog = screenCallbacks.onOpenPlaylistDialog,
            onDismissPlaylistDialog = screenCallbacks.onDismissPlaylistDialog,
            onSelectPlaylist = screenCallbacks.onSelectPlaylist,
            onCreatePlaylist = screenCallbacks.onCreatePlaylist,
            onDeletePlaylist = screenCallbacks.onDeletePlaylist,
            onAddLibraryTracksToActive = screenCallbacks.onAddLibraryTracksToActive,
            onOpenDeviceScanner = screenCallbacks.onOpenDeviceScanner,
            onDismissDeviceScanner = screenCallbacks.onDismissDeviceScanner,
            onRescanDevice = screenCallbacks.onRescanDevice,
            onImportDeviceMedia = screenCallbacks.onImportDeviceMedia,
            onMoveSelectedUp = screenCallbacks.onMoveSelectedUp,
            onMoveSelectedDown = screenCallbacks.onMoveSelectedDown,
            onToggleMute = screenCallbacks.onToggleMute,
            showChat = showChat,
            chatClientId = chatClientId,
            chatHandle = chatHandle,
            chatRoom = chatRoom,
            chatRoomLabel = chatRoomLabel,
            chatRoomPassphrase = chatRoomPassphrase,
            chatE2eeActive = isChatE2eeActive(),
            chatOnline = chatOnline,
            chatError = chatError,
            chatRooms = chatRooms,
            chatMessages = chatMessages,
            chatOnlineUsers = chatOnlineUsers,
            chatDmThreads = chatDmThreads,
            chatMutedUserIds = chatMutedUserIds,
            onToggleChat = screenCallbacks.onToggleChat,
            onSelectChatRoom = screenCallbacks.onSelectChatRoom,
            onCreatePrivateChatRoom = screenCallbacks.onCreatePrivateChatRoom,
            onSetChatRoomPassphrase = screenCallbacks.onSetChatRoomPassphrase,
            onOpenChatDm = screenCallbacks.onOpenChatDm,
            onOpenChatDmThread = screenCallbacks.onOpenChatDmThread,
            onToggleMuteChatUser = screenCallbacks.onToggleMuteChatUser,
            onSendChatMessage = screenCallbacks.onSendChatMessage,
            onShareNowPlayingToChat = screenCallbacks.onShareNowPlayingToChat,
            onPlaySharedTrackFromChat = screenCallbacks.onPlaySharedTrackFromChat,
            onUpdateChatHandle = screenCallbacks.onUpdateChatHandle,
            onRefreshChat = screenCallbacks.onRefreshChat,
            onDeleteSelected = screenCallbacks.onDeleteSelected,
            onConfirmDelete = screenCallbacks.onConfirmDelete,
            onDismissDelete = screenCallbacks.onDismissDelete
        )
    }


    override fun onResume() {
        super.onResume()
        if (BuildConfig.IS_PLAY_BUILD) {
            playUpdateHelper?.checkDownloadedOnResume()
        }
        batteryUnrestricted = isBatteryUnrestricted()
        if (controller == null && controllerFuture == null) {
            connectMediaController()
        } else {
            syncPlayerIndices(autoOpenVideo = false)
        }
    }

    private fun connectMediaController() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture?.addListener({
            val c = try {
                controllerFuture?.get()
            } catch (_: Exception) {
                null
            } ?: return@addListener
            controller = c
            c.addListener(playerListener)
            c.setPlaybackSpeed(playbackSpeed)
            val savedVol = pendingRestoreVolume
            if (savedVol != null) {
                pendingRestoreVolume = null
                c.volume = savedVol
                volume = savedVol
            } else {
                volume = c.volume
            }
            c.shuffleModeEnabled = shuffleEnabled
            c.repeatMode = if (repeatOneEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
            eqBandLabels = AudioEqController.bandLabels
            eqBandLevels = AudioEqController.normalizedLevels.toList()
            eqEnabled = AudioEqController.eqEnabled
            if (c.mediaItemCount == 0 && tracks.isNotEmpty()) {
                val useSaved = resumeLastTrack || UltraAmpPrefs.getSavedCloseState(this).hasSavedState
                val lastHash = if (useSaved) UltraAmpPrefs.getLastTrackHash(this) else ""
                val resumeIdx = tracks.indexOfFirst { it.sha256 == lastHash }.takeIf { it >= 0 } ?: 0
                val resumePos = if (useSaved && lastHash.isNotEmpty() && !tracks[resumeIdx].isStream) {
                    UltraAmpPrefs.getLastPositionMs(this)
                } else {
                    0L
                }
                c.setMediaItems(tracks.map { it.toMediaItem() }, resumeIdx, resumePos)
                c.prepare()
                if (pendingResumeAutoPlay) {
                    pendingResumeAutoPlay = false
                    ensurePlaybackServiceStarted()
                    c.play()
                }
            }
            if (shuffleEnabled) {
                PlaybackService.reshuffle(c.currentMediaItemIndex)
            }
            syncPlayerIndices(autoOpenVideo = false)
            val pendingHash = pendingPlayTrackHash
            if (pendingHash != null) {
                val pendingIdx = tracks.indexOfFirst { it.sha256 == pendingHash }
                if (pendingIdx >= 0) {
                    pendingPlayTrackHash = null
                    playAtIndex(pendingIdx)
                }
            }
        }, MoreExecutors.directExecutor())
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStop() {
        isActivityStarted = false
        // Save playback progress without unbinding MediaController so audio continues
        // seamlessly when screen turns off, Back is pressed, or switching apps.
        controller?.let { c ->
            val activeHash = c.currentMediaItem?.mediaId
            if (!activeHash.isNullOrBlank()) {
                UltraAmpPrefs.saveLastPlayback(this, activeHash, c.currentPosition)
            }
        }
        stopPreview()
        super.onStop()
    }

    private fun closeAppAndShutdown() {
        val c = controller
        val activeHash = c?.currentMediaItem?.mediaId
            ?: tracks.getOrNull(currentIndex)?.sha256
            ?: ""
        val activePos = (c?.currentPosition ?: positionMs).coerceAtLeast(0L)
        val playingNow = (c?.isPlaying == true) || isPlaying

        // Synchronously commit full app & UI state before process termination
        UltraAmpPrefs.saveFullAppStateSync(
            context = this,
            trackHash = activeHash,
            positionMs = activePos,
            wasPlaying = playingNow,
            activePlaylistId = activePlaylistId,
            selectedIndex = selectedIndex,
            showEq = showEq,
            showVis = showVis,
            showVideo = showVideo,
            showChat = showChat,
            fullscreenVis = fullscreenVis,
            fullscreenVideo = fullscreenVideo,
            shuffleEnabled = shuffleEnabled,
            repeatOneEnabled = repeatOneEnabled,
            volume = volume,
            visPresetIndex = visPresetIndex,
            visCustomConfig = visCustomConfig
        )

        showPrefsDialog = false
        isActivityStarted = false
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        stopPreview()

        try {
            c?.playWhenReady = false
            c?.pause()
            c?.stop()
            c?.removeListener(playerListener)
        } catch (e: Exception) { Log.w("MainActivity", "Ignored non-fatal error: ${e.message}") }
        try {
            controllerFuture?.let { MediaController.releaseFuture(it) }
        } catch (e: Exception) { Log.w("MainActivity", "Ignored non-fatal error: ${e.message}") }
        controllerFuture = null
        controller = null

        AudioVisAnalyzer.stopMicCapture()
        PlaybackService.shutdownNow(this)
        // Database is closed safely in onDestroy() once coroutines are cancelled.

        finishAndRemoveTask()
    }

    private fun handleAudioOutputRouteChanged() {
        val nextRoute = UltraAmpPrefs.detectAudioOutputRoute(this)
        if (nextRoute == activeOutputRoute) return
        activeOutputRoute = nextRoute
        if (autoOutputEqEnabled && UltraAmpPrefs.hasEqProfileForRoute(this, nextRoute)) {
            val routeBands = UltraAmpPrefs.getEqBandsForRoute(this, nextRoute)
            val routePreset = UltraAmpPrefs.getEqPresetForRoute(this, nextRoute).coerceIn(0, presetNames.lastIndex)
            AudioEqController.setAllBands(routeBands)
            eqBandLevels = AudioEqController.normalizedLevels.toList()
            eqPresetIndex = routePreset
            UltraAmpPrefs.saveEqState(this, eqEnabled, eqPresetIndex, eqBandLevels)
            Toast.makeText(this, "Auto-EQ switched -> ${nextRoute.label}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        playUpdateHelper?.release()
        playUpdateHelper = null
        AudioVisAnalyzer.stopMicCapture()
        audioDeviceCallback?.let { cb ->
            (getSystemService(AUDIO_SERVICE) as? AudioManager)?.unregisterAudioDeviceCallback(cb)
        }
        audioDeviceCallback = null
        stopPreview()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
        if (!dbClosed) {
            dbClosed = true
            try { db.close() } catch (_: Exception) {}
        }
        super.onDestroy()
    }

    private fun syncPlayerIndices(autoOpenVideo: Boolean = false) {
        val c = controller ?: return
        val activeId = c.currentMediaItem?.mediaId
        val matched = tracks.indexOfFirst { it.sha256 == activeId }
        currentIndex = matched
        if (matched in tracks.indices) {
            selectedIndex = matched
        }
        if (autoOpenVideo && matched in tracks.indices && !fullscreenVis && !showVis && !fullscreenVideo) {
            val isVid = tracks[matched].isVideo
            showVideo = isVid
        }
        durationMs = c.duration.coerceAtLeast(0L)
        isPlaying = c.isPlaying
    }

    private fun playAtIndex(index: Int) {
        if (index !in tracks.indices) return
        val c = controller
        if (c == null) {
            pendingPlayTrackHash = tracks[index].sha256
            return
        }
        pendingPlayTrackHash = null
        val target = tracks[index]
        val queueMatches = c.mediaItemCount == tracks.size &&
            c.getMediaItemAt(index).mediaId == target.sha256
        if (!queueMatches) {
            c.setMediaItems(tracks.map { it.toMediaItem() }, index, 0L)
            c.prepare()
        } else {
            c.seekToDefaultPosition(index)
        }
        ensurePlaybackServiceStarted()
        c.play()
        currentIndex = index
        selectedIndex = index
        showVideo = target.isVideo
        if (target.isVideo) { showVis = false; showChat = false }
        if (shuffleEnabled && !queueMatches) {
            PlaybackService.reshuffle(index)
        }
    }

    private fun setImmersiveSystemBars(hideBars: Boolean) {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hideBars) {
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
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

            if (newlyAdded.isNotEmpty()) appendTracksToQueue(newlyAdded)
            val msg = buildString {
                append("Added $addedCount")
                if (dupCount > 0) append(" | $dupCount duplicate(s) skipped")
                if (failCount > 0) append(" | $failCount failed")
            }
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun downloadFromUrl(url: String, title: String) {
        if (isImporting) return
        lifecycleScope.launch {
            isImporting = true
            val res = try {
                withContext(Dispatchers.IO) {
                    MediaImporter.importFromUrl(applicationContext, db, url, title)
                }
            } finally {
                isImporting = false
            }
            when (res) {
                is ImportResult.Added -> {
                    appendTracksToQueue(listOf(res.track))
                    Toast.makeText(this@MainActivity, "Saved offline: ${res.track.title}", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Duplicate -> {
                    Toast.makeText(this@MainActivity, "Duplicate skipped: ${res.fileName}", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Failed -> {
                    Toast.makeText(this@MainActivity, "Download failed: ${res.fileName}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun addRadioStation(url: String, name: String) {
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                MediaImporter.addRadioStream(db, url, name)
            }
            when (res) {
                is ImportResult.Added -> {
                    appendTracksToQueue(listOf(res.track))
                    Toast.makeText(this@MainActivity, "Added radio: ${res.track.title}", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Duplicate -> {
                    Toast.makeText(this@MainActivity, "Station already in playlist", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Failed -> {
                    Toast.makeText(this@MainActivity, "Invalid stream URL", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun appendTracksToQueue(newlyAdded: List<Track>) {
        if (newlyAdded.isEmpty()) return
        val plId = activePlaylistId
        lifecycleScope.launch {
            val (all, active) = withContext(Dispatchers.IO) {
                if (plId != null) {
                    db.addTracksToPlaylist(plId, newlyAdded.map { it.sha256 })
                }
                db.getAllTracks() to db.getTracksForPlaylist(plId)
            }
            allTracks = all
            if (activePlaylistId != plId) return@launch
            tracks = applyPlaylistSort(active)
            if (newlyAdded.isNotEmpty()) {
                if (playlistSortMode != 0) {
                    syncControllerQueueToActiveTracks(preserveCurrentIfPresent = true)
                    syncPlayerIndices(autoOpenVideo = false)
                } else {
                    controller?.let { c ->
                        val wasEmpty = c.mediaItemCount == 0
                        c.addMediaItems(newlyAdded.map { it.toMediaItem() })
                        if (wasEmpty) c.prepare()
                    }
                }
            }
        }
    }

    private fun requestDeleteSelectedTrack() {
        val targetIdx = when {
            selectedIndex in tracks.indices -> selectedIndex
            currentIndex in tracks.indices -> currentIndex
            else -> -1
        }
        if (targetIdx !in tracks.indices) {
            Toast.makeText(this, "Long-press a track in the playlist first", Toast.LENGTH_SHORT).show()
            return
        }
        val target = tracks[targetIdx]
        val plId = activePlaylistId
        if (plId != null) {
            lifecycleScope.launch {
                val updated = withContext(Dispatchers.IO) {
                    db.removeTrackFromPlaylist(plId, target.sha256)
                    db.getTracksForPlaylist(plId)
                }
                tracks = applyPlaylistSort(updated)
                selectedIndex = -1
                controller?.let { c ->
                    for (i in 0 until c.mediaItemCount) {
                        if (c.getMediaItemAt(i).mediaId == target.sha256) {
                            c.removeMediaItem(i)
                            break
                        }
                    }
                }
                syncPlayerIndices(autoOpenVideo = false)
                Toast.makeText(this@MainActivity, "Removed from playlist: ${target.title}", Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingDeleteTrack = target
        }
    }

    private fun confirmDeleteTrack(track: Track) {
        pendingDeleteTrack = null
        val plId = activePlaylistId
        lifecycleScope.launch {
            val (all, active) = withContext(Dispatchers.IO) {
                MediaImporter.deleteTrack(db, track)
                db.getAllTracks() to db.getTracksForPlaylist(plId)
            }
            allTracks = all
            tracks = applyPlaylistSort(active)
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
            Toast.makeText(this@MainActivity, "Deleted: ${track.title}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun togglePreview(item: CatalogItem) {
        if (previewingItemId == item.id) {
            stopPreview()
            return
        }
        controller?.pause()
        val p = previewPlayer ?: ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            previewingItemId = null
                            previewingTitle = null
                        }
                    }

                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        previewingItemId = null
                        previewingTitle = null
                        Toast.makeText(this@MainActivity, "Preview unavailable", Toast.LENGTH_SHORT).show()
                    }
                })
            }
            .also { previewPlayer = it }

        p.setMediaItem(MediaItem.fromUri(Uri.parse(item.streamUrl)))
        p.prepare()
        p.play()
        previewingItemId = item.id
        previewingTitle = item.title
    }

    private fun stopPreview() {
        previewPlayer?.let {
            it.stop()
            it.release()
        }
        previewPlayer = null
        previewingItemId = null
        previewingTitle = null
    }

    private fun downloadCatalogItem(item: CatalogItem) {
        if (item.id in downloadingItemIds || item.id in savedItemIds) return
        lifecycleScope.launch {
            downloadingItemIds = downloadingItemIds + item.id
            val res = try {
                withContext(Dispatchers.IO) {
                    MediaImporter.importFromUrl(applicationContext, db, item.streamUrl, item.title)
                }
            } finally {
                downloadingItemIds = downloadingItemIds - item.id
            }
            when (res) {
                is ImportResult.Added -> {
                    savedItemIds = savedItemIds + item.id
                    appendTracksToQueue(listOf(res.track))
                    Toast.makeText(this@MainActivity, "Saved offline: ${res.track.title}", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Duplicate -> {
                    savedItemIds = savedItemIds + item.id
                    Toast.makeText(this@MainActivity, "Already in library: ${res.fileName}", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Failed -> {
                    Toast.makeText(this@MainActivity, "Download failed: ${res.fileName}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveRadioCatalogItem(item: CatalogItem) {
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                MediaImporter.addRadioStream(db, item.streamUrl, item.title)
            }
            when (res) {
                is ImportResult.Added -> {
                    savedItemIds = savedItemIds + item.id
                    appendTracksToQueue(listOf(res.track))
                    Toast.makeText(this@MainActivity, "Saved station: ${res.track.title}", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Duplicate -> {
                    savedItemIds = savedItemIds + item.id
                    Toast.makeText(this@MainActivity, "Station already saved", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Failed -> {
                    Toast.makeText(this@MainActivity, "Invalid stream URL", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun switchPlaylist(playlistId: Long?) {
        activePlaylistId = playlistId
        selectedIndex = -1
        showPlaylistDialog = false
        lifecycleScope.launch {
            val (all, active) = withContext(Dispatchers.IO) {
                db.getAllTracks() to db.getTracksForPlaylist(playlistId)
            }
            allTracks = all
            tracks = applyPlaylistSort(active)
            syncControllerQueueToActiveTracks(preserveCurrentIfPresent = true)
            syncPlayerIndices(autoOpenVideo = false)
        }
    }

    private fun createAndSelectPlaylist(name: String) {
        lifecycleScope.launch {
            val (id, pls, plTracks) = withContext(Dispatchers.IO) {
                val newId = db.createPlaylist(name)
                val updatedPls = db.getPlaylists()
                val items = if (newId > 0L) db.getTracksForPlaylist(newId) else emptyList()
                Triple(newId, updatedPls, items)
            }
            playlists = pls
            if (id > 0L) {
                activePlaylistId = id
                tracks = applyPlaylistSort(plTracks)
                selectedIndex = -1
                syncControllerQueueToActiveTracks(preserveCurrentIfPresent = true)
                syncPlayerIndices(autoOpenVideo = false)
                Toast.makeText(this@MainActivity, "Created playlist: $name", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@MainActivity, "Playlist already exists", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deleteCustomPlaylist(playlistId: Long) {
        lifecycleScope.launch {
            val wasActive = activePlaylistId == playlistId
            val (pls, all) = withContext(Dispatchers.IO) {
                db.deletePlaylist(playlistId)
                db.getPlaylists() to db.getAllTracks()
            }
            playlists = pls
            if (wasActive) {
                activePlaylistId = null
                allTracks = all
                tracks = applyPlaylistSort(all)
                selectedIndex = -1
                syncControllerQueueToActiveTracks(preserveCurrentIfPresent = true)
            }
            Toast.makeText(this@MainActivity, "Deleted playlist", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addLibraryTracksToActive(hashes: List<String>) {
        val plId = activePlaylistId ?: return
        lifecycleScope.launch {
            val updated = withContext(Dispatchers.IO) {
                db.addTracksToPlaylist(plId, hashes)
                db.getTracksForPlaylist(plId)
            }
            tracks = applyPlaylistSort(updated)
            syncControllerQueueToActiveTracks(preserveCurrentIfPresent = true)
            Toast.makeText(this@MainActivity, "Added ${hashes.size} track(s) to playlist", Toast.LENGTH_SHORT).show()
        }
    }

    private fun moveSelectedTrack(delta: Int) {
        if (playlistSortMode != 0) {
            Toast.makeText(this, "Switch sort to ORD to manually reorder", Toast.LENGTH_SHORT).show()
            return
        }
        val from = selectedIndex
        val to = from + delta
        if (from !in tracks.indices || to !in tracks.indices) {
            Toast.makeText(this, "Long-press a track first to reorder", Toast.LENGTH_SHORT).show()
            return
        }
        val plId = activePlaylistId
        val prevTracks = tracks
        lifecycleScope.launch {
            val moved = withContext(Dispatchers.IO) {
                db.moveTrack(plId, from, to)
            }
            if (moved) {
                val (all, active) = withContext(Dispatchers.IO) {
                    db.getAllTracks() to db.getTracksForPlaylist(plId)
                }
                allTracks = all
                tracks = active
                selectedIndex = to
                controller?.let { c ->
                    if (c.mediaItemCount == prevTracks.size &&
                        from < c.mediaItemCount && to < c.mediaItemCount &&
                        c.getMediaItemAt(from).mediaId == prevTracks[from].sha256
                    ) {
                        c.moveMediaItem(from, to)
                    }
                }
                syncPlayerIndices(autoOpenVideo = false)
            }
        }
    }

    private fun openDeviceScanner() {
        showDeviceScannerDialog = true
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        mediaPermLauncher.launch(perms)
    }

    private fun scanDeviceStorage() {
        lifecycleScope.launch {
            isScanningDevice = true
            deviceMediaFiles = withContext(Dispatchers.IO) {
                DeviceMediaScanner.scanDeviceMedia(applicationContext)
            }
            isScanningDevice = false
        }
    }

    private fun verifyLibraryFiles() {
        val plId = activePlaylistId
        lifecycleScope.launch {
            val (removed, all, active, bytes) = withContext(Dispatchers.IO) {
                val stored = db.getAllTracks()
                var rm = 0
                for (t in stored) {
                    if (!MediaImporter.isTrackSourceAvailable(applicationContext, t)) {
                        db.deleteTrackByHash(t.sha256)
                        rm++
                    }
                }
                val a = db.getAllTracks()
                val act = db.getTracksForPlaylist(plId)
                val b = UltraAmpPrefs.computeOfflineStorageBytes(this@MainActivity)
                Quad(rm, a, act, b)
            }
            allTracks = all
            tracks = applyPlaylistSort(active)
            offlineStorageMb = "%.1f".format(bytes / (1024.0 * 1024.0))
            if (removed > 0) {
                syncControllerQueueToActiveTracks(preserveCurrentIfPresent = true)
            }
            val msg = if (removed > 0) "Cleaned $removed missing file(s)" else "Library OK (${allTracks.size} tracks verified)"
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun ensurePlaybackServiceStarted() {
        // Media3 MediaSessionService promotes itself to foreground automatically on play().
        // Avoid manual startForegroundService() calls that can trigger 5s FGS ANRs on Android 14+.
    }

    private fun isBatteryUnrestricted(): Boolean {
        return try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isIgnoringBatteryOptimizations(packageName)
        } catch (_: Exception) {
            false
        }
    }

    private fun requestBatteryUnrestricted() {
        if (isBatteryUnrestricted()) {
            Toast.makeText(this, "Ultra-Amp already set to Unrestricted battery", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
            Toast.makeText(this, "Tap Battery > Unrestricted for uninterrupted playback", Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Open Settings > Apps > Ultra-Amp > Battery > Unrestricted", Toast.LENGTH_LONG).show()
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val uri = when {
            isStream -> Uri.parse(streamUrl)
            isExternalUri || filePath.startsWith("content://") -> Uri.parse(filePath)
            else -> Uri.fromFile(File(filePath))
        }
        return MediaItem.Builder()
            .setMediaId(sha256)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .build()
            )
            .build()
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun toggleMute() {
        if (volume > 0.001f) {
            lastNonZeroVolume = volume
            volume = 0f
        } else {
            volume = lastNonZeroVolume.coerceIn(0.15f, 1f)
        }
        controller?.volume = volume
    }

    private fun syncControllerQueueToActiveTracks(preserveCurrentIfPresent: Boolean) {
        val c = controller ?: return
        val items = tracks.map { it.toMediaItem() }
        if (items.isEmpty()) {
            c.clearMediaItems()
            return
        }
        val activeId = c.currentMediaItem?.mediaId
        val wasPlaying = c.isPlaying
        val pos = c.currentPosition.coerceAtLeast(0L)
        val matchIdx = if (preserveCurrentIfPresent && activeId != null) {
            tracks.indexOfFirst { it.sha256 == activeId }
        } else {
            -1
        }
        if (matchIdx >= 0) {
            c.setMediaItems(items, matchIdx, pos)
            c.prepare()
            if (wasPlaying) c.play()
        } else {
            c.setMediaItems(items, 0, 0L)
            c.prepare()
        }
        if (shuffleEnabled) {
            PlaybackService.reshuffle(if (matchIdx >= 0) matchIdx else 0)
        }
    }

    private fun currentNowPlayingTitle(): String {
        val t = tracks.getOrNull(currentIndex) ?: return ""
        return if (t.artist.isNotBlank() && t.artist != "Unknown Artist") {
            "${t.artist} - ${t.title}"
        } else {
            t.title
        }
    }

    private fun isPublicLoungeRoom(room: String): Boolean =
        room.lowercase() in setOf("#lounge", "#synthwave", "#rock", "#chill", "#vinyl")

    private fun isChatE2eeActive(): Boolean = when {
        chatRoom.startsWith("dm:") -> chatPeerPublicKey.isNotBlank() && chatKeyPair != null
        !isPublicLoungeRoom(chatRoom) -> chatRoomPassphrase.isNotBlank()
        else -> false
    }

    private fun ensureChatSessionSync(forceReRegister: Boolean = false, failedToken: String = ""): String {
        synchronized(chatSessionLock) {
            val kp = chatKeyPair ?: UltraAmpChatCrypto.ensureKeyPair(this).also { freshKp ->
                runOnUiThread { chatKeyPair = freshKp }
            }
            val currentToken = chatSessionToken
            if (!forceReRegister && currentToken.isNotBlank()) return currentToken
            if (forceReRegister && failedToken.isNotBlank() && currentToken.isNotBlank() && currentToken != failedToken) {
                return currentToken
            }
            val token = UltraAmpChatClient.register(
                baseUrl = chatServerUrl,
                clientId = chatClientId,
                handle = chatHandle,
                publicKey = kp.publicKeyB64,
                existingToken = if (forceReRegister) "" else currentToken
            )
            if (token.isNotBlank()) {
                UltraAmpPrefs.setChatSessionToken(this, token)
                runOnUiThread { chatSessionToken = token }
            }
            return token
        }
    }

    private suspend fun <T> withChatSession(block: (String) -> T): T {
        return withContext(Dispatchers.IO) {
            val token = ensureChatSessionSync(forceReRegister = false)
            try {
                block(token)
            } catch (_: ChatSessionExpiredException) {
                val freshToken = ensureChatSessionSync(forceReRegister = true, failedToken = token)
                block(freshToken)
            }
        }
    }

    private fun decryptChatMessage(
        msg: ChatMessage,
        room: String,
        peerPub: String,
        roomPass: String
    ): ChatMessage {
        if (!UltraAmpChatCrypto.isEncrypted(msg.text)) {
            if (room.startsWith("dm:") && msg.text.isNotBlank()) {
                val flagged = UltraAmpChatCrypto.decryptDm(
                    privateKeyB64 = chatKeyPair?.privateKeyB64.orEmpty(),
                    peerPublicKeyB64 = peerPub,
                    dmRoom = room,
                    rawText = msg.text
                )
                return msg.copy(text = flagged, encrypted = false)
            }
            return msg
        }
        val plain = when {
            msg.text.startsWith(UltraAmpChatCrypto.PREFIX_DM) -> {
                UltraAmpChatCrypto.decryptDm(
                    privateKeyB64 = chatKeyPair?.privateKeyB64.orEmpty(),
                    peerPublicKeyB64 = peerPub,
                    dmRoom = room,
                    rawText = msg.text
                )
            }
            msg.text.startsWith(UltraAmpChatCrypto.PREFIX_ROOM) -> {
                UltraAmpChatCrypto.decryptRoom(room, roomPass, msg.text)
            }
            else -> msg.text
        }
        return msg.copy(text = plain, encrypted = true)
    }

    private fun encryptOutgoingText(room: String, plaintext: String): Pair<String, Boolean> {
        if (room.startsWith("dm:")) {
            val priv = chatKeyPair?.privateKeyB64.orEmpty()
            val peerPub = chatPeerPublicKey
            if (priv.isNotBlank() && peerPub.isNotBlank()) {
                return UltraAmpChatCrypto.encryptDm(priv, peerPub, room, plaintext) to true
            }
            return plaintext to false
        }
        if (!isPublicLoungeRoom(room) && chatRoomPassphrase.isNotBlank()) {
            return UltraAmpChatCrypto.encryptRoom(room, chatRoomPassphrase, plaintext) to true
        }
        return plaintext to false
    }

    private suspend fun pollChatOnce(fetchDirectory: Boolean) {
        val baseUrl = chatServerUrl
        val cid = chatClientId
        val handle = chatHandle
        val room = chatRoom
        val np = currentNowPlayingTitle()
        try {
            val batch = withChatSession { token ->
                UltraAmpChatClient.fetchMessages(baseUrl, room, chatLatestId, cid, token, handle, np)
            }
            if (batch.room == chatRoom) {
                if (batch.peerPublicKey.isNotBlank() && batch.peerPublicKey != chatPeerPublicKey) {
                    if (room.startsWith("dm:")) {
                        val knownKey = UltraAmpPrefs.getKnownPeerPublicKey(this, room)
                        if (knownKey.isNotBlank() && knownKey != batch.peerPublicKey) {
                            Toast.makeText(
                                this,
                                "Security notice: peer encryption key changed for this DM",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        UltraAmpPrefs.setKnownPeerPublicKey(this, room, batch.peerPublicKey)
                    }
                    chatPeerPublicKey = batch.peerPublicKey
                }
                val effectivePeerPub = batch.peerPublicKey.ifBlank { chatPeerPublicKey }
                val roomPassSnapshot = chatRoomPassphrase
                val decrypted = withContext(Dispatchers.Default) {
                    batch.messages.map {
                        decryptChatMessage(it, room, effectivePeerPub, roomPassSnapshot)
                    }
                }
                if (batch.room == chatRoom) {
                    if (chatLatestId == 0L) {
                        chatMessages = decrypted
                    } else if (decrypted.isNotEmpty()) {
                        val existingIds = chatMessages.mapTo(HashSet()) { it.id }
                        val fresh = decrypted.filter { it.id !in existingIds }
                        if (fresh.isNotEmpty()) {
                            chatMessages = (chatMessages + fresh).takeLast(120)
                        }
                    }
                    if (batch.latestId > chatLatestId) {
                        chatLatestId = batch.latestId
                    }
                }
            }
            chatOnlineUsers = batch.onlineUsers
            if (fetchDirectory) {
                val roomsBatch = withContext(Dispatchers.IO) { UltraAmpChatClient.fetchRooms(baseUrl) }
                val rawDms = withChatSession { token -> UltraAmpChatClient.fetchDms(baseUrl, cid, token) }
                val myPriv = chatKeyPair?.privateKeyB64.orEmpty()
                chatRooms = roomsBatch.rooms
                chatDmThreads = withContext(Dispatchers.Default) {
                    rawDms.map { dm ->
                        if (dm.lastText.isNotBlank()) {
                            val preview = UltraAmpChatCrypto.decryptDm(myPriv, dm.peerPublicKey, dm.room, dm.lastText)
                            dm.copy(lastText = preview)
                        } else {
                            dm
                        }
                    }
                }
            }
            chatOnline = true
            chatError = null
        } catch (e: Exception) {
            chatOnline = false
            chatError = "OFFLINE: ${e.message?.take(60) ?: "Cannot reach chat server"}"
        }
    }

    private fun createPrivateChatRoom() {
        lifecycleScope.launch {
            try {
                val code = withChatSession { token ->
                    UltraAmpChatClient.createPrivateRoom(chatServerUrl, chatClientId, token, chatHandle)
                }
                val passphrase = UltraAmpChatCrypto.generateRoomPassphrase()
                UltraAmpPrefs.setChatRoomPassphrase(this@MainActivity, code, passphrase)
                chatRoom = code
                chatRoomLabel = code
                chatPeerPublicKey = ""
                chatRoomPassphrase = passphrase
                UltraAmpPrefs.setChatRoom(this@MainActivity, code)
                chatLatestId = 0L
                chatMessages = emptyList()
                Toast.makeText(
                    this@MainActivity,
                    "Private room $code created — E2EE KEY: $passphrase",
                    Toast.LENGTH_LONG
                ).show()
                pollChatOnce(fetchDirectory = true)
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Could not create room: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun sendChatMessage(text: String) {
        val room = chatRoom
        val np = currentNowPlayingTitle()
        lifecycleScope.launch {
            try {
                val (wireText, wasEncrypted) = withContext(Dispatchers.Default) {
                    encryptOutgoingText(room, text)
                }
                val msg = withChatSession { token ->
                    UltraAmpChatClient.sendMessage(
                        baseUrl = chatServerUrl,
                        clientId = chatClientId,
                        sessionToken = token,
                        handle = chatHandle,
                        room = room,
                        text = wireText,
                        nowPlaying = np
                    )
                }
                val displayMsg = msg.copy(text = text, encrypted = wasEncrypted)
                if (room == chatRoom && chatMessages.none { it.id == displayMsg.id }) {
                    chatMessages = (chatMessages + displayMsg).takeLast(120)
                    if (displayMsg.id > chatLatestId) chatLatestId = displayMsg.id
                }
                chatOnline = true
                chatError = null
            } catch (e: Exception) {
                chatError = e.message ?: "Send failed"
                Toast.makeText(this@MainActivity, "Send failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun shareNowPlayingToChat() {
        val t = tracks.getOrNull(currentIndex) ?: return
        val title = currentNowPlayingTitle()
        val url = if (t.isStream) t.streamUrl else ""
        val room = chatRoom
        val plain = if (url.isNotBlank()) "Listening to a live stream:" else "Currently spinning:"
        lifecycleScope.launch {
            try {
                val (wireText, wasEncrypted) = withContext(Dispatchers.Default) {
                    encryptOutgoingText(room, plain)
                }
                val msg = withChatSession { token ->
                    UltraAmpChatClient.sendMessage(
                        baseUrl = chatServerUrl,
                        clientId = chatClientId,
                        sessionToken = token,
                        handle = chatHandle,
                        room = room,
                        text = wireText,
                        trackTitle = title,
                        trackUrl = url,
                        nowPlaying = title
                    )
                }
                val displayMsg = msg.copy(text = plain, encrypted = wasEncrypted)
                if (room == chatRoom && chatMessages.none { it.id == displayMsg.id }) {
                    chatMessages = (chatMessages + displayMsg).takeLast(120)
                    if (displayMsg.id > chatLatestId) chatLatestId = displayMsg.id
                }
                chatOnline = true
                chatError = null
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Share failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun playSharedTrackFromChat(title: String, url: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                MediaImporter.addRadioStream(db, url, title)
            }
            when (res) {
                is ImportResult.Added -> {
                    val plId = activePlaylistId
                    val (all, active) = withContext(Dispatchers.IO) {
                        if (plId != null) db.addTracksToPlaylist(plId, listOf(res.track.sha256))
                        db.getAllTracks() to db.getTracksForPlaylist(plId)
                    }
                    allTracks = all
                    tracks = applyPlaylistSort(active)
                    val idx = tracks.indexOfFirst { it.sha256 == res.track.sha256 }
                    if (idx >= 0) playAtIndex(idx)
                    Toast.makeText(this@MainActivity, "Playing shared stream: ${res.track.title}", Toast.LENGTH_SHORT).show()
                }
                is ImportResult.Duplicate -> {
                    var idx = tracks.indexOfFirst { it.streamUrl == url }
                    if (idx < 0) {
                        val existing = allTracks.firstOrNull { it.streamUrl == url }
                        if (existing != null) {
                            val plId = activePlaylistId
                            if (plId != null) {
                                val updated = withContext(Dispatchers.IO) {
                                    db.addTracksToPlaylist(plId, listOf(existing.sha256))
                                    db.getTracksForPlaylist(plId)
                                }
                                tracks = applyPlaylistSort(updated)
                            } else {
                                tracks = applyPlaylistSort(allTracks)
                            }
                            idx = tracks.indexOfFirst { it.sha256 == existing.sha256 }
                        }
                    }
                    if (idx >= 0) {
                        playAtIndex(idx)
                        Toast.makeText(this@MainActivity, "Playing: $title", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this@MainActivity, "Station already in library", Toast.LENGTH_SHORT).show()
                    }
                }
                is ImportResult.Failed -> {
                    Toast.makeText(this@MainActivity, "Invalid shared stream URL", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun applyPlaylistSort(list: List<Track>): List<Track> = when (playlistSortMode) {
        1 -> list.sortedBy { it.title.lowercase() }
        2 -> list.sortedWith(compareBy<Track> { it.artist.lowercase() }.thenBy { it.title.lowercase() })
        3 -> list.sortedByDescending { it.durationMs }
        4 -> list.sortedWith(compareByDescending<Track> { it.isFavorite }.thenBy { it.title.lowercase() })
        else -> list
    }

    private fun toggleFavoriteTrack(track: Track) {
        val plId = activePlaylistId
        lifecycleScope.launch {
            val (newFav, all, active) = withContext(Dispatchers.IO) {
                val fav = db.toggleFavorite(track.sha256)
                Triple(fav, db.getAllTracks(), db.getTracksForPlaylist(plId))
            }
            allTracks = all
            tracks = applyPlaylistSort(active)
            if (playlistSortMode == 4) {
                syncControllerQueueToActiveTracks(preserveCurrentIfPresent = true)
                syncPlayerIndices(autoOpenVideo = false)
            }
            Toast.makeText(
                this@MainActivity,
                if (newFav) "★ Favorited: ${track.title}" else "Removed favorite: ${track.title}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_VIEW) return
        val uri = incoming.data ?: return
        incoming.data = null
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                MediaImporter.importUri(applicationContext, db, uri)
            }
            when (res) {
                is ImportResult.Added -> {
                    val plId = activePlaylistId
                    val (all, active) = withContext(Dispatchers.IO) {
                        if (plId != null) db.addTracksToPlaylist(plId, listOf(res.track.sha256))
                        db.getAllTracks() to db.getTracksForPlaylist(plId)
                    }
                    allTracks = all
                    tracks = applyPlaylistSort(active)
                    val idx = tracks.indexOfFirst { it.sha256 == res.track.sha256 }
                    if (idx >= 0) playAtIndex(idx)
                }
                is ImportResult.Duplicate -> {
                    val baseTitle = res.fileName.substringBeforeLast(".")
                    val matcher: (Track) -> Boolean = {
                        it.filePath == uri.toString() || it.title.equals(baseTitle, ignoreCase = true)
                    }
                    var idx = tracks.indexOfFirst(matcher)
                    if (idx < 0) {
                        val all = allTracks.ifEmpty {
                            withContext(Dispatchers.IO) { db.getAllTracks() }
                        }
                        allTracks = all
                        val existing = all.firstOrNull(matcher)
                        if (existing != null) {
                            val plId = activePlaylistId
                            val updated = withContext(Dispatchers.IO) {
                                if (plId != null) db.addTracksToPlaylist(plId, listOf(existing.sha256))
                                db.getTracksForPlaylist(plId)
                            }
                            tracks = applyPlaylistSort(updated)
                            idx = tracks.indexOfFirst { it.sha256 == existing.sha256 }
                        }
                    }
                    if (idx >= 0) {
                        playAtIndex(idx)
                    } else {
                        Toast.makeText(this@MainActivity, "Already in library: ${res.fileName}", Toast.LENGTH_SHORT).show()
                    }
                }
                is ImportResult.Failed -> {
                    Toast.makeText(this@MainActivity, "Could not open media: ${res.fileName}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
