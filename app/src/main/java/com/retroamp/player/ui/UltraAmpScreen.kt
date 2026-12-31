package com.retroamp.player.ui

import com.retroamp.player.data.CustomPaintThemeStore
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import com.retroamp.player.data.AlbumArtLoader
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.view.Surface
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.view.WindowManager
import android.view.TextureView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.platform.LocalDensity
import androidx.media3.common.VideoSize
import com.retroamp.player.data.CatalogItem
import com.retroamp.player.data.DeviceMediaFile
import com.retroamp.player.data.Playlist
import com.retroamp.player.data.UltraAmpPrefs
import com.retroamp.player.data.ChatDmThread
import com.retroamp.player.data.ChatMessage
import com.retroamp.player.data.ChatRoom
import com.retroamp.player.data.ChatUser
import com.retroamp.player.BuildConfig
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.Track
import com.retroamp.player.data.VisCustomConfig
import com.retroamp.player.service.AudioVisAnalyzer
import com.retroamp.player.data.LrcLine
import com.retroamp.player.data.LrcLyricsLoader
import com.retroamp.player.service.AudioEqController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.sin
import kotlin.random.Random

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
fun UltraAmpScreen(
    tracks: List<Track>,
    currentIndex: Int,
    selectedIndex: Int,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    volume: Float,
    shuffleEnabled: Boolean,
    repeatOneEnabled: Boolean,
    showVideo: Boolean,
    fullscreenVideo: Boolean,
    showEq: Boolean,
    showVis: Boolean,
    fullscreenVis: Boolean,
    visPresetIndex: Int,
    visAutoCycle: Boolean,
    visCycleSeconds: Int,
    visSensitivity: Float,
    visEcoFps: Boolean,
    visBrightness: Float,
    visSpeed: Float,
    visTrails: Float,
    visColorMode: Int,
    visParticlesMode: Int,
    vis3dMode: Boolean,
    visCustomConfig: VisCustomConfig,
    skinId: Int,
    playerStyleId: Int,
    activeRemotePack: InstalledRemotePack?,
    activeRemotePackSlug: String,
    customPrimaryHue: Float,
    customAccentHue: Float,
    customSaturation: Float,
    liveSkinEffect: Int,
    liveSkinSpeed: Float,
    videoFitMode: Int,
    tilt3dSensitivity: Float,
    video3dCurve: Float,
    video3dFillMode: Int,
    allow3dAutoRotate: Boolean,
    hapticTouchEnabled: Boolean,
    playbackSpeed: Float,
    sleepTimerMinutesRemaining: Int,
    keepScreenAwake: Boolean,
    resumeLastTrack: Boolean,
    copyLocalFiles: Boolean,
    offlineStorageMb: String,
    batteryUnrestricted: Boolean,
    showPrefsDialog: Boolean,
    readyUpdateTag: String? = null,
    onInstallReadyUpdate: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    eqEnabled: Boolean,
    eqPresetName: String,
    eqBandLabels: List<String>,
    eqBandLevels: List<Float>,
    eqPreamp: Float,
    stereoBalance: Float,
    activeOutputRouteLabel: String = "SPK",
    autoOutputEqEnabled: Boolean = true,
    onToggleAutoOutputEq: () -> Unit = {},
    playlistSortMode: Int,
    isImporting: Boolean,
    pendingDeleteTrack: Track?,
    showUrlDialog: Boolean,
    previewingItemId: String?,
    previewingTitle: String?,
    downloadingItemIds: Set<String>,
    savedItemIds: Set<String>,
    playlists: List<Playlist>,
    activePlaylistId: Long?,
    activePlaylistName: String,
    allTracks: List<Track>,
    showPlaylistDialog: Boolean,
    showDeviceScannerDialog: Boolean,
    deviceMediaFiles: List<DeviceMediaFile>,
    isScanningDevice: Boolean,
    player: Player?,
    onSelectTrack: (Int) -> Unit,
    onPlayTrack: (Int) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleVideo: () -> Unit,
    onOpenFullscreenVideo: () -> Unit,
    onDismissFullscreenVideo: () -> Unit,
    onToggleEqWindow: () -> Unit,
    onToggleVisWindow: () -> Unit,
    onPrevVisPreset: () -> Unit,
    onCycleVisPreset: () -> Unit,
    onToggleVisAutoCycle: () -> Unit,
    onOpenFullscreenVis: () -> Unit,
    onDismissFullscreenVis: () -> Unit,
    onFullscreenHudVisibilityChanged: (Boolean) -> Unit,
    onOpenPrefs: () -> Unit,
    onDismissPrefs: () -> Unit,
    onCloseApp: () -> Unit,
    onSelectSkin: (Int) -> Unit,
    onSelectPlayerStyle: (Int) -> Unit,
    onSelectRemotePack: (String) -> Unit,
    onChangeCustomPrimaryHue: (Float) -> Unit,
    onChangeCustomAccentHue: (Float) -> Unit,
    onChangeCustomSaturation: (Float) -> Unit,
    onSelectLiveSkinEffect: (Int) -> Unit,
    onSelectLiveSkinSpeed: (Float) -> Unit,
    onSelectVideoFitMode: (Int) -> Unit,
    onSelectTilt3dSensitivity: (Float) -> Unit,
    onSelectVideo3dCurve: (Float) -> Unit,
    onSelectVideo3dFillMode: (Int) -> Unit,
    onToggleAllow3dAutoRotate: () -> Unit,
    onToggleHapticTouch: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleResumeLast: () -> Unit,
    onSelectVisCycleSeconds: (Int) -> Unit,
    onSelectVisSensitivity: (Float) -> Unit,
    onToggleVisEcoFps: () -> Unit,
    onSelectVisBrightness: (Float) -> Unit,
    onSelectVisSpeed: (Float) -> Unit,
    onSelectVisTrails: (Float) -> Unit,
    onSelectVisColorMode: (Int) -> Unit,
    onSelectVisParticlesMode: (Int) -> Unit,
    onToggleVis3dMode: () -> Unit,
    onSelectVisPreset: (Int) -> Unit,
    onUpdateVisCustomConfig: (VisCustomConfig) -> Unit,
    onToggleCopyLocalFiles: () -> Unit,
    onVerifyLibrary: () -> Unit,
    onResetEq: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onToggleEqEnabled: () -> Unit,
    onCycleEqPreset: () -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onEqPreampChange: (Float) -> Unit,
    onStereoBalanceChange: (Float) -> Unit,
    onSaveCustomEqPreset: () -> Unit,
    onCyclePlaylistSort: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddFiles: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onDismissUrlDialog: () -> Unit,
    onPreviewCatalogItem: (CatalogItem) -> Unit,
    onStopPreview: () -> Unit,
    onDownloadCatalogItem: (CatalogItem) -> Unit,
    onSaveRadioCatalogItem: (CatalogItem) -> Unit,
    onDownloadUrl: (String, String) -> Unit,
    onAddRadioStream: (String, String) -> Unit,
    onOpenPlaylistDialog: () -> Unit,
    onDismissPlaylistDialog: () -> Unit,
    onSelectPlaylist: (Long?) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddLibraryTracksToActive: (List<String>) -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onDismissDeviceScanner: () -> Unit,
    onRescanDevice: () -> Unit,
    onImportDeviceMedia: (List<DeviceMediaFile>) -> Unit,
    onMoveSelectedUp: () -> Unit,
    onMoveSelectedDown: () -> Unit,
    onToggleMute: () -> Unit,
    showChat: Boolean,
    chatClientId: String,
    chatHandle: String,
    chatRoom: String,
    chatRoomLabel: String,
    chatRoomPassphrase: String,
    chatE2eeActive: Boolean,
    chatOnline: Boolean,
    chatError: String?,
    chatRooms: List<ChatRoom>,
    chatMessages: List<ChatMessage>,
    chatOnlineUsers: List<ChatUser>,
    chatDmThreads: List<ChatDmThread>,
    chatMutedUserIds: Set<String>,
    onToggleChat: () -> Unit,
    onSelectChatRoom: (String, String) -> Unit,
    onCreatePrivateChatRoom: () -> Unit,
    onSetChatRoomPassphrase: (String, String) -> Unit,
    onOpenChatDm: (ChatUser) -> Unit,
    onOpenChatDmThread: (ChatDmThread) -> Unit,
    onToggleMuteChatUser: (String) -> Unit,
    onSendChatMessage: (String) -> Unit,
    onShareNowPlayingToChat: () -> Unit,
    onPlaySharedTrackFromChat: (String, String) -> Unit,
    onUpdateChatHandle: (String) -> Unit,
    onRefreshChat: () -> Unit,
    onDeleteSelected: () -> Unit,
    onConfirmDelete: (Track) -> Unit,
    onDismissDelete: () -> Unit
) {
    val activeTrack = tracks.getOrNull(currentIndex)
    var oscMode by remember { mutableStateOf(false) }
    var showRemainingTime by remember { mutableStateOf(false) }
    val view = LocalView.current
    var isDraggingSeek by remember { mutableStateOf(false) }
    var showVisCustomizer by remember { mutableStateOf(false) }
    var showThemePaintEditor by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val communityEnabled = remember(showPrefsDialog) { UltraAmpPrefs.getCommunityEnabled(context) }
    val paintRev = CustomPaintThemeStore.revision
    var paintCfg by remember { mutableStateOf(CustomPaintThemeStore.cachedConfig) }
    var paintedSkinBmp by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(paintRev) {
        val (loadedCfg, loadedBmp) = withContext(Dispatchers.IO) {
            val cfg = CustomPaintThemeStore.loadConfig(context)
            val bmp = if (cfg.showPaintOverlay) {
                CustomPaintThemeStore.loadPaintBitmap(context)?.asImageBitmap()
            } else {
                null
            }
            cfg to bmp
        }
        paintCfg = loadedCfg
        paintedSkinBmp = loadedBmp
    }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showPlaylistFilter by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }
    val playlistListState = rememberLazyListState()

    val safeDuration = durationMs.coerceAtLeast(1L)
    val displayPositionMs = if (isDraggingSeek) (dragFraction * safeDuration).toLong() else positionMs

    var lrcLines by remember { mutableStateOf<List<LrcLine>>(emptyList()) }
    LaunchedEffect(activeTrack?.filePath) {
        val path = activeTrack?.filePath
        lrcLines = withContext(Dispatchers.IO) { LrcLyricsLoader.loadSidecarLrc(path) }
    }
    val activeLyric = remember(lrcLines, displayPositionMs) {
        LrcLyricsLoader.activeLineAt(lrcLines, displayPositionMs)?.text
    }

    @Suppress("DEPRECATION")
    val screenLifecycleOwner = LocalLifecycleOwner.current
    var limiterActive by remember { mutableStateOf(false) }
    LaunchedEffect(screenLifecycleOwner, showEq, isPlaying) {
        if (!showEq) {
            limiterActive = false
            return@LaunchedEffect
        }
        screenLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                limiterActive = AudioEqController.isLimiterActive()
                delay(120L)
            }
        }
    }

    val indexedFilteredTracks = remember(tracks, filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) {
            tracks.mapIndexed { idx, t -> idx to t }
        } else {
            tracks.mapIndexedNotNull { idx, t ->
                if (t.displayLabel.lowercase().contains(q)) idx to t else null
            }
        }
    }

    LaunchedEffect(currentIndex, indexedFilteredTracks.size) {
        if (currentIndex >= 0) {
            val visiblePos = indexedFilteredTracks.indexOfFirst { it.first == currentIndex }
            if (visiblePos >= 0) {
                playlistListState.animateScrollToItem(visiblePos)
            }
        }
    }

    val fullSkinMode = remember(playerStyleId) { FullSkinMode.fromStyleId(playerStyleId) }
    LaunchedEffect(activeRemotePack?.spec?.slug, playerStyleId, skinId, customPrimaryHue, customAccentHue, customSaturation, liveSkinEffect, paintRev) {
        if (activeRemotePack != null) {
            UltraAmpColors.applyRemoteDeckPalette(activeRemotePack.spec)
        } else {
            UltraAmpColors.applySkin(skinId, customPrimaryHue, customAccentHue, customSaturation, liveSkinEffect)
            if (playerStyleId != 0) {
                val deckSpec = PlayerDeckCatalog.findById(playerStyleId)
                UltraAmpColors.applyBuiltInDeckMetadata(deckSpec.displayName, deckSpec.category)
                UltraAmpColors.applyBuiltInDeckPalette(fullSkinMode)
            }
        }
        UltraAmpColors.setLiveOverlayState(skinId == UltraAmpColors.SKIN_LIVE, liveSkinEffect)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .ultraAmpLiveChassisBackground(outer = true)
    ) {
        val activePaintedBmp = paintedSkinBmp
        if (activePaintedBmp != null && paintCfg.showPaintOverlay && paintCfg.paintOverlayAlpha > 0.01f) {
            Image(
                bitmap = activePaintedBmp,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                alpha = paintCfg.paintOverlayAlpha,
                modifier = Modifier.fillMaxSize()
            )
        }
    if (activeRemotePack != null) {
        RemotePlayerDeckPlayer(
            pack = activeRemotePack,
            tracks = tracks,
            indexedTracks = indexedFilteredTracks,
            currentIndex = currentIndex,
            selectedIndex = selectedIndex,
            isPlaying = isPlaying,
            positionMs = displayPositionMs,
            durationMs = durationMs,
            shuffleEnabled = shuffleEnabled,
            repeatOneEnabled = repeatOneEnabled,
            volume = volume,
            eqEnabled = eqEnabled,
            eqPresetName = eqPresetName,
            eqBandLabels = eqBandLabels,
            eqBandLevels = eqBandLevels,
            eqPreamp = eqPreamp,
            stereoBalance = stereoBalance,
            playbackSpeed = playbackSpeed,
            sleepTimerMinutesRemaining = sleepTimerMinutesRemaining,
            activeOutputRouteLabel = activeOutputRouteLabel,
            autoOutputEqEnabled = autoOutputEqEnabled,
            activeLyric = activeLyric,
            readyUpdateTag = readyUpdateTag,
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onStop = onStop,
            onNext = onNext,
            onSeek = onSeek,
            onVolumeChange = onVolumeChange,
            onToggleMute = onToggleMute,
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onToggleEqEnabled = onToggleEqEnabled,
            onCycleEqPreset = onCycleEqPreset,
            onResetEq = onResetEq,
            onEqBandChange = onEqBandChange,
            onEqPreampChange = onEqPreampChange,
            onStereoBalanceChange = onStereoBalanceChange,
            onSelectSpeed = onSelectSpeed,
            onSetSleepTimer = onSetSleepTimer,
            onToggleAutoOutputEq = onToggleAutoOutputEq,
            onCycleVisPreset = onCycleVisPreset,
            onOpenFullscreenVis = onOpenFullscreenVis,
            onOpenFullscreenVideo = onOpenFullscreenVideo,
            onCyclePlaylistSort = onCyclePlaylistSort,
            onToggleFavorite = onToggleFavorite,
            onInstallReadyUpdate = onInstallReadyUpdate,
            onOpenPrefs = onOpenPrefs,
            onToggleChat = onToggleChat,
            onAddFiles = onAddFiles,
            onOpenDeviceScanner = onOpenDeviceScanner,
            onOpenUrlDialog = onOpenUrlDialog,
            onOpenPlaylistDialog = onOpenPlaylistDialog,
            onCloseApp = onCloseApp
        )
        if (showChat && communityEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA000000))
                    .systemBarsPadding()
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                UltraAmpChatPanel(
                    myClientId = chatClientId,
                    myHandle = chatHandle,
                    activeRoom = chatRoom,
                    activeRoomLabel = chatRoomLabel,
                    activeRoomPassphrase = chatRoomPassphrase,
                    isE2eeActive = chatE2eeActive,
                    isOnline = chatOnline,
                    statusError = chatError,
                    rooms = chatRooms,
                    messages = chatMessages,
                    onlineUsers = chatOnlineUsers,
                    dmThreads = chatDmThreads,
                    mutedUserIds = chatMutedUserIds,
                    canShareNowPlaying = activeTrack != null,
                    onSelectRoom = onSelectChatRoom,
                    onCreatePrivateRoom = onCreatePrivateChatRoom,
                    onSetRoomPassphrase = onSetChatRoomPassphrase,
                    onOpenDm = onOpenChatDm,
                    onOpenDmThread = onOpenChatDmThread,
                    onToggleMuteUser = onToggleMuteChatUser,
                    onSendMessage = onSendChatMessage,
                    onShareNowPlaying = onShareNowPlayingToChat,
                    onPlaySharedTrack = onPlaySharedTrackFromChat,
                    onUpdateHandle = onUpdateChatHandle,
                    onRefresh = onRefreshChat,
                    onClose = onToggleChat
                )
            }
        }
    } else if (fullSkinMode != FullSkinMode.NONE) {
        UltraAmpFullSkinPlayer(
            mode = fullSkinMode,
            tracks = tracks,
            indexedTracks = indexedFilteredTracks,
            currentIndex = currentIndex,
            selectedIndex = selectedIndex,
            activePlaylistName = activePlaylistName,
            isPlaying = isPlaying,
            positionMs = displayPositionMs,
            durationMs = durationMs,
            shuffleEnabled = shuffleEnabled,
            repeatOneEnabled = repeatOneEnabled,
            volume = volume,
            onVolumeChange = onVolumeChange,
            eqEnabled = eqEnabled,
            eqPresetName = eqPresetName,
            eqBandLabels = eqBandLabels,
            eqBandLevels = eqBandLevels,
            showChat = showChat,
            playlistListState = playlistListState,
            onSelectTrack = onSelectTrack,
            onPlayTrack = onPlayTrack,
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeek = onSeek,
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onToggleEqEnabled = onToggleEqEnabled,
            onCycleEqPreset = onCycleEqPreset,
            onEqBandChange = onEqBandChange,
            onOpenFullscreenVis = onOpenFullscreenVis,
            onOpenPrefs = onOpenPrefs,
            onToggleChat = onToggleChat,
            onAddFiles = onAddFiles,
            onOpenDeviceScanner = onOpenDeviceScanner,
            onOpenUrlDialog = onOpenUrlDialog,
            onOpenPlaylistDialog = onOpenPlaylistDialog,
            onCloseApp = onCloseApp,
            playbackSpeed = playbackSpeed,
            onSelectSpeed = onSelectSpeed,
            onStop = onStop,
            onToggleFavorite = onToggleFavorite,
            onSelectPlayerStyle = onSelectPlayerStyle,
            onMoveSelectedUp = onMoveSelectedUp,
            onMoveSelectedDown = onMoveSelectedDown,
            onDeleteSelected = onDeleteSelected,
            onOpenThemeEditor = { showThemePaintEditor = true },
            player = player,
            visState = UnifiedVisualizerState(
                presetIndex = visPresetIndex,
                sensitivity = visSensitivity,
                ecoFps = visEcoFps,
                brightness = visBrightness,
                speedScale = visSpeed,
                trailLevel = visTrails,
                colorMode = visColorMode,
                particleMode = visParticlesMode,
                vis3dMode = vis3dMode,
                tilt3dSensitivity = tilt3dSensitivity,
                curveDepth = video3dCurve,
                customConfig = visCustomConfig
            ),
            onPrevVisPreset = onPrevVisPreset,
            onCycleVisPreset = onCycleVisPreset,
            onSelectVisPreset = onSelectVisPreset
        )
        if (showChat && communityEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA000000))
                    .systemBarsPadding()
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                UltraAmpChatPanel(
                    myClientId = chatClientId,
                    myHandle = chatHandle,
                    activeRoom = chatRoom,
                    activeRoomLabel = chatRoomLabel,
                    activeRoomPassphrase = chatRoomPassphrase,
                    isE2eeActive = chatE2eeActive,
                    isOnline = chatOnline,
                    statusError = chatError,
                    rooms = chatRooms,
                    messages = chatMessages,
                    onlineUsers = chatOnlineUsers,
                    dmThreads = chatDmThreads,
                    mutedUserIds = chatMutedUserIds,
                    canShareNowPlaying = activeTrack != null,
                    onSelectRoom = onSelectChatRoom,
                    onCreatePrivateRoom = onCreatePrivateChatRoom,
                    onSetRoomPassphrase = onSetChatRoomPassphrase,
                    onOpenDm = onOpenChatDm,
                    onOpenDmThread = onOpenChatDmThread,
                    onToggleMuteUser = onToggleMuteChatUser,
                    onSendMessage = onSendChatMessage,
                    onShareNowPlaying = onShareNowPlayingToChat,
                    onPlaySharedTrack = onPlaySharedTrackFromChat,
                    onUpdateHandle = onUpdateChatHandle,
                    onRefresh = onRefreshChat,
                    onClose = onToggleChat
                )
            }
        }
    } else {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(6.dp)
    ) {
        // ============================================================
        // WINDOW 1: CLASSIC ULTRA-AMP MAIN DECK
        // ============================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .ultraAmpLiveChassisBackground(outer = false)
                .ultraAmpBevel(recessed = false)
                .padding(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val sleepTag = if (sleepTimerMinutesRemaining > 0) " [${sleepTimerMinutesRemaining}m]" else ""
                    UltraAmpTitleBar("ULTRA-AMP v${BuildConfig.VERSION_NAME}$sleepTag")
                }
                UltraAmpButton(
                    label = "PREFS",
                    onClick = onOpenPrefs,
                    active = showPrefsDialog,
                    fontSize = 9.sp
                )
                UltraAmpButton(
                    label = "EXIT",
                    onClick = onCloseApp,
                    active = false,
                    fontSize = 9.sp
                )
            }
            Spacer(Modifier.height(4.dp))

            // LCD Row: Timer + Spectrum Analyzer on left, Marquee + Badges + Volume on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Recessed Black LCD + Spectrum Box
                Column(
                    modifier = Modifier
                        .width(146.dp)
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = if (showRemainingTime) "Show elapsed time" else "Show remaining time"; role = Role.Button }
                            .clickable { showRemainingTime = !showRemainingTime },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPlaying) "▶" else "■",
                            color = if (isPlaying) UltraAmpColors.NeonGreen else UltraAmpColors.AmberPeak,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                        val timeString = if (activeTrack?.isStream == true) {
                            "LIVE"
                        } else if (showRemainingTime && durationMs > 0L) {
                            "-${formatTime((durationMs - displayPositionMs).coerceAtLeast(0L))}"
                        } else {
                            formatTime(displayPositionMs)
                        }
                        Text(
                            text = timeString,
                            color = UltraAmpColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    SpectrumAnalyzer(
                        isPlaying = isPlaying,
                        oscilloscopeMode = oscMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .semantics { contentDescription = if (oscMode) "Switch analyzer to spectrum bars" else "Switch analyzer to oscilloscope"; role = Role.Button }
                            .clickable { oscMode = !oscMode }
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Right Display: Scrolling Marquee + Badges + Classic Volume Bar
                val uiContext = LocalContext.current
                var albumArtBitmap by remember(activeTrack?.sha256) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(activeTrack?.sha256, activeTrack?.filePath, activeTrack?.isStream) {
                    val localPath = if (activeTrack != null && !activeTrack.isStream) activeTrack.filePath else null
                    albumArtBitmap = AlbumArtLoader.load(uiContext, localPath, maxSizePx = 192)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(UltraAmpColors.LcdBlack)
                            .ultraAmpBevel(recessed = true)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val art = albumArtBitmap
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(UltraAmpColors.ChassisDark)
                                .ultraAmpBevel(recessed = true),
                            contentAlignment = Alignment.Center
                        ) {
                            if (art != null) {
                                Image(
                                    bitmap = art.asImageBitmap(),
                                    contentDescription = activeTrack?.let { "Album art for ${it.title}" } ?: "Album art",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = "♫",
                                    color = UltraAmpColors.NeonGreen.copy(alpha = 0.65f),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp,
                                    modifier = Modifier.semantics {
                                        contentDescription = "No embedded album art"
                                    }
                                )
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                        val marqueeText = when {
                            isImporting -> "IMPORTING & HASHING MEDIA (SHA-256)... PLEASE WAIT   ***   "
                            activeTrack != null -> {
                                val tag = when {
                                    activeTrack.isStream -> "LIVE RADIO"
                                    else -> formatTime(activeTrack.durationMs)
                                }
                                "${currentIndex + 1}. ${activeTrack.displayLabel} ($tag)   ***   "
                            }
                            else -> "ULTRA-AMP OFFLINE PLAYER - TAP + ADD OR + URL TO LOAD MEDIA   ***   "
                        }
                        Text(
                            text = marqueeText,
                            color = UltraAmpColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LcdBadge("${activeTrack?.bitrateKbps ?: 0}", "kbps")
                        LcdBadge("${activeTrack?.sampleRateKhz ?: 0}", "kHz")
                        Spacer(Modifier.weight(1f))
                        val modeBadge = when {
                            activeTrack?.isStream == true -> "RADIO"
                            activeTrack?.isVideo == true -> "VIDEO"
                            else -> "STEREO"
                        }
                        Text(
                            text = modeBadge,
                            color = if (activeTrack != null) UltraAmpColors.NeonGreen else UltraAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }

                    if (!readyUpdateTag.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF142A1B))
                        .border(1.dp, UltraAmpColors.NeonGreen)
                        .clickable { onInstallReadyUpdate() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "★ UPDATE $readyUpdateTag READY — TAP TO INSTALL",
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    UltraAmpButton(
                        label = "X",
                        onClick = onDismissUpdateBanner,
                        fontSize = 8.sp
                    )
                }
            }

            Spacer(Modifier.height(5.dp))

                    // Classic Ultra-Amp Green-Yellow-Red Volume Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (volume <= 0.001f) "MUTE" else "VOL",
                            color = if (volume <= 0.001f) UltraAmpColors.TitleBarGold else Color(0xFFB7BED6),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.semantics { contentDescription = if (volume <= 0.001f) "Unmute audio" else "Mute audio"; role = Role.Button }.clickable { onToggleMute() }
                        )
                        Spacer(Modifier.width(4.dp))
                        UltraAmpVolumeBar(
                            volume = volume,
                            onVolumeChange = onVolumeChange,
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (!activeLyric.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "♪ $activeLyric",
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            // Custom Classic Ultra-Amp Rectangular Beveled Seek Bar
            val progress = if (isDraggingSeek) {
                dragFraction
            } else {
                (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            }
            UltraAmpSeekBar(
                progress = progress,
                enabled = activeTrack?.isStream != true,
                onDrag = { frac ->
                    isDraggingSeek = true
                    dragFraction = frac
                },
                onCommit = { frac ->
                    onSeek((frac * safeDuration).toLong())
                    isDraggingSeek = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            )

            Spacer(Modifier.height(5.dp))

            // Transport Controls (Combined Play/Pause for larger touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UltraAmpButton("|<", onPrev, Modifier.weight(1f), contentDescriptionText = "Previous track")
                UltraAmpButton(
                    if (isPlaying) "||" else "▶",
                    onPlayPause,
                    Modifier.weight(1.25f),
                    active = isPlaying,
                    contentDescriptionText = if (isPlaying) "Pause" else "Play"
                )
                UltraAmpButton("■", onStop, Modifier.weight(1f), contentDescriptionText = "Stop playback")
                UltraAmpButton(">|", onNext, Modifier.weight(1f), contentDescriptionText = "Next track")
                UltraAmpButton("⏏", onAddFiles, Modifier.weight(1f), contentDescriptionText = "Add media files")
            }

            Spacer(Modifier.height(4.dp))

            // Mode Toggles (SHUF, REP 1, EQ, VIS, VID)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                UltraAmpButton("SHUF", onToggleShuffle, Modifier.weight(1f), active = shuffleEnabled, fontSize = 10.sp, contentDescriptionText = if (shuffleEnabled) "Disable shuffle" else "Enable shuffle")
                UltraAmpButton(if (repeatOneEnabled) "REP 1" else "REP", onToggleRepeat, Modifier.weight(1f), active = repeatOneEnabled, fontSize = 10.sp, contentDescriptionText = if (repeatOneEnabled) "Repeat one enabled" else "Toggle repeat mode")
                UltraAmpButton("EQ", onToggleEqWindow, Modifier.weight(1f), active = showEq, fontSize = 10.sp, contentDescriptionText = if (showEq) "Hide equalizer" else "Show equalizer")
                UltraAmpButton("VIS", onToggleVisWindow, Modifier.weight(1f), active = showVis, fontSize = 10.sp, contentDescriptionText = if (showVis) "Hide visualizer" else "Show visualizer")
                UltraAmpButton("VID", onToggleVideo, Modifier.weight(1f), active = showVideo, fontSize = 10.sp, contentDescriptionText = if (showVideo) "Hide video player" else "Show video player")
                if (communityEnabled) {
                    UltraAmpButton("CHAT", onToggleChat, Modifier.weight(1f), active = showChat, fontSize = 10.sp, contentDescriptionText = if (showChat) "Hide chat panel" else "Show chat panel")
                }
            }
        }

        // ============================================================
        // WINDOW 2: COLLAPSIBLE CLASSIC ULTRA-AMP GRAPHIC EQUALIZER (EQ)
        // ============================================================
        if (showEq) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UltraAmpColors.ChassisDark)
                    .ultraAmpBevel(recessed = false)
                    .padding(4.dp)
            ) {
                UltraAmpTitleBar("ULTRA-AMP 10-BAND EQUALIZER")
                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UltraAmpButton("ON", onToggleEqEnabled, active = eqEnabled, fontSize = 9.sp)
                    UltraAmpButton("PRESET: $eqPresetName", onCycleEqPreset, fontSize = 9.sp)
                    UltraAmpButton("SAVE", onSaveCustomEqPreset, active = eqPresetName == "CUSTOM", fontSize = 9.sp)
                    UltraAmpButton(
                        label = if (autoOutputEqEnabled) "AUTO:$activeOutputRouteLabel" else activeOutputRouteLabel,
                        onClick = onToggleAutoOutputEq,
                        active = autoOutputEqEnabled,
                        fontSize = 8.sp
                    )
                    Box(
                        modifier = Modifier
                            .background(if (limiterActive) Color(0xFFFF2A2A) else Color(0xFF2B1010))
                            .border(1.dp, if (limiterActive) Color(0xFFFF8A80) else Color(0xFF552222))
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "LIM",
                            color = if (limiterActive) Color.White else Color(0xFF774444),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.5.sp
                        )
                    }
                    EqCurvePreview(
                        levels = eqBandLevels,
                        enabled = eqEnabled,
                        modifier = Modifier
                            .weight(1f)
                            .height(24.dp)
                            .background(UltraAmpColors.LcdBlack)
                            .ultraAmpBevel(recessed = true)
                    )
                }

                Spacer(Modifier.height(5.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Preamp slider
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1.1f)
                    ) {
                        UltraAmpVerticalSlider(
                            value = eqPreamp,
                            onValueChange = onEqPreampChange,
                            modifier = Modifier
                                .width(20.dp)
                                .weight(1f)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "PRE",
                            color = if (eqEnabled) UltraAmpColors.TitleBarGold else UltraAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.sp,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(3.dp))
                    eqBandLabels.forEachIndexed { idx, label ->
                        val level = eqBandLevels.getOrElse(idx) { 0f }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            UltraAmpVerticalSlider(
                                value = level,
                                onValueChange = { v -> onEqBandChange(idx, v) },
                                modifier = Modifier
                                    .width(18.dp)
                                    .weight(1f)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = label,
                                color = if (eqEnabled) UltraAmpColors.NeonGreen else UltraAmpColors.DimGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 7.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // L/R Stereo Balance bar (tap BAL to recenter)
                val balLabel = when {
                    kotlin.math.abs(stereoBalance) < 0.05f -> "C"
                    stereoBalance < 0f -> "L${(-stereoBalance * 100).toInt()}"
                    else -> "R${(stereoBalance * 100).toInt()}"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    UltraAmpButton(
                        label = "BAL:$balLabel",
                        onClick = { onStereoBalanceChange(0f) },
                        active = kotlin.math.abs(stereoBalance) >= 0.05f,
                        fontSize = 8.sp
                    )
                    Text("L", color = UltraAmpColors.DimGreen, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    Slider(
                        value = stereoBalance,
                        onValueChange = { raw ->
                            val snapped = if (kotlin.math.abs(raw) < 0.06f) 0f else raw
                            onStereoBalanceChange(snapped)
                        },
                        valueRange = -1f..1f,
                        modifier = Modifier.weight(1f).height(22.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = UltraAmpColors.NeonGreen,
                            activeTrackColor = UltraAmpColors.NeonGreen,
                            inactiveTrackColor = UltraAmpColors.ChassisMid
                        )
                    )
                    Text("R", color = UltraAmpColors.DimGreen, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                }
            }
        }

        // ============================================================
        // WINDOW 3: COLLAPSIBLE VIDEO DECK (FOR MUSIC VIDEOS)
        // ============================================================
        if (showVideo) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UltraAmpColors.ChassisDark)
                    .ultraAmpBevel(recessed = false)
                    .padding(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        UltraAmpTitleBar("ULTRA-AMP VIDEO")
                    }
                    UltraAmpButton(label = "FULL", onClick = onOpenFullscreenVideo, fontSize = 9.sp)
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .semantics { contentDescription = "Open fullscreen video player"; role = Role.Button }
                        .clickable { onOpenFullscreenVideo() },
                    contentAlignment = Alignment.Center
                ) {
                    if (player != null && !fullscreenVideo && !fullscreenVis) {
                        var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
                        DisposableEffect(player) {
                            onDispose {
                                playerViewRef?.player = null
                            }
                        }
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    this.player = player
                                    playerViewRef = this
                                }
                            },
                            update = { view ->
                                if (view.player !== player) {
                                    view.player = player
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = "NO VIDEO ACTIVE",
                            color = UltraAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // ============================================================
        // WINDOW 3B: COLLAPSIBLE MILKDROP / AVS VISUALIZATION WINDOW
        // ============================================================
        if (showVis && !fullscreenVis && !showVisCustomizer) {
            Spacer(Modifier.height(6.dp))
            UltraAmpVisWindow(
                isPlaying = isPlaying,
                presetIndex = visPresetIndex,
                autoCycle = visAutoCycle,
                sensitivity = visSensitivity,
                ecoFps = visEcoFps,
                brightness = visBrightness,
                speedScale = visSpeed,
                trailLevel = visTrails,
                colorMode = visColorMode,
                particleMode = visParticlesMode,
                vis3dMode = vis3dMode,
                tilt3dSensitivity = tilt3dSensitivity,
                curveDepth = video3dCurve,
                customConfig = visCustomConfig,
                onToggleVis3dMode = onToggleVis3dMode,
                onPrevPreset = onPrevVisPreset,
                onCyclePreset = onCycleVisPreset,
                onToggleAutoCycle = onToggleVisAutoCycle,
                onOpenFullscreen = onOpenFullscreenVis
            )
        }

        // ============================================================
        // COLLAPSIBLE ONLINE CHAT ROOM & DIRECT MESSENGER DECK
        // ============================================================
        if (showChat && communityEnabled) {
            Spacer(Modifier.height(6.dp))
            UltraAmpChatPanel(
                myClientId = chatClientId,
                myHandle = chatHandle,
                activeRoom = chatRoom,
                activeRoomLabel = chatRoomLabel,
                activeRoomPassphrase = chatRoomPassphrase,
                isE2eeActive = chatE2eeActive,
                isOnline = chatOnline,
                statusError = chatError,
                rooms = chatRooms,
                messages = chatMessages,
                onlineUsers = chatOnlineUsers,
                dmThreads = chatDmThreads,
                mutedUserIds = chatMutedUserIds,
                canShareNowPlaying = activeTrack != null,
                onSelectRoom = onSelectChatRoom,
                onCreatePrivateRoom = onCreatePrivateChatRoom,
                onSetRoomPassphrase = onSetChatRoomPassphrase,
                onOpenDm = onOpenChatDm,
                onOpenDmThread = onOpenChatDmThread,
                onToggleMuteUser = onToggleMuteChatUser,
                onSendMessage = onSendChatMessage,
                onShareNowPlaying = onShareNowPlayingToChat,
                onPlaySharedTrack = onPlaySharedTrackFromChat,
                onUpdateHandle = onUpdateChatHandle,
                onRefresh = onRefreshChat,
                onClose = onToggleChat
            )
        }

        // ============================================================
        // WINDOW 4: CLASSIC ULTRA-AMP PLAYLIST EDITOR
        // ============================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(UltraAmpColors.ChassisDark)
                .ultraAmpBevel(recessed = false)
                .padding(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    UltraAmpTitleBar("PLAYLIST: $activePlaylistName")
                }
                val sortLbl = UltraAmpPrefs.playlistSortModes.getOrElse(playlistSortMode) { "ORD" }
                UltraAmpButton(
                    label = "SRT:$sortLbl",
                    onClick = onCyclePlaylistSort,
                    active = playlistSortMode != 0,
                    fontSize = 8.sp
                )
                UltraAmpButton(
                    label = "FIND",
                    onClick = {
                        showPlaylistFilter = !showPlaylistFilter
                        if (!showPlaylistFilter) filterQuery = ""
                    },
                    active = showPlaylistFilter || filterQuery.isNotBlank(),
                    fontSize = 8.sp
                )
                UltraAmpButton(
                    label = "LIST",
                    onClick = onOpenPlaylistDialog,
                    active = showPlaylistDialog || activePlaylistId != null,
                    fontSize = 9.sp
                )
            }

            if (showPlaylistFilter) {
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = {
                        Text(
                            "Filter tracks (tap to play, hold to select)...",
                            color = UltraAmpColors.DimGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = UltraAmpColors.LcdBlack,
                        unfocusedContainerColor = UltraAmpColors.LcdBlack,
                        focusedBorderColor = UltraAmpColors.NeonGreen,
                        unfocusedBorderColor = UltraAmpColors.BevelLight,
                        cursorColor = UltraAmpColors.NeonGreen
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(UltraAmpColors.LcdBlack)
                    .ultraAmpBevel(recessed = true)
                    .padding(4.dp)
            ) {
                if (tracks.isEmpty()) {
                    Text(
                        text = "Playlist is empty.\nTap + ADD (picker), SCAN (phone storage), + URL (Radio/Archive/Podcasts), or LIST (playlists).",
                        color = UltraAmpColors.DimGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(12.dp)
                    )
                } else if (indexedFilteredTracks.isEmpty()) {
                    Text(
                        text = "No tracks match \"$filterQuery\".",
                        color = UltraAmpColors.DimGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(12.dp)
                    )
                } else {
                    LazyColumn(
                        state = playlistListState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(indexedFilteredTracks, key = { it.second.sha256 }) { (idx, track) ->
                            val isCurrent = idx == currentIndex
                            val isSelected = idx == selectedIndex
                            val rowBg = if (isSelected) UltraAmpColors.PlaylistActiveBg else Color.Transparent
                            val textColor = if (isCurrent) UltraAmpColors.PlaylistActiveText else UltraAmpColors.PlaylistText
                            val prefix = when {
                                track.isStream -> "[RADIO] "
                                track.isVideo -> "[VID] "
                                else -> ""
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .combinedClickable(
                                        onClick = { onPlayTrack(idx) },
                                        onLongClick = { onSelectTrack(idx) }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (track.isFavorite) "★" else "☆",
                                    color = if (track.isFavorite) UltraAmpColors.TitleBarGold else UltraAmpColors.DimGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .semantics {
                                            contentDescription = if (track.isFavorite) "Unfavorite ${track.title}" else "Favorite ${track.title}"
                                            role = Role.Button
                                        }
                                        .clickable {
                                            UltraAmpHaptics.tick(view)
                                            onToggleFavorite(track)
                                        }
                                        .padding(end = 6.dp)
                                )
                                Text(
                                    text = "${idx + 1}. $prefix${track.displayLabel}",
                                    color = textColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (track.isStream) "LIVE" else formatTime(track.durationMs),
                                    color = textColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Bottom Playlist Utility Bar
            val totalMs = tracks.filterNot { it.isStream }.sumOf { it.durationMs }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UltraAmpButton(if (isImporting) "WAIT.." else "+ ADD", onAddFiles, active = isImporting, fontSize = 9.sp)
                UltraAmpButton("SCAN", onOpenDeviceScanner, active = showDeviceScannerDialog, fontSize = 9.sp)
                UltraAmpButton("+ URL", onOpenUrlDialog, active = showUrlDialog, fontSize = 9.sp)
                UltraAmpButton("▲", onMoveSelectedUp, active = selectedIndex > 0, fontSize = 9.sp)
                UltraAmpButton("▼", onMoveSelectedDown, active = selectedIndex in 0 until (tracks.size - 1), fontSize = 9.sp)
                UltraAmpButton("- REM", onDeleteSelected, fontSize = 9.sp)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(horizontal = 5.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${tracks.size} TRK / ${formatTime(totalMs)}",
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
    }

    // Delete Confirmation Dialog
    if (pendingDeleteTrack != null) {
        AlertDialog(
            onDismissRequest = onDismissDelete,
            containerColor = UltraAmpColors.ChassisDark,
            title = {
                Text(
                    text = "DELETE TRACK?",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            },
            text = {
                val scope = when { pendingDeleteTrack.isStream -> "your playlist"; pendingDeleteTrack.isExternalUri -> "your playlist (original file stays on device)"; else -> "your playlist and app storage" }
                Text(
                    text = "Remove \"${pendingDeleteTrack.displayLabel}\" from $scope?",
                    color = UltraAmpColors.NeonGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                UltraAmpButton("DELETE", { onConfirmDelete(pendingDeleteTrack) }, active = true, fontSize = 11.sp)
            },
            dismissButton = {
                UltraAmpButton("CANCEL", onDismissDelete, fontSize = 11.sp)
            }
        )
    }

    // Online Directory & + URL Dialog (Radio, Archive.org, Podcasts, Direct URL)
    if (showVisCustomizer) {
        VisualizerCustomizerDialog(
            isPlaying = isPlaying,
            visPresetIndex = visPresetIndex,
            visSensitivity = visSensitivity,
            visEcoFps = visEcoFps,
            visBrightness = visBrightness,
            visSpeed = visSpeed,
            visTrails = visTrails,
            visColorMode = visColorMode,
            visParticlesMode = visParticlesMode,
            vis3dMode = vis3dMode,
            tilt3dSensitivity = tilt3dSensitivity,
            video3dCurve = video3dCurve,
            customConfig = visCustomConfig,
            onSelectVisPreset = onSelectVisPreset,
            onSelectVisColorMode = onSelectVisColorMode,
            onSelectVisParticlesMode = onSelectVisParticlesMode,
            onToggleVis3dMode = onToggleVis3dMode,
            onUpdateCustomConfig = onUpdateVisCustomConfig,
            onDismiss = { showVisCustomizer = false }
        )
    }
    if (showThemePaintEditor) {
        ThemePaintEditorDialog(
            onApplyCustomTheme = {
                onSelectSkin(UltraAmpColors.SKIN_PAINT_CUSTOM)
            },
            onDismiss = { showThemePaintEditor = false }
        )
    }

    if (showUrlDialog) {
        OnlineBrowserDialog(
            previewingItemId = previewingItemId,
            previewingTitle = previewingTitle,
            downloadingItemIds = downloadingItemIds,
            savedItemIds = savedItemIds,
            onPreviewItem = onPreviewCatalogItem,
            onStopPreview = onStopPreview,
            onDownloadItem = onDownloadCatalogItem,
            onSaveRadioItem = onSaveRadioCatalogItem,
            onDownloadManualUrl = onDownloadUrl,
            onAddManualRadio = onAddRadioStream,
            onDismiss = onDismissUrlDialog
        )
    }

    if (showPlaylistDialog) {
        PlaylistManagerDialog(
            playlists = playlists,
            activePlaylistId = activePlaylistId,
            allTracks = allTracks,
            activePlaylistTrackHashes = tracks.map { it.sha256 }.toSet(),
            onSelectPlaylist = onSelectPlaylist,
            onCreatePlaylist = onCreatePlaylist,
            onDeletePlaylist = onDeletePlaylist,
            onAddLibraryTracksToActive = onAddLibraryTracksToActive,
            onDismiss = onDismissPlaylistDialog
        )
    }

    if (showDeviceScannerDialog) {
        DeviceMediaPickerDialog(
            files = deviceMediaFiles,
            isScanning = isScanningDevice,
            activePlaylistLabel = activePlaylistName,
            onImportSelected = onImportDeviceMedia,
            onRescan = onRescanDevice,
            onDismiss = onDismissDeviceScanner
        )
    }

    if (fullscreenVis) {
        FullscreenVisOverlay(
            isPlaying = isPlaying,
            trackLabel = activeTrack?.displayLabel ?: "ULTRA-AMP VISUALIZER",
            activeLyric = activeLyric,
            presetIndex = visPresetIndex,
            autoCycle = visAutoCycle,
            sensitivity = visSensitivity,
            ecoFps = visEcoFps,
            brightness = visBrightness,
            speedScale = visSpeed,
            trailLevel = visTrails,
            colorMode = visColorMode,
            particleMode = visParticlesMode,
            vis3dMode = vis3dMode,
            tilt3dSensitivity = tilt3dSensitivity,
            curveDepth = video3dCurve,
            customConfig = visCustomConfig,
            onToggleVis3dMode = onToggleVis3dMode,
            onPrevPreset = onPrevVisPreset,
            onCyclePreset = onCycleVisPreset,
            onToggleAutoCycle = onToggleVisAutoCycle,
            onHudVisibilityChanged = onFullscreenHudVisibilityChanged,
            onDismiss = onDismissFullscreenVis
        )
    }

    if (fullscreenVideo) {
        FullscreenVideoOverlay(
            player = player,
            trackLabel = activeTrack?.displayLabel ?: "ULTRA-AMP VIDEO",
            isPlaying = isPlaying,
            isStream = activeTrack?.isStream == true,
            positionMs = displayPositionMs,
            durationMs = safeDuration,
            videoFitMode = videoFitMode,
            tilt3dSensitivity = tilt3dSensitivity,
            video3dCurve = video3dCurve,
            video3dFillMode = video3dFillMode,
            onCycleVideoFitMode = { onSelectVideoFitMode((videoFitMode + 1) % UltraAmpPrefs.videoFitModes.size) },
            onPrev = onPrev,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onSeek = onSeek,
            onHudVisibilityChanged = onFullscreenHudVisibilityChanged,
            onDismiss = onDismissFullscreenVideo
        )
    }
    } // end root Box

    if (UltraAmpColors.isLiveOverlayActive && (playerStyleId != 0 || activeRemotePack != null)) {
        val phase = UltraAmpColors.livePhase
        val auraColors = UltraAmpColors.liveGradientColors(UltraAmpColors.liveEffectId, phase, isTitleBar = false)
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val shift = size.height * 0.25f * kotlin.math.sin(phase * 2f * kotlin.math.PI.toFloat())
            drawRect(
                brush = Brush.linearGradient(
                    colors = auraColors.map { it.copy(alpha = 0.16f) },
                    start = Offset(0f, -shift),
                    end = Offset(size.width, size.height - shift)
                )
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = auraColors.map { it.copy(alpha = 0.34f) }
                ),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6f)
            )
        }
    }

    if (showPrefsDialog) {
        PrefsDialog(
            skinId = skinId,
            playerStyleId = playerStyleId,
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
            visCycleSeconds = visCycleSeconds,
            visSensitivity = visSensitivity,
            visEcoFps = visEcoFps,
            visBrightness = visBrightness,
            visSpeed = visSpeed,
            visTrails = visTrails,
            visPresetIndex = visPresetIndex,
            visColorMode = visColorMode,
            visParticlesMode = visParticlesMode,
            vis3dMode = vis3dMode,
            visCustomConfig = visCustomConfig,
            copyLocalFiles = copyLocalFiles,
            offlineStorageMb = offlineStorageMb,
            batteryUnrestricted = batteryUnrestricted,
            totalLibraryTracks = allTracks.size,
            onSelectSkin = onSelectSkin,
            onSelectPlayerStyle = onSelectPlayerStyle,
            onSelectRemotePack = onSelectRemotePack,
            onChangeCustomPrimaryHue = onChangeCustomPrimaryHue,
            onChangeCustomAccentHue = onChangeCustomAccentHue,
            onChangeCustomSaturation = onChangeCustomSaturation,
            onSelectLiveSkinEffect = onSelectLiveSkinEffect,
            onSelectLiveSkinSpeed = onSelectLiveSkinSpeed,
            onSelectVideoFitMode = onSelectVideoFitMode,
            onSelectTilt3dSensitivity = onSelectTilt3dSensitivity,
            onSelectVideo3dCurve = onSelectVideo3dCurve,
            onSelectVideo3dFillMode = onSelectVideo3dFillMode,
            onToggleAllow3dAutoRotate = onToggleAllow3dAutoRotate,
            onToggleHapticTouch = onToggleHapticTouch,
            onSelectSpeed = onSelectSpeed,
            onSetSleepTimer = onSetSleepTimer,
            onToggleKeepAwake = onToggleKeepAwake,
            onToggleResumeLast = onToggleResumeLast,
            onSelectVisCycleSeconds = onSelectVisCycleSeconds,
            onSelectVisSensitivity = onSelectVisSensitivity,
            onToggleVisEcoFps = onToggleVisEcoFps,
            onSelectVisBrightness = onSelectVisBrightness,
            onSelectVisSpeed = onSelectVisSpeed,
            onSelectVisTrails = onSelectVisTrails,
            onSelectVisColorMode = onSelectVisColorMode,
            onSelectVisParticlesMode = onSelectVisParticlesMode,
            onToggleVis3dMode = onToggleVis3dMode,
            onSelectVisPreset = onSelectVisPreset,
            onUpdateVisCustomConfig = onUpdateVisCustomConfig,
            onOpenVisCustomizer = { showVisCustomizer = true },
            onOpenThemePaintEditor = { showThemePaintEditor = true },
            onToggleCopyLocalFiles = onToggleCopyLocalFiles,
            onVerifyLibrary = onVerifyLibrary,
            onResetEq = onResetEq,
            onRequestBatteryUnrestricted = onRequestBatteryUnrestricted,
            onCloseApp = onCloseApp,
            onDismiss = onDismissPrefs
        )
    }
}

@Composable
private fun UltraAmpSeekBar(
    progress: Float,
    enabled: Boolean,
    onDrag: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var latestFrac by remember { mutableFloatStateOf(progress) }
    var lastHapticStep by remember { mutableIntStateOf(-1) }
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .background(UltraAmpColors.LcdBlack)
            .ultraAmpBevel(recessed = true)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestFrac = frac
                    UltraAmpHaptics.tap(view)
                    onCommit(frac)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestFrac = frac
                        lastHapticStep = (frac * 20f).toInt()
                        UltraAmpHaptics.tap(view)
                        onDrag(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        latestFrac = frac
                        val step = (frac * 20f).toInt()
                        if (step != lastHapticStep) {
                            lastHapticStep = step
                            UltraAmpHaptics.tick(view)
                        }
                        onDrag(frac)
                    },
                    onDragEnd = { onCommit(latestFrac) },
                    onDragCancel = { onCommit(latestFrac) }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grooveY = size.height / 2f
            drawLine(UltraAmpColors.DimGreen, Offset(4f, grooveY), Offset(size.width - 4f, grooveY), strokeWidth = 3f)
            val fillEnd = 4f + (size.width - 8f) * clamped
            drawLine(UltraAmpColors.NeonGreen, Offset(4f, grooveY), Offset(fillEnd, grooveY), strokeWidth = 3f)

            val thumbW = 28f
            val thumbH = size.height - 4f
            val thumbX = (clamped * (size.width - thumbW - 4f) + 2f).coerceIn(2f, size.width - thumbW - 2f)
            val thumbY = 2f

            // Classic rectangular beveled Ultra-Amp metal thumb
            drawRect(UltraAmpColors.ButtonFace, Offset(thumbX, thumbY), Size(thumbW, thumbH))
            drawLine(UltraAmpColors.BevelLight, Offset(thumbX, thumbY), Offset(thumbX + thumbW, thumbY), 2f)
            drawLine(UltraAmpColors.BevelLight, Offset(thumbX, thumbY), Offset(thumbX, thumbY + thumbH), 2f)
            drawLine(UltraAmpColors.BevelDark, Offset(thumbX, thumbY + thumbH), Offset(thumbX + thumbW, thumbY + thumbH), 2f)
            drawLine(UltraAmpColors.BevelDark, Offset(thumbX + thumbW, thumbY), Offset(thumbX + thumbW, thumbY + thumbH), 2f)
            // Center grip notch
            drawLine(UltraAmpColors.AmberPeak, Offset(thumbX + thumbW / 2f, thumbY + 4f), Offset(thumbX + thumbW / 2f, thumbY + thumbH - 4f), 2f)
        }
    }
}

@Composable
private fun UltraAmpVolumeBar(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var lastHapticStep by remember { mutableIntStateOf(-1) }
    val clamped = volume.coerceIn(0f, 1f)
    val latestOnVolumeChange by rememberUpdatedState(onVolumeChange)
    Box(
        modifier = modifier
            .background(UltraAmpColors.LcdBlack)
            .ultraAmpBevel(recessed = true)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    UltraAmpHaptics.tap(view)
                    latestOnVolumeChange(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val step = (frac * 10f).toInt()
                    if (step != lastHapticStep) {
                        lastHapticStep = step
                        UltraAmpHaptics.tick(view)
                    }
                    latestOnVolumeChange(frac)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillColor = when {
                clamped > 0.80f -> UltraAmpColors.RedPeak
                clamped > 0.50f -> UltraAmpColors.AmberPeak
                else -> UltraAmpColors.NeonGreen
            }
            val fillW = (size.width - 4f) * clamped
            drawRect(fillColor, Offset(2f, 3f), Size(fillW, size.height - 6f))

            val thumbW = 14f
            val thumbX = (clamped * (size.width - thumbW - 2f) + 1f).coerceIn(1f, size.width - thumbW - 1f)
            drawRect(UltraAmpColors.ButtonFace, Offset(thumbX, 1f), Size(thumbW, size.height - 2f))
            drawLine(UltraAmpColors.BevelLight, Offset(thumbX, 1f), Offset(thumbX + thumbW, 1f), 1.5f)
            drawLine(UltraAmpColors.BevelDark, Offset(thumbX, size.height - 1f), Offset(thumbX + thumbW, size.height - 1f), 1.5f)
        }
    }
}

@Composable
private fun UltraAmpVerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var lastHapticStep by remember { mutableIntStateOf(-1) }
    val norm = ((value + 1f) / 2f).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .background(UltraAmpColors.LcdBlack)
            .ultraAmpBevel(recessed = true)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = 1f - (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    UltraAmpHaptics.tap(view)
                    onValueChange(frac * 2f - 1f)
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val frac = 1f - (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val step = (frac * 10f).toInt()
                    if (step != lastHapticStep) {
                        lastHapticStep = step
                        UltraAmpHaptics.tick(view)
                    }
                    onValueChange(frac * 2f - 1f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midX = size.width / 2f
            val barColor = when {
                norm > 0.78f -> UltraAmpColors.RedPeak
                norm > 0.52f -> UltraAmpColors.AmberPeak
                else -> UltraAmpColors.NeonGreen
            }
            val fillTop = size.height * (1f - norm)
            drawLine(UltraAmpColors.DimGreen, Offset(midX, 4f), Offset(midX, size.height - 4f), strokeWidth = 4f)
            drawLine(barColor, Offset(midX, fillTop), Offset(midX, size.height - 4f), strokeWidth = 4f)

            val thumbH = 14f
            val thumbY = ((1f - norm) * (size.height - thumbH - 2f) + 1f).coerceIn(1f, size.height - thumbH - 1f)
            drawRect(UltraAmpColors.ButtonFace, Offset(2f, thumbY), Size(size.width - 4f, thumbH))
            drawLine(UltraAmpColors.BevelLight, Offset(2f, thumbY), Offset(size.width - 2f, thumbY), 1.5f)
            drawLine(UltraAmpColors.BevelDark, Offset(2f, thumbY + thumbH), Offset(size.width - 2f, thumbY + thumbH), 1.5f)
        }
    }
}

@Composable
private fun EqCurvePreview(
    levels: List<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        drawLine(UltraAmpColors.DimGreen, Offset(2f, midY), Offset(size.width - 2f, midY), strokeWidth = 1f)
        if (levels.size >= 2) {
            val path = Path()
            val step = (size.width - 8f) / (levels.size - 1)
            levels.forEachIndexed { i, lvl ->
                val x = 4f + i * step
                val y = midY - (lvl.coerceIn(-1f, 1f) * (size.height * 0.40f))
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = if (enabled) UltraAmpColors.NeonGreen else UltraAmpColors.DimGreen,
                style = Stroke(width = 2f)
            )
        }
    }
}

@Composable
fun UltraAmpTitleBar(title: String) {
    val lineColor = UltraAmpColors.TitleBarGold.copy(alpha = 0.82f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .ultraAmpLiveTitleBackground()
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Compact left classic double horizontal line
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(8.dp)
                .drawBehind {
                    val stroke = 1.1.dp.toPx()
                    drawLine(lineColor, Offset(0f, size.height * 0.28f), Offset(size.width, size.height * 0.28f), stroke)
                    drawLine(lineColor, Offset(0f, size.height * 0.72f), Offset(size.width, size.height * 0.72f), stroke)
                }
        )
        // Priority layout: title text expands up to full available width; right double-line takes only remaining space
        Layout(
            modifier = Modifier.weight(1f),
            content = {
                Text(
                    text = title,
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .drawBehind {
                            if (size.width >= 6.dp.toPx()) {
                                val stroke = 1.1.dp.toPx()
                                drawLine(lineColor, Offset(0f, size.height * 0.28f), Offset(size.width, size.height * 0.28f), stroke)
                                drawLine(lineColor, Offset(0f, size.height * 0.72f), Offset(size.width, size.height * 0.72f), stroke)
                            }
                        }
                )
            }
        ) { measurables, constraints ->
            val gapPx = 4.dp.roundToPx()
            val textPlaceable = measurables[0].measure(constraints.copy(minWidth = 0))
            val leftover = (constraints.maxWidth - textPlaceable.width - gapPx).coerceAtLeast(0)
            val linePlaceable = measurables[1].measure(
                Constraints.fixedWidth(leftover)
            )
            val h = maxOf(textPlaceable.height, linePlaceable.height)
            layout(constraints.maxWidth, h) {
                textPlaceable.placeRelative(0, (h - textPlaceable.height) / 2)
                if (leftover >= 6.dp.roundToPx()) {
                    linePlaceable.placeRelative(textPlaceable.width + gapPx, (h - linePlaceable.height) / 2)
                }
            }
        }
        Text(
            text = "■",
            color = UltraAmpColors.BevelLight,
            fontSize = 9.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun LcdBadge(value: String, unit: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .background(UltraAmpColors.LcdBlack)
                .ultraAmpBevel(recessed = true)
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = value,
                color = UltraAmpColors.NeonGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }
        Spacer(Modifier.width(2.dp))
        Text(
            text = unit,
            color = Color(0xFFB7BED6),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun SpectrumAnalyzer(
    isPlaying: Boolean,
    oscilloscopeMode: Boolean,
    modifier: Modifier = Modifier
) {
    val barCount = 16
    val bars = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0.08f) } } }
    val peaks = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0.08f) } } }
    var phase by remember { mutableStateOf(0f) }

    @Suppress("DEPRECATION")
    val meterLifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(meterLifecycleOwner, isPlaying) {
        meterLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val live = AudioVisAnalyzer.latestFrame
                if (isPlaying) {
                    phase += 0.35f
                    for (i in 0 until barCount) {
                        val target = live.bands[i].coerceIn(0.06f, 1f)
                        bars[i] = (bars[i] * 0.35f + target * 0.65f).coerceIn(0.06f, 1f)
                        if (bars[i] >= peaks[i]) {
                            peaks[i] = bars[i]
                        } else {
                            peaks[i] = (peaks[i] - 0.035f).coerceAtLeast(bars[i])
                        }
                    }
                } else {
                    for (i in 0 until barCount) {
                        bars[i] = (bars[i] * 0.7f).coerceAtLeast(0.05f)
                        peaks[i] = (peaks[i] * 0.85f).coerceAtLeast(0.05f)
                    }
                }
                delay(40L)
            }
        }
    }

    Canvas(modifier = modifier) {
        if (oscilloscopeMode) {
            val midY = size.height / 2f
            val wave = AudioVisAnalyzer.latestFrame.waveform
            val pts = 32
            val step = size.width / (pts - 1).coerceAtLeast(1)
            var prev = Offset(0f, midY)
            for (i in 0 until pts) {
                val sample = if (isPlaying) wave[(i * 2).coerceAtMost(wave.lastIndex)] else 0f
                val y = midY + sample * (size.height * 0.46f)
                val next = Offset(i * step, y)
                if (i > 0) drawLine(UltraAmpColors.NeonGreen, prev, next, strokeWidth = 2f)
                prev = next
            }
        } else {
            val gap = 2f
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            for (i in 0 until barCount) {
                val level = bars[i]
                val barHeight = size.height * level
                val left = i * (barWidth + gap)
                val top = size.height - barHeight
                val barColor = when {
                    level > 0.82f -> UltraAmpColors.RedPeak
                    level > 0.55f -> UltraAmpColors.AmberPeak
                    else -> UltraAmpColors.NeonGreen
                }
                drawRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight)
                )
                val peakY = (size.height - size.height * peaks[i]).coerceIn(0f, size.height - 2f)
                drawRect(
                    color = Color.White,
                    topLeft = Offset(left, peakY),
                    size = Size(barWidth, 2f)
                )
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}


