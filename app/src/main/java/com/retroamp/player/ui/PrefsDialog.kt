package com.retroamp.player.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.retroamp.player.BuildConfig
import com.retroamp.player.data.AppUpdateChecker
import com.retroamp.player.data.InstalledRemotePack
import com.retroamp.player.data.CustomPaintThemeStore
import com.retroamp.player.data.RemotePlayerPackManager
import com.retroamp.player.data.RemotePlayerPackSpec
import com.retroamp.player.data.toComposeColor
import com.retroamp.player.data.ReleaseUpdateInfo
import com.retroamp.player.service.AudioVisAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.retroamp.player.data.UltraAmpPrefs
import com.retroamp.player.data.VisCustomConfig

@Composable
fun PrefsDialog(
    skinId: Int,
    playerStyleId: Int,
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
    visCycleSeconds: Int,
    visSensitivity: Float,
    visEcoFps: Boolean,
    visBrightness: Float,
    visSpeed: Float,
    visTrails: Float,
    visPresetIndex: Int,
    visColorMode: Int,
    visParticlesMode: Int,
    vis3dMode: Boolean,
    visCustomConfig: VisCustomConfig,
    copyLocalFiles: Boolean,
    offlineStorageMb: String,
    batteryUnrestricted: Boolean,
    totalLibraryTracks: Int,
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
    onOpenVisCustomizer: () -> Unit,
    onOpenThemePaintEditor: () -> Unit = {},
    onToggleCopyLocalFiles: () -> Unit,
    onVerifyLibrary: () -> Unit,
    onResetEq: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onCloseApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var micVisActive by remember { mutableStateOf(AudioVisAnalyzer.micModeActive) }
    var micStatusNote by remember { mutableStateOf<String?>(null) }
    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val started = AudioVisAnalyzer.startMicCapture(context)
            micVisActive = started
            micStatusNote = if (started) "LIVE ROOM MIC ACTIVE" else "MIC INIT FAILED"
        } else {
            micVisActive = false
            micStatusNote = "MIC PERMISSION DENIED"
        }
    }

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadPct by remember { mutableIntStateOf(0) }
    var updateInfo by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var autoUpdateEnabled by remember { mutableStateOf(UltraAmpPrefs.getAutoUpdateEnabled(context)) }
    var remotePacksExpanded by remember { mutableStateOf(false) }
    var remotePacksLoading by remember { mutableStateOf(false) }
    var remotePacksStatus by remember { mutableStateOf<String?>(null) }
    var remoteCatalog by remember { mutableStateOf<List<RemotePlayerPackSpec>>(emptyList()) }
    var installedRemotePacks by remember { mutableStateOf<List<InstalledRemotePack>>(emptyList()) }
    var downloadingPackSlug by remember { mutableStateOf<String?>(null) }
    var downloadingPackPct by remember { mutableStateOf(0) }
    val cachedReadyUpdate = remember { AppUpdateChecker.findReadyCachedUpdate(context) }
    var updateStatus by remember {
        mutableStateOf(
            if (cachedReadyUpdate != null) {
                "READY TO INSTALL: ${cachedReadyUpdate.tagName} (DOWNLOADED)"
            } else {
                "INSTALLED: v${BuildConfig.VERSION_NAME}"
            }
        )
    }

    // Standardized 5-tab layout across every deck: 0=DECK, 1=AUDIO, 2=VIDEO, 3=VIS, 4=SYS
    var prefsTab by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 12.dp)
                .background(UltraAmpColors.ChassisMid)
                .ultraAmpBevel(recessed = false)
                .padding(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .ultraAmpLiveTitleBackground()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ULTRA-AMP SETTINGS",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
                UltraAmpButton(label = "CLOSE", onClick = onDismiss, fontSize = 9.5.sp)
            }

            Spacer(Modifier.height(6.dp))

            // Standardized Parent-Deck Theme Sync Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(UltraAmpColors.SurfaceCard)
                    .border(1.dp, UltraAmpColors.BevelLight.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = UltraAmpColors.activeDeckName?.let { "DECK: ${it.uppercase()}" } ?: "DECK: BUILT-IN ULTRA-AMP",
                        color = UltraAmpColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = UltraAmpColors.activeDeckCategory ?: "Standardized Menu • Synced to Active Theme",
                        color = UltraAmpColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeRemotePackSlug.isNotBlank() || playerStyleId != 0) {
                        UltraAmpButton(
                            label = "CLASSIC",
                            onClick = {
                                onSelectRemotePack("")
                                onSelectPlayerStyle(0)
                            },
                            fontSize = 8.sp
                        )
                    }
                    Box(Modifier.size(12.dp).clip(CircleShape).background(UltraAmpColors.TitleBarActive).border(1.dp, UltraAmpColors.BevelLight, CircleShape))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(UltraAmpColors.NeonGreen).border(1.dp, UltraAmpColors.BevelLight, CircleShape))
                    Box(Modifier.size(12.dp).clip(CircleShape).background(UltraAmpColors.AmberPeak).border(1.dp, UltraAmpColors.BevelLight, CircleShape))
                }
            }

            Spacer(Modifier.height(6.dp))

            // Standardized 5-Tab Navigation Bar (identical layout across every deck!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("DECK", "AUDIO", "VIDEO", "VIS", "SYS").forEachIndexed { idx, tabLabel ->
                    UltraAmpButton(
                        label = tabLabel,
                        active = prefsTab == idx,
                        onClick = { prefsTab = idx },
                        modifier = Modifier.weight(1f),
                        fontSize = 9.5.sp
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(6.dp))
                    .background(UltraAmpColors.ChassisDark)
                    .ultraAmpBevel(recessed = true)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (prefsTab == 0) {
                // SECTION 1: SKINS (PRESETS + CUSTOM COLOR STUDIO + LIVE FX)
                PrefsSectionLabel("COLOR SKIN")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    UltraAmpPrefs.skinNames.take(5).forEachIndexed { idx, name ->
                        UltraAmpButton(
                            label = name,
                            active = skinId == idx,
                            onClick = { onSelectSkin(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    UltraAmpButton(
                        label = "CUSTOM COLOR",
                        active = skinId == UltraAmpColors.SKIN_CUSTOM,
                        onClick = { onSelectSkin(UltraAmpColors.SKIN_CUSTOM) },
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                    UltraAmpButton(
                        label = "LIVE SKIN FX",
                        active = skinId == UltraAmpColors.SKIN_LIVE,
                        onClick = { onSelectSkin(UltraAmpColors.SKIN_LIVE) },
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                }

                if (skinId == UltraAmpColors.SKIN_CUSTOM) {
                    val quickHues = listOf(0f, 28f, 52f, 130f, 185f, 215f, 268f, 322f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(UltraAmpColors.LcdBlack)
                            .ultraAmpBevel(recessed = true)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Live preview bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(UltraAmpColors.TitleBarActive)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CUSTOM SKIN PREVIEW",
                                color = UltraAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                            Text(
                                text = "03:42 320kbps",
                                color = UltraAmpColors.NeonGreen,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }

                        // Primary / Chassis Hue
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CHASSIS HUE (${customPrimaryHue.toInt()}°)",
                                color = Color(0xFFB7BED6),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                quickHues.forEach { h ->
                                    val c = UltraAmpColors.hsvColor(h, 0.85f, 0.85f)
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (kotlin.math.abs(customPrimaryHue - h) < 12f) 2.dp else 1.dp,
                                                color = if (kotlin.math.abs(customPrimaryHue - h) < 12f) Color.White else Color(0xFF444A60),
                                                shape = CircleShape
                                            )
                                            .clickable { onChangeCustomPrimaryHue(h) }
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map {
                                            UltraAmpColors.hsvColor(it, 0.9f, 0.9f)
                                        }
                                    )
                                )
                        )
                        Slider(
                            value = customPrimaryHue,
                            onValueChange = onChangeCustomPrimaryHue,
                            valueRange = 0f..360f,
                            modifier = Modifier.fillMaxWidth().height(26.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = UltraAmpColors.hsvColor(customPrimaryHue, 0.9f, 1f),
                                activeTrackColor = UltraAmpColors.hsvColor(customPrimaryHue, 0.85f, 0.75f),
                                inactiveTrackColor = UltraAmpColors.ChassisMid
                            )
                        )

                        // Accent / Neon Hue
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ACCENT / LED (${customAccentHue.toInt()}°)",
                                color = Color(0xFFB7BED6),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                quickHues.forEach { h ->
                                    val c = UltraAmpColors.hsvColor(h, 0.95f, 1.0f)
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (kotlin.math.abs(customAccentHue - h) < 12f) 2.dp else 1.dp,
                                                color = if (kotlin.math.abs(customAccentHue - h) < 12f) Color.White else Color(0xFF444A60),
                                                shape = CircleShape
                                            )
                                            .clickable { onChangeCustomAccentHue(h) }
                                    )
                                }
                            }
                        }
                        Slider(
                            value = customAccentHue,
                            onValueChange = onChangeCustomAccentHue,
                            valueRange = 0f..360f,
                            modifier = Modifier.fillMaxWidth().height(26.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = UltraAmpColors.hsvColor(customAccentHue, 0.95f, 1f),
                                activeTrackColor = UltraAmpColors.hsvColor(customAccentHue, 0.95f, 0.9f),
                                inactiveTrackColor = UltraAmpColors.ChassisMid
                            )
                        )

                        // Saturation / Vividness
                        Text(
                            text = "VIVIDNESS (${(customSaturation * 100).toInt()}%)",
                            color = Color(0xFFB7BED6),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                        Slider(
                            value = customSaturation,
                            onValueChange = onChangeCustomSaturation,
                            valueRange = 0.2f..1.0f,
                            modifier = Modifier.fillMaxWidth().height(26.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = UltraAmpColors.NeonGreen,
                                activeTrackColor = UltraAmpColors.NeonGreen,
                                inactiveTrackColor = UltraAmpColors.ChassisMid
                            )
                        )
                    }
                }

                if (skinId == UltraAmpColors.SKIN_LIVE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(UltraAmpColors.LcdBlack)
                            .ultraAmpBevel(recessed = true)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .ultraAmpLiveTitleBackground()
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "LIVE EFFECT: ${UltraAmpPrefs.liveSkinEffects.getOrElse(liveSkinEffect) { "OIL SLICK" }}",
                                color = UltraAmpColors.TitleBarGold,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            UltraAmpPrefs.liveSkinEffects.take(3).forEachIndexed { idx, name ->
                                UltraAmpButton(
                                    label = name,
                                    active = liveSkinEffect == idx,
                                    onClick = { onSelectLiveSkinEffect(idx) },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 8.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            UltraAmpPrefs.liveSkinEffects.drop(3).forEachIndexed { offset, name ->
                                val idx = offset + 3
                                UltraAmpButton(
                                    label = name,
                                    active = liveSkinEffect == idx,
                                    onClick = { onSelectLiveSkinEffect(idx) },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 8.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("FLOW SPEED:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                            UltraAmpPrefs.liveSkinSpeedOptions.forEach { (spd, lbl) ->
                                UltraAmpButton(
                                    label = lbl,
                                    active = kotlin.math.abs(liveSkinSpeed - spd) < 0.1f,
                                    onClick = { onSelectLiveSkinSpeed(spd) },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 8.sp
                                )
                            }
                        }
                    }
                }

                val quickDeckModes = setOf(
                    FullSkinMode.NONE,
                    FullSkinMode.KEROPPI_POND,
                    FullSkinMode.WARP_CORE_ENGINEERING
                )
                val quickDeckSpecs = PlayerDeckCatalog.specs.filter { it.mode in quickDeckModes }
                val builtInConceptSpecs = PlayerDeckCatalog.specs.filterNot { it.mode in quickDeckModes }
                val activeBuiltInConcept = if (activeRemotePackSlug.isEmpty()) {
                    builtInConceptSpecs.firstOrNull { it.id == playerStyleId }
                } else null

                Text(
                    text = "PLAYERS",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    quickDeckSpecs.forEach { spec ->
                        UltraAmpButton(
                            label = spec.shortLabel,
                            active = activeRemotePackSlug.isEmpty() && playerStyleId == spec.id,
                            onClick = { onSelectPlayerStyle(spec.id) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }

                UltraAmpButton(
                    label = if (activeRemotePackSlug.isNotEmpty()) {
                        "REMOTE PLAYER PACKS • ACTIVE: ${activeRemotePackSlug.uppercase()}"
                    } else if (remotePacksExpanded) {
                        "HIDE REMOTE PLAYER PACKS"
                    } else if (activeBuiltInConcept != null) {
                        "REMOTE PLAYER PACKS • ACTIVE: ${activeBuiltInConcept.shortLabel}"
                    } else {
                        "REMOTE PLAYER PACKS (ON-DEMAND + HD CONCEPTS)"
                    },
                    active = remotePacksExpanded || activeRemotePackSlug.isNotEmpty(),
                    onClick = {
                        remotePacksExpanded = !remotePacksExpanded
                        if (remotePacksExpanded && remoteCatalog.isEmpty() && !remotePacksLoading) {
                            remotePacksLoading = true
                            remotePacksStatus = "Loading remote pack catalog..."
                            scope.launch {
                                val installed = withContext(Dispatchers.IO) { RemotePlayerPackManager.listInstalledPacks(context) }
                                installedRemotePacks = installed
                                val cached = withContext(Dispatchers.IO) { RemotePlayerPackManager.loadCachedManifest(context) }
                                if (cached.isNotEmpty()) remoteCatalog = cached
                                val res = RemotePlayerPackManager.fetchManifest(context)
                                remotePacksLoading = false
                                res.onSuccess { list ->
                                    remoteCatalog = list
                                    remotePacksStatus = "${list.size} remote pack(s) available • ${installed.size} installed"
                                }.onFailure { err ->
                                    remotePacksStatus = if (cached.isNotEmpty()) {
                                        "Offline cache (${cached.size} packs)"
                                    } else {
                                        "Catalog check failed: ${err.message ?: "offline"}"
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 8.5.sp
                )

                if (remotePacksExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(UltraAmpColors.LcdBlack)
                            .ultraAmpBevel(recessed = true)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = remotePacksStatus ?: "Tap REFRESH to load packs",
                                color = UltraAmpColors.NeonGreen,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            UltraAmpButton(
                                label = if (remotePacksLoading) "..." else "REFRESH",
                                active = false,
                                onClick = {
                                    if (!remotePacksLoading) {
                                        remotePacksLoading = true
                                        remotePacksStatus = "Refreshing catalog..."
                                        scope.launch {
                                            installedRemotePacks = withContext(Dispatchers.IO) { RemotePlayerPackManager.listInstalledPacks(context) }
                                            val res = RemotePlayerPackManager.fetchManifest(context)
                                            remotePacksLoading = false
                                            res.onSuccess { list ->
                                                remoteCatalog = list
                                                remotePacksStatus = "${list.size} pack(s) synced"
                                            }.onFailure { err ->
                                                remotePacksStatus = "Sync failed: ${err.message ?: "network"}"
                                            }
                                        }
                                    }
                                },
                                fontSize = 8.sp
                            )
                        }

                        val installedSlugs = installedRemotePacks.map { it.spec.slug }.toSet()
                        val mergedSpecs = (remoteCatalog + installedRemotePacks.map { it.spec }).distinctBy { it.slug }
                        if (mergedSpecs.isEmpty()) {
                            Text(
                                text = "No remote packs loaded yet.",
                                color = Color(0xFFB7BED6),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp
                            )
                        } else {
                            mergedSpecs.forEach { rSpec ->
                                val isInstalled = rSpec.slug in installedSlugs
                                val isActive = activeRemotePackSlug == rSpec.slug
                                val isBusy = downloadingPackSlug == rSpec.slug
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isActive) Color(0xFF25324A) else Color(0xFF141824))
                                        .padding(horizontal = 6.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .background(rSpec.palette.primaryAccent.toComposeColor())
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rSpec.name,
                                            color = Color.White,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 8.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${rSpec.category} • ${rSpec.archetype}",
                                            color = Color(0xFF9FB0CC),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 7.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                    if (isInstalled) {
                                        UltraAmpButton(
                                            label = if (isActive) "ACTIVE" else "USE",
                                            active = isActive,
                                            onClick = { onSelectRemotePack(rSpec.slug) },
                                            fontSize = 7.5.sp
                                        )
                                        UltraAmpButton(
                                            label = "DEL",
                                            active = false,
                                            onClick = {
                                                scope.launch {
                                                    withContext(Dispatchers.IO) { RemotePlayerPackManager.deleteInstalledPack(context, rSpec.slug) }
                                                    if (activeRemotePackSlug == rSpec.slug) onSelectRemotePack("")
                                                    installedRemotePacks = withContext(Dispatchers.IO) { RemotePlayerPackManager.listInstalledPacks(context) }
                                                    remotePacksStatus = "Removed ${rSpec.name}"
                                                }
                                            },
                                            fontSize = 7.5.sp
                                        )
                                    } else {
                                        UltraAmpButton(
                                            label = if (isBusy) "${downloadingPackPct}%" else "GET",
                                            active = isBusy,
                                            onClick = {
                                                if (downloadingPackSlug == null) {
                                                    downloadingPackSlug = rSpec.slug
                                                    downloadingPackPct = 5
                                                    remotePacksStatus = "Downloading ${rSpec.name}..."
                                                    scope.launch {
                                                        val res = RemotePlayerPackManager.downloadAndInstallPack(context, rSpec) { pct ->
                                                            downloadingPackPct = pct
                                                        }
                                                        downloadingPackSlug = null
                                                        res.onSuccess {
                                                            installedRemotePacks = withContext(Dispatchers.IO) { RemotePlayerPackManager.listInstalledPacks(context) }
                                                            onSelectRemotePack(rSpec.slug)
                                                            remotePacksStatus = "Installed & activated ${rSpec.name}"
                                                        }.onFailure { err ->
                                                            remotePacksStatus = "Install failed: ${err.message ?: "error"}"
                                                        }
                                                    }
                                                }
                                            },
                                            fontSize = 7.5.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "BUILT-IN HD CONCEPT DECKS (${builtInConceptSpecs.size})",
                            color = UltraAmpColors.TitleBarGold,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp
                        )
                        builtInConceptSpecs.forEach { spec ->
                            val isActive = activeRemotePackSlug.isEmpty() && playerStyleId == spec.id
                            val swatchColor = when (spec.mode) {
                                FullSkinMode.HOLO_CHROME_KITTY -> Color(0xFF8BE9FD)
                                FullSkinMode.HARLEQUIN_RIOT -> Color(0xFFFF2A6D)
                                FullSkinMode.STRAWBERRY_DINER -> Color(0xFFFF6B9D)
                                FullSkinMode.CLASSIC_BOW_KITTY -> Color(0xFFFF9EC7)
                                FullSkinMode.GOTHIC_PUNK_KITTY -> Color(0xFFA855F7)
                                FullSkinMode.HELLO_KITTY_STUDIO -> Color(0xFFFF4D94)
                                else -> UltraAmpColors.NeonGreen
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isActive) Color(0xFF25324A) else Color(0xFF141824))
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .background(swatchColor)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.displayName,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${spec.category} • BUILT-IN HD",
                                        color = Color(0xFF9FB0CC),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 7.5.sp,
                                        maxLines = 1
                                    )
                                }
                                UltraAmpButton(
                                    label = if (isActive) "ACTIVE" else "USE",
                                    active = isActive,
                                    onClick = { onSelectPlayerStyle(spec.id) },
                                    fontSize = 7.5.sp
                                )
                            }
                        }
                    }
                }

                // FULL FEATURE THEME CUSTOMIZER & PAINT EDITOR (Replaces Theme Library)
                val paintRev = CustomPaintThemeStore.revision
                var paintCfg by remember { mutableStateOf(CustomPaintThemeStore.cachedConfig) }
                var activePaintSlot by remember { mutableIntStateOf(CustomPaintThemeStore.activeSlotIndex) }
                var hasPaintedArt by remember { mutableStateOf(false) }
                var confirmClearArt by remember { mutableStateOf(false) }
                LaunchedEffect(paintRev) {
                    val (slot, cfg, hasArt) = withContext(Dispatchers.IO) {
                        val s = CustomPaintThemeStore.getActiveSlot(context)
                        val c = CustomPaintThemeStore.loadConfig(context, s)
                        val a = CustomPaintThemeStore.hasSlotArt(context, s)
                        Triple(s, c, a)
                    }
                    activePaintSlot = slot
                    paintCfg = cfg
                    hasPaintedArt = hasArt
                    confirmClearArt = false
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "THEME CUSTOMIZER & PAINT STUDIO • SLOT ${activePaintSlot + 1}",
                        color = UltraAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                    Text(
                        text = "4 local theme slots. Smooth brush, spray, flood-fill, eyedropper, stickers, text stamps & auto-harmonized custom palettes.",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 7.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        UltraAmpButton(
                            label = "OPEN PAINT STUDIO",
                            active = true,
                            onClick = onOpenThemePaintEditor,
                            modifier = Modifier.weight(1.3f),
                            fontSize = 8.5.sp
                        )
                        UltraAmpButton(
                            label = if (skinId == UltraAmpColors.SKIN_PAINT_CUSTOM) "PALETTE: ON" else "USE PALETTE",
                            active = skinId == UltraAmpColors.SKIN_PAINT_CUSTOM,
                            onClick = { onSelectSkin(UltraAmpColors.SKIN_PAINT_CUSTOM) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                    if (hasPaintedArt) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            UltraAmpButton(
                                label = if (paintCfg.showPaintOverlay) "PAINT ART: ON" else "PAINT ART: OFF",
                                active = paintCfg.showPaintOverlay,
                                onClick = {
                                    val toggled = paintCfg.copy(showPaintOverlay = !paintCfg.showPaintOverlay)
                                    paintCfg = toggled
                                    confirmClearArt = false
                                    scope.launch(Dispatchers.IO) {
                                        CustomPaintThemeStore.saveConfig(context, toggled, activePaintSlot)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 7.5.sp
                            )
                            UltraAmpButton(
                                label = if (confirmClearArt) "CONFIRM CLEAR?" else "CLEAR ART",
                                active = confirmClearArt,
                                onClick = {
                                    if (!confirmClearArt) {
                                        confirmClearArt = true
                                    } else {
                                        confirmClearArt = false
                                        scope.launch(Dispatchers.IO) {
                                            CustomPaintThemeStore.clearPaintBitmap(context, activePaintSlot)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(0.85f),
                                fontSize = 7.5.sp
                            )
                        }
                    }
                }

                }
                if (prefsTab == 2) {
                // SECTION 2: VIDEO FIT & 3D PORTRAIT TILT
                PrefsSectionLabel("FULLSCREEN VIDEO FIT")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    UltraAmpPrefs.videoFitModes.forEachIndexed { idx, label ->
                        UltraAmpButton(
                            label = label,
                            active = videoFitMode == idx,
                            onClick = { onSelectVideoFitMode(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "3D TILT SENS:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    UltraAmpPrefs.tilt3dSensitivityOptions.forEach { (value, label) ->
                        UltraAmpButton(
                            label = label,
                            active = kotlin.math.abs(tilt3dSensitivity - value) < 0.05f,
                            onClick = { onSelectTilt3dSensitivity(value) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "3D CURVE/DEPTH:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    UltraAmpPrefs.video3dCurveOptions.forEach { (value, label) ->
                        UltraAmpButton(
                            label = label,
                            active = kotlin.math.abs(video3dCurve - value) < 0.05f,
                            onClick = { onSelectVideo3dCurve(value) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "3D SCREEN FILL:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    UltraAmpPrefs.video3dFillModes.forEachIndexed { idx, label ->
                        UltraAmpButton(
                            label = label,
                            active = video3dFillMode == idx,
                            onClick = { onSelectVideo3dFillMode(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }
                UltraAmpButton(
                    label = if (allow3dAutoRotate) "3D AUTO-ROTATE: ON" else "3D AUTO-ROTATE: OFF (LOCKED)",
                    active = allow3dAutoRotate,
                    onClick = onToggleAllow3dAutoRotate,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                if (videoFitMode == 3) {
                    Text(
                        text = "3D TILT: Concave theater wrap + 2.5D depth parallax (applies to 3D Video & 3D Visualizer).",
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }

                }
                if (prefsTab == 1) {
                // SECTION 2B: HAPTIC TOUCH FEEDBACK
                PrefsSectionLabel("HAPTIC TOUCH FEEDBACK")
                UltraAmpButton(
                    label = if (hapticTouchEnabled) "HAPTIC TOUCH FEEDBACK: ON" else "HAPTIC TOUCH FEEDBACK: OFF",
                    active = hapticTouchEnabled,
                    onClick = onToggleHapticTouch,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                Text(
                    text = "Crisp tactile click on deck buttons, sliders, EQ faders, and controls.",
                    color = if (hapticTouchEnabled) UltraAmpColors.NeonGreen else Color(0xFF9AA2BE),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )

                // SECTION 3: PLAYBACK
                PrefsSectionLabel("PLAYBACK & SLEEP TIMER")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("SPEED:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    UltraAmpPrefs.speedOptions.forEach { sp ->
                        val label = if (sp == 1.0f) "1.0x" else "${sp}x"
                        UltraAmpButton(
                            label = label,
                            active = kotlin.math.abs(playbackSpeed - sp) < 0.02f,
                            onClick = { onSelectSpeed(sp) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val sleepLbl = if (sleepTimerMinutesRemaining > 0) "SLEEP (${sleepTimerMinutesRemaining}m):" else "SLEEP:"
                    Text(sleepLbl, color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    listOf(0 to "OFF", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, lbl) ->
                        val isAct = (mins == 0 && sleepTimerMinutesRemaining == 0) ||
                            (mins > 0 && sleepTimerMinutesRemaining > 0 && sleepTimerMinutesRemaining <= mins && sleepTimerMinutesRemaining > mins - 15)
                        UltraAmpButton(
                            label = lbl,
                            active = isAct,
                            onClick = { onSetSleepTimer(mins) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    UltraAmpButton(
                        label = if (keepScreenAwake) "KEEP AWAKE: ON" else "KEEP AWAKE: OFF",
                        active = keepScreenAwake,
                        onClick = onToggleKeepAwake,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                    UltraAmpButton(
                        label = if (resumeLastTrack) "AUTO-RESUME: ON" else "AUTO-RESUME: OFF",
                        active = resumeLastTrack,
                        onClick = onToggleResumeLast,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                }

                UltraAmpButton(
                    label = if (batteryUnrestricted) "BACKGROUND PLAY: UNRESTRICTED ✓" else "ALLOW BACKGROUND PLAY (BATTERY)",
                    active = batteryUnrestricted,
                    onClick = onRequestBatteryUnrestricted,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )

                }
                if (prefsTab == 3) {
                // SECTION 3: VISUALIZER
                PrefsSectionLabel("VISUALIZER ENGINE (${VIS_PRESET_NAMES.size} PRESETS)")
                val customFxCount = visCustomConfig.activeCustomCount()
                UltraAmpButton(
                    label = if (customFxCount > 0) "OPEN VISUALIZER CUSTOMIZER ($customFxCount FX ACTIVE)" else "OPEN VISUALIZER CUSTOMIZER (PREVIEW & FX)",
                    active = customFxCount > 0,
                    onClick = onOpenVisCustomizer,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                UltraAmpButton(
                    label = if (vis3dMode) "3D GYRO PERSPECTIVE: ON" else "3D GYRO PERSPECTIVE: OFF",
                    active = vis3dMode,
                    onClick = onToggleVis3dMode,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("AUTO:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    UltraAmpPrefs.cycleIntervalOptions.forEach { sec ->
                        UltraAmpButton(
                            label = "${sec}s",
                            active = visCycleSeconds == sec,
                            onClick = { onSelectVisCycleSeconds(sec) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("SENS:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    listOf(0.7f to "LOW", 1.0f to "MED", 1.45f to "HIGH").forEach { (sens, lbl) ->
                        UltraAmpButton(
                            label = lbl,
                            active = kotlin.math.abs(visSensitivity - sens) < 0.05f,
                            onClick = { onSelectVisSensitivity(sens) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                    UltraAmpButton(
                        label = if (visEcoFps) "ECO FPS" else "SMOOTH",
                        active = !visEcoFps,
                        onClick = onToggleVisEcoFps,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                }

                // Beat Reaction Amplitude
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "BEAT REACTION AMPLITUDE:",
                        color = Color(0xFFB7BED6),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        VisCustomConfig.beatAmplitudeOptions.forEach { (ampVal, lbl) ->
                            UltraAmpButton(
                                label = lbl,
                                active = kotlin.math.abs(visCustomConfig.beatAmplitude - ampVal) < 0.08f,
                                onClick = { onUpdateVisCustomConfig(visCustomConfig.copy(beatAmplitude = ampVal)) },
                                modifier = Modifier.weight(1f),
                                fontSize = 7.sp
                            )
                        }
                    }
                }

                // Per-Visualization Beat Reactive Effect Targets
                val safeBeatPreset = visPresetIndex.coerceIn(0, VIS_PRESET_NAMES.lastIndex)
                val currentBeatMask = visCustomConfig.beatMaskFor(safeBeatPreset)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        UltraAmpButton(
                            label = "◀",
                            onClick = {
                                onSelectVisPreset((safeBeatPreset - 1 + VIS_PRESET_NAMES.size) % VIS_PRESET_NAMES.size)
                            },
                            fontSize = 8.sp
                        )
                        Text(
                            text = "BEAT FX: ${VIS_PRESET_NAMES[safeBeatPreset]}",
                            color = UltraAmpColors.NeonGreen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.weight(1f)
                        )
                        UltraAmpButton(
                            label = "▶",
                            onClick = {
                                onSelectVisPreset((safeBeatPreset + 1) % VIS_PRESET_NAMES.size)
                            },
                            fontSize = 8.sp
                        )
                    }
                    VisCustomConfig.beatTargetOptions.chunked(3).forEach { rowTargets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            rowTargets.forEach { (bit, lbl) ->
                                val on = (currentBeatMask and bit) != 0
                                UltraAmpButton(
                                    label = lbl,
                                    active = on,
                                    onClick = {
                                        onUpdateVisCustomConfig(visCustomConfig.toggleBeatTarget(safeBeatPreset, bit))
                                    },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 7.sp
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        UltraAmpButton(
                            label = if (currentBeatMask == VisCustomConfig.BEAT_ALL) "ALL OFF" else "ALL ON",
                            onClick = {
                                val nextMask = if (currentBeatMask == VisCustomConfig.BEAT_ALL) 0 else VisCustomConfig.BEAT_ALL
                                onUpdateVisCustomConfig(visCustomConfig.setBeatMaskForPreset(safeBeatPreset, nextMask))
                            },
                            modifier = Modifier.weight(1f),
                            fontSize = 7.sp
                        )
                        UltraAmpButton(
                            label = "APPLY TO ALL ${VIS_PRESET_NAMES.size}",
                            onClick = {
                                onUpdateVisCustomConfig(
                                    visCustomConfig.applyBeatMaskToAll(currentBeatMask, VIS_PRESET_NAMES.size)
                                )
                            },
                            modifier = Modifier.weight(1f),
                            fontSize = 7.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("BRIGHT:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    UltraAmpPrefs.visBrightnessOptions.forEach { (valF, lbl) ->
                        UltraAmpButton(
                            label = lbl,
                            active = kotlin.math.abs(visBrightness - valF) < 0.05f,
                            onClick = { onSelectVisBrightness(valF) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("SPEED:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    UltraAmpPrefs.visSpeedOptions.forEach { (valF, lbl) ->
                        UltraAmpButton(
                            label = lbl,
                            active = kotlin.math.abs(visSpeed - valF) < 0.05f,
                            onClick = { onSelectVisSpeed(valF) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("TRAILS:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    UltraAmpPrefs.visTrailOptions.forEach { (valF, lbl) ->
                        UltraAmpButton(
                            label = lbl,
                            active = kotlin.math.abs(visTrails - valF) < 0.03f,
                            onClick = { onSelectVisTrails(valF) },
                            modifier = Modifier.weight(1f),
                            fontSize = 9.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("COLOR PALETTE:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    UltraAmpPrefs.visColorModes.chunked(5).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            rowItems.forEachIndexed { colIdx, lbl ->
                                val idx = rowIdx * 5 + colIdx
                                UltraAmpButton(
                                    label = lbl,
                                    active = visColorMode == idx,
                                    onClick = { onSelectVisColorMode(idx) },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 7.sp
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("PARTICLES:", color = Color(0xFFB7BED6), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    UltraAmpPrefs.visParticlesModes.forEachIndexed { idx, lbl ->
                        UltraAmpButton(
                            label = lbl,
                            active = visParticlesMode == idx,
                            onClick = { onSelectVisParticlesMode(idx) },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.sp
                        )
                    }
                }

                UltraAmpButton(
                    label = if (micVisActive) "LIVE ROOM MIC VIS: ON (REACTS WHEN IDLE)" else "LIVE ROOM MIC VIS: OFF (OPTIONAL)",
                    active = micVisActive,
                    onClick = {
                        if (micVisActive) {
                            AudioVisAnalyzer.stopMicCapture()
                            micVisActive = false
                            micStatusNote = "MIC VIS STOPPED"
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                val started = AudioVisAnalyzer.startMicCapture(context)
                                micVisActive = started
                                micStatusNote = if (started) "LIVE ROOM MIC ACTIVE" else "MIC INIT FAILED"
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 8.5.sp
                )
                micStatusNote?.let { note ->
                    Text(
                        text = note,
                        color = if (micVisActive) UltraAmpColors.NeonGreen else UltraAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp
                    )
                }

                }
                if (prefsTab == 4) {
                // SECTION 4: LIBRARY & STORAGE
                PrefsSectionLabel("LIBRARY & STORAGE")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "OFFLINE MEDIA: $offlineStorageMb MB",
                        color = UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "$totalLibraryTracks TRACKS",
                        color = UltraAmpColors.TitleBarGold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
                UltraAmpButton(
                    label = if (copyLocalFiles) "LOCAL IMPORT: COPY OFFLINE (DUPES STORAGE)" else "LOCAL IMPORT: DIRECT URI (ZERO COPY)",
                    active = !copyLocalFiles,
                    onClick = onToggleCopyLocalFiles,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    UltraAmpButton(
                        label = "VERIFY LIBRARY",
                        onClick = onVerifyLibrary,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                    UltraAmpButton(
                        label = "RESET EQ FLAT",
                        onClick = onResetEq,
                        modifier = Modifier.weight(1f),
                        fontSize = 9.sp
                    )
                }
                // SECTION 4B: OPTIONAL COMMUNITY FEATURES
                var communityEnabled by remember { mutableStateOf(UltraAmpPrefs.getCommunityEnabled(context)) }
                PrefsSectionLabel("COMMUNITY & ONLINE")
                UltraAmpButton(
                    label = if (communityEnabled) "COMMUNITY CHAT & CHESS: ENABLED" else "COMMUNITY CHAT & CHESS: OFF (OFFLINE MODE)",
                    active = communityEnabled,
                    onClick = {
                        communityEnabled = !communityEnabled
                        UltraAmpPrefs.setCommunityEnabled(context, communityEnabled)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                // SECTION 5: IN-APP GITHUB RELEASE UPDATER
                PrefsSectionLabel("APP UPDATES")
                UltraAmpButton(
                    label = if (autoUpdateEnabled) "AUTO-UPDATE IN BACKGROUND: ON" else "AUTO-UPDATE IN BACKGROUND: OFF",
                    active = autoUpdateEnabled,
                    onClick = {
                        autoUpdateEnabled = !autoUpdateEnabled
                        UltraAmpPrefs.setAutoUpdateEnabled(context, autoUpdateEnabled)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 8.5.sp
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(UltraAmpColors.LcdBlack)
                        .ultraAmpBevel(recessed = true)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = updateStatus,
                        color = if (updateInfo != null) UltraAmpColors.TitleBarGold else UltraAmpColors.NeonGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        UltraAmpButton(
                            label = if (isCheckingUpdate) "CHECKING..." else "CHECK FOR UPDATES",
                            onClick = {
                                if (!isCheckingUpdate && !isDownloadingUpdate) {
                                    isCheckingUpdate = true
                                    updateStatus = "CHECKING GITHUB RELEASES..."
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            AppUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
                                        }
                                        isCheckingUpdate = false
                                        res.fold(
                                            onSuccess = { info ->
                                                updateInfo = info
                                                updateStatus = if (info != null) {
                                                    val mb = if (info.apkSizeBytes > 0L) {
                                                        " (%.1f MB)".format(info.apkSizeBytes / (1024f * 1024f))
                                                    } else ""
                                                    "NEW RELEASE: ${info.tagName}$mb"
                                                } else {
                                                    "UP TO DATE (v${BuildConfig.VERSION_NAME})"
                                                }
                                            },
                                            onFailure = { err ->
                                                updateStatus = "UPDATE CHECK FAILED: ${err.message ?: "OFFLINE"}"
                                            }
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            fontSize = 8.5.sp
                        )
                        val avail = updateInfo
                        if (avail == null && cachedReadyUpdate != null) {
                            UltraAmpButton(
                                label = "INSTALL ${cachedReadyUpdate.tagName}",
                                active = true,
                                onClick = {
                                    AppUpdateChecker.launchApkInstaller(context, cachedReadyUpdate.apkFile)
                                        .fold(
                                            onSuccess = {
                                                updateStatus = "LAUNCHED INSTALLER FOR ${cachedReadyUpdate.tagName}"
                                            },
                                            onFailure = { err ->
                                                updateStatus = "INSTALL FAILED: ${err.message ?: "ERROR"}"
                                            }
                                        )
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 8.5.sp
                            )
                        }
                        if (avail != null) {
                            UltraAmpButton(
                                label = if (isDownloadingUpdate) "DL ${downloadPct}%" else "INSTALL ${avail.tagName}",
                                active = true,
                                onClick = {
                                    if (!isDownloadingUpdate) {
                                        isDownloadingUpdate = true
                                        downloadPct = 0
                                        updateStatus = "DOWNLOADING ${avail.tagName}..."
                                        scope.launch {
                                            val dlRes = withContext(Dispatchers.IO) {
                                                AppUpdateChecker.downloadAndInstallApk(context, avail) { pct ->
                                                    downloadPct = pct
                                                }
                                            }
                                            isDownloadingUpdate = false
                                            dlRes.fold(
                                                onSuccess = {
                                                    updateStatus = "LAUNCHED INSTALLER FOR ${avail.tagName}"
                                                },
                                                onFailure = { err ->
                                                    updateStatus = "INSTALL FAILED: ${err.message ?: "ERROR"}"
                                                }
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 8.5.sp
                            )
                        }
                    }
                }

                UltraAmpButton(
                    label = "PRIVACY POLICY",
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/distantvision85-svg/Ultra-Amp/blob/main/PRIVACY_POLICY.md")
                                )
                            )
                        } catch (_: Exception) {}
                    },
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                UltraAmpButton(
                    label = "SAVE STATE & CLOSE APP",
                    onClick = onCloseApp,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 9.sp
                )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PrefsSectionLabel(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(UltraAmpColors.NeonGreen)
        )
        Text(
            text = text,
            color = UltraAmpColors.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp
        )
    }
}