@OptIn(UnstableApi::class)
@Composable
private fun FullscreenVideoOverlay(
    player: Player?,
    trackLabel: String,
    isPlaying: Boolean,
    isStream: Boolean,
    positionMs: Long,
    durationMs: Long,
    videoFitMode: Int,
    tilt3dSensitivity: Float,
    video3dCurve: Float,
    video3dFillMode: Int,
    onCycleVideoFitMode: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onHudVisibilityChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var hudVisible by remember { mutableStateOf(true) }
    var hudTick by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(0f) }
    var tiltPanNorm by remember { mutableFloatStateOf(0f) } // -1f (left side) .. +1f (right side)
    var tiltPitchNorm by remember { mutableFloatStateOf(0f) } // -1f .. +1f subtle vertical depth shift
    var isTouchPanning by remember { mutableStateOf(false) }
    var touchPanX by remember { mutableFloatStateOf(0f) }
    var touchPanY by remember { mutableFloatStateOf(0f) }
    var videoAspect by remember { mutableFloatStateOf(16f / 9f) }

    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    val currentOnHudVis = rememberUpdatedState(onHudVisibilityChanged)
    val is3dTiltMode = videoFitMode == 3
    val fitLabel = UltraAmpPrefs.videoFitModes.getOrElse(videoFitMode) { "FIT" }

    // Track actual video aspect ratio for accurate 3D Tilt widescreen panning
    DisposableEffect(player) {
        if (player != null) {
            val vs = player.videoSize
            if (vs.width > 0 && vs.height > 0) {
                videoAspect = (vs.width * vs.pixelWidthHeightRatio) / vs.height.toFloat()
            }
            val listener = object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        videoAspect = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    }
                }
            }
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        } else {
            onDispose { }
        }
    }

    val currentTiltSens = rememberUpdatedState(tilt3dSensitivity)
    val currentIsTouchPanning = rememberUpdatedState(isTouchPanning)
    val currentTouchX = rememberUpdatedState(touchPanX)
    val currentTouchY = rememberUpdatedState(touchPanY)

    @Suppress("DEPRECATION")
    val lifecycleOwner = LocalLifecycleOwner.current

    // Gimbal-lock-free Rotation-Vector / Gravity sensor for calm 3D Portrait Tilt panning
    DisposableEffect(is3dTiltMode, lifecycleOwner) {
        if (!is3dTiltMode) {
            tiltPanNorm = 0f
            tiltPitchNorm = 0f
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            val accelSensor = if (rotSensor == null) sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null
            val activeSensor = rotSensor ?: accelSensor
            val rotMatrix = FloatArray(9)
            var smoothedX = 0f
            var smoothedY = 0f
            var cachedDisplayRot = Surface.ROTATION_0
            var lastRotCheckMs = 0L

            fun readDisplayRotation(): Int {
                val now = SystemClock.elapsedRealtime()
                if (now - lastRotCheckMs < 500L) return cachedDisplayRot
                lastRotCheckMs = now
                cachedDisplayRot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    try {
                        context.display?.rotation ?: Surface.ROTATION_0
                    } catch (_: Throwable) {
                        @Suppress("DEPRECATION")
                        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                    }
                } else {
                    @Suppress("DEPRECATION")
                    (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                }
                return cachedDisplayRot
            }

            fun mapAxis(raw: Float, fullSpan: Float): Float {
                val deadzone = 0.05f
                val absV = kotlin.math.abs(raw)
                if (absV <= deadzone) return 0f
                val mag = ((absV - deadzone) / (fullSpan - deadzone).coerceAtLeast(0.15f)).coerceIn(0f, 1f)
                return if (raw >= 0f) mag else -mag
            }

            val sensorListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val sens = currentTiltSens.value.coerceIn(0.4f, 1.6f)
                    // Full pan at ~72 deg (LOW), ~47 deg (MED), ~30 deg (HIGH) — no gimbal lock when upright
                    val fullTiltSin = (0.62f / sens).coerceIn(0.35f, 0.95f)
                    val gx: Float
                    val gy: Float
                    if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        gx = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                        gy = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                    } else {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        gx = rotMatrix[6].coerceIn(-1f, 1f)
                        gy = rotMatrix[7].coerceIn(-1f, 1f)
                    }
                    val displayRot = readDisplayRotation()
                    val screenGx: Float
                    val screenGy: Float
                    val pitchRest: Float
                    when (displayRot) {
                        Surface.ROTATION_90 -> {
                            screenGx = -gy
                            screenGy = gx
                            pitchRest = 0.55f
                        }
                        Surface.ROTATION_270 -> {
                            screenGx = gy
                            screenGy = -gx
                            pitchRest = 0.55f
                        }
                        Surface.ROTATION_180 -> {
                            screenGx = -gx
                            screenGy = -gy
                            pitchRest = 0.65f
                        }
                        else -> {
                            screenGx = gx
                            screenGy = gy
                            pitchRest = 0.65f
                        }
                    }
                    val rawX = screenGx.coerceIn(-1f, 1f)
                    val rawY = (screenGy - pitchRest).coerceIn(-1f, 1f)
                    if (currentIsTouchPanning.value) {
                        smoothedX = currentTouchX.value
                        smoothedY = currentTouchY.value
                    } else {
                        smoothedX += (mapAxis(rawX, fullTiltSin) - smoothedX) * 0.08f
                        smoothedY += (mapAxis(rawY, fullTiltSin) - smoothedY) * 0.08f
                        tiltPanNorm = smoothedX
                        tiltPitchNorm = smoothedY
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }

            var isRegistered = false
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        if (!isRegistered && sm != null && activeSensor != null) {
                            isRegistered = true
                            sm.registerListener(sensorListener, activeSensor, SensorManager.SENSOR_DELAY_GAME)
                        }
                    }
                    Lifecycle.Event.ON_PAUSE -> {
                        if (isRegistered) {
                            isRegistered = false
                            sm?.unregisterListener(sensorListener)
                        }
                    }
                    else -> {}
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                if (isRegistered) {
                    isRegistered = false
                    sm?.unregisterListener(sensorListener)
                }
            }
        }
    }

    LaunchedEffect(hudVisible) {
        currentOnHudVis.value(hudVisible)
    }

    LaunchedEffect(hudVisible, hudTick, isPlaying, isDragging) {
        if (hudVisible && isPlaying && !isDragging) {
            delay(3000L)
            hudVisible = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            currentOnHudVis.value(true)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val boxW = maxWidth
        val boxH = maxHeight
        val boxWPx = with(LocalDensity.current) { boxW.toPx() }

        if (player != null) {
            if (is3dTiltMode) {
                // OpenGL ES 2.0 3D Concave Cylindrical Theater Surface with 2.5D luminance depth parallax
                ConcaveVideoView(
                    player = player,
                    videoAspect = videoAspect,
                    tiltX = tiltPanNorm,
                    tiltY = tiltPitchNorm,
                    curveDepth = video3dCurve,
                    fillMode = video3dFillMode,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val targetResize = when (videoFitMode) {
                    1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
                DisposableEffect(player) {
                    onDispose {
                        playerViewRef?.player = null
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = targetResize
                            this.player = player
                            playerViewRef = this
                        }
                    },
                    update = { view ->
                        if (view.player !== player) {
                            view.player = player
                        }
                        if (view.resizeMode != targetResize) {
                            view.resizeMode = targetResize
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Text(
                text = "NO VIDEO ACTIVE",
                color = UltraAmpColors.DimGreen,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Transparent gesture catcher: double-tap toggles HUD; touch-and-hold + drag rotates 3D view
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            hudVisible = !hudVisible
                            hudTick++
                        }
                    )
                }
                .pointerInput(is3dTiltMode) {
                    if (is3dTiltMode) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                if (UltraAmpHaptics.enabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                touchPanX = tiltPanNorm
                                touchPanY = tiltPitchNorm
                                isTouchPanning = true
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val w = size.width.coerceAtLeast(1).toFloat()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                touchPanX = (touchPanX + dragAmount.x / (w * 0.45f)).coerceIn(-1f, 1f)
                                touchPanY = (touchPanY + dragAmount.y / (h * 0.45f)).coerceIn(-1f, 1f)
                                tiltPanNorm = touchPanX
                                tiltPitchNorm = touchPanY
                            },
                            onDragEnd = { isTouchPanning = false },
                            onDragCancel = { isTouchPanning = false }
                        )
                    }
                }
        )

        // Top HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UltraAmpColors.ChassisDark.copy(alpha = 0.90f))
                    .border(1.dp, UltraAmpColors.BevelLight.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = (if (is3dTiltMode) "ULTRA-AMP VIDEO [3D TILT]" else "ULTRA-AMP VIDEO") + (UltraAmpColors.activeDeckName?.let { " • ${it.uppercase()}" } ?: ""),
                        color = UltraAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = trackLabel,
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    UltraAmpButton(
                        label = fitLabel,
                        onClick = { hudTick++; onCycleVideoFitMode() },
                        active = videoFitMode != 0,
                        fontSize = 9.sp
                    )
                    UltraAmpButton(label = "EXIT", onClick = onDismiss, fontSize = 9.sp)
                }
            }
        }

        // Bottom Transport & Seek HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UltraAmpColors.ChassisDark.copy(alpha = 0.90f))
                    .border(1.dp, UltraAmpColors.BevelLight.copy(alpha = 0.55f))
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (is3dTiltMode) {
                    val panPct = ((1f - (tiltPanNorm + 1f) / 2f) * 100f).toInt().coerceIn(0, 100)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "◀ TILT PHONE TO PAN 3D VIEW ▶",
                            color = UltraAmpColors.TitleBarGold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                        Text(
                            text = "PAN $panPct%",
                            color = UltraAmpColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                }
                val safeDur = durationMs.coerceAtLeast(1L)
                val prog = if (isDragging) dragFrac else (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isStream) "LIVE" else formatTime(if (isDragging) (dragFrac * safeDur).toLong() else positionMs),
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "DOUBLE-TAP TO HIDE",
                        color = UltraAmpColors.DimGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    Text(
                        text = if (isStream) "STREAM" else formatTime(safeDur),
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
                UltraAmpSeekBar(
                    progress = prog,
                    enabled = durationMs > 0L && !isStream,
                    onDrag = { frac ->
                        isDragging = true
                        dragFrac = frac
                        hudTick++
                    },
                    onCommit = { frac ->
                        isDragging = false
                        hudTick++
                        if (durationMs > 0L && !isStream) {
                            onSeek((frac * durationMs).toLong())
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UltraAmpButton("|<", { hudTick++; onPrev() }, Modifier.weight(1f))
                    UltraAmpButton(
                        label = if (isPlaying) "|| PAUSE" else "▶ PLAY",
                        onClick = { hudTick++; onPlayPause() },
                        modifier = Modifier.weight(1.4f),
                        active = isPlaying
                    )
                    UltraAmpButton(">|", { hudTick++; onNext() }, Modifier.weight(1f))
                }
            }
        }
    }
}
