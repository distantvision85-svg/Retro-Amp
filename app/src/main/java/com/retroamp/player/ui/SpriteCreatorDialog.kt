package com.retroamp.player.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.CustomSpriteFrame
import com.retroamp.player.data.CustomSpriteProfile
import com.retroamp.player.data.CustomSpriteStore
import com.retroamp.player.data.SpritePlayMode
import com.retroamp.player.data.SpriteStateTag
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class SpriteEditorTab(val label: String) {
    FRAMES("FRAMES"),
    CUTOUT("CUTOUT"),
    MOTION("MOTION"),
    TRANSFORM("TRANSFORM")
}

private enum class PreviewBackdrop(val label: String) {
    CHECKER("GRID"),
    DARK("DARK"),
    PASTEL("PASTEL"),
    TINT("DECK")
}

/**
 * 60fps Live Renderer for a user-assembled CustomSpriteProfile inside any deck's mascot slot
 * or inside the Sprite Creator preview window.
 */
@Composable
fun CustomSpriteLiveOverlay(
    profile: CustomSpriteProfile,
    primary: Color,
    secondary: Color,
    isPlaying: Boolean,
    bassEnergy: Float,
    animPhase: Float,
    happyTicks: Int,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    onFrameInfoChanged: ((index: Int, total: Int, tag: SpriteStateTag) -> Unit)? = null
) {
    val enabledFrames = remember(profile.frames) { profile.frames.filter { it.enabled } }
    val bitmapCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    val cacheKeySuffix = "${profile.bgRemoveEnabled}_${(profile.bgTolerance * 100).toInt()}_${(profile.bgFeather * 100).toInt()}"

    LaunchedEffect(enabledFrames, cacheKeySuffix) {
        val activeKeys = enabledFrames.map { "${it.id}|$cacheKeySuffix" }.toSet()
        bitmapCache.keys.toList().filter { it !in activeKeys }.forEach { bitmapCache.remove(it) }
        enabledFrames.forEach { frame ->
            val key = "${frame.id}|$cacheKeySuffix"
            if (!bitmapCache.containsKey(key)) {
                val bmp: Bitmap? = CustomSpriteStore.decodeProcessedFrame(
                    filePath = frame.filePath,
                    bgRemoveEnabled = profile.bgRemoveEnabled,
                    bgTolerance = profile.bgTolerance,
                    bgFeather = profile.bgFeather,
                    maxDim = 512
                )
                if (bmp != null) {
                    bitmapCache[key] = bmp.asImageBitmap()
                }
            }
        }
    }

    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(enabledFrames.size, profile.playMode, profile.fps) {
        var last = System.currentTimeMillis()
        while (true) {
            delay(33L)
            val now = System.currentTimeMillis()
            elapsedMs += (now - last).coerceIn(1L, 120L)
            last = now
        }
    }

    val activeIdx = CustomSpriteStore.resolveActiveFrameIndex(
        enabledFrames = enabledFrames,
        playMode = profile.playMode,
        elapsedMs = elapsedMs,
        isPlaying = isPlaying,
        bassEnergy = bassEnergy,
        happyTicks = happyTicks,
        fps = profile.fps
    )

    val activeFrame = if (activeIdx in enabledFrames.indices) enabledFrames[activeIdx] else null
    LaunchedEffect(activeIdx, enabledFrames.size, activeFrame?.stateTag) {
        if (activeFrame != null) {
            onFrameInfoChanged?.invoke(activeIdx + 1, enabledFrames.size, activeFrame.stateTag)
        }
    }

    val bmp = activeFrame?.let { bitmapCache["${it.id}|$cacheKeySuffix"] }

    // Procedural 60fps 2.5D rigging layered cleanly over the 1:1 sprite frame
    val bassBounceOffset = if (profile.bassBounce && isPlaying) -bassEnergy * 10f else 0f
    val breathScale = if (profile.idleBreath) 1f + sin(animPhase * 1.4f) * (if (isPlaying) 0.03f else 0.025f) else 1f
    val beatScaleBoost = if (profile.bassBounce && isPlaying) bassEnergy * 0.08f else 0f
    val tapJumpOffset = if (profile.tapJump && happyTicks > 0) -sin((happyTicks / 22f) * PI).toFloat() * 18f else 0f
    val tapScaleBoost = if (profile.tapJump && happyTicks > 0) 0.10f * sin((happyTicks / 22f) * PI).toFloat() else 0f
    val tiltDeg = if (profile.beatTilt && isPlaying) sin(animPhase * 2.1f) * (2.5f + bassEnergy * 5.5f) else if (profile.idleBreath) sin(animPhase * 0.8f) * 1.5f else 0f

    val finalScaleX = profile.scale * (breathScale + beatScaleBoost + tapScaleBoost) * (if (profile.flipH) -1f else 1f)
    val finalScaleY = profile.scale * (breathScale - beatScaleBoost * 0.4f + tapScaleBoost) * (if (profile.flipV) -1f else 1f)

    Box(
        modifier = modifier.then(
            if (onTap != null) Modifier.clickable { onTap() } else Modifier
        ),
        contentAlignment = Alignment.Center
    ) {
        // Optional beat-reactive halo behind sprite
        if (profile.sparkleHalo && (isPlaying || happyTicks > 0)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val glowAlpha = if (happyTicks > 0) 0.42f else (0.14f + bassEnergy * 0.24f)
                val radius = size.minDimension * (0.42f + bassEnergy * 0.08f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = glowAlpha), secondary.copy(alpha = glowAlpha * 0.45f), Color.Transparent),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }

        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = profile.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = profile.offsetX * size.width
                        translationY = profile.offsetY * size.height + bassBounceOffset + tapJumpOffset
                        scaleX = finalScaleX
                        scaleY = finalScaleY
                        rotationZ = profile.rotationDeg + tiltDeg
                    }
            )
        } else if (enabledFrames.isEmpty()) {
            Text("NO FRAMES", color = Color.White.copy(alpha = 0.5f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        }

        // Tap burst hearts & sparkles
        if (happyTicks > 0) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val progress = 1f - (happyTicks / 22f).coerceIn(0f, 1f)
                for (i in 0 until 6) {
                    val angle = (i * 60.0 + progress * 35.0) * (PI / 180.0)
                    val dist = size.minDimension * (0.18f + progress * 0.34f)
                    val px = center.x + (cos(angle) * dist).toFloat()
                    val py = center.y + (sin(angle) * dist).toFloat() - progress * 14f
                    val alpha = (1f - progress).coerceIn(0f, 1f)
                    drawCircle(
                        color = if (i % 2 == 0) primary.copy(alpha = alpha) else secondary.copy(alpha = alpha),
                        radius = (5.5f - progress * 3f).coerceAtLeast(2f),
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

/**
 * Full-featured Sprite Creator modal with:
 * - 60fps Live Preview Window (backdrop switcher, play/pause, beat sim, tap test)
 * - Horizontal Frame Assembler with "+" multi-photo upload series
 * - Per-frame state tagging, duration, reorder, duplicate, enable/disable, delete
 * - Offline Auto-Cutout (tolerance + feather), Motion Rig, and Transform editors
 */
@Composable
fun SpriteCreatorDialog(
    deckSlug: String,
    deckTitle: String,
    primary: Color,
    secondary: Color,
    initialProfile: CustomSpriteProfile?,
    onDismiss: () -> Unit,
    onSaved: (CustomSpriteProfile) -> Unit,
    onResetDeck: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draft by remember(deckSlug) {
        mutableStateOf(
            initialProfile ?: CustomSpriteProfile(
                deckSlug = deckSlug,
                title = "$deckTitle Sprite",
                elementSlot = "mascot"
            )
        )
    }
    var selectedFrameId by remember(deckSlug) { mutableStateOf(draft.frames.firstOrNull()?.id) }
    var activeTab by remember { mutableStateOf(SpriteEditorTab.FRAMES) }
    var previewBackdrop by remember { mutableStateOf(PreviewBackdrop.CHECKER) }
    var previewPlaying by remember { mutableStateOf(true) }
    var simulateBeat by remember { mutableStateOf(true) }
    var previewHappyTicks by remember { mutableIntStateOf(0) }
    var previewTapBurst by remember { mutableIntStateOf(0) }
    var previewPhase by remember { mutableFloatStateOf(0f) }
    var previewBass by remember { mutableFloatStateOf(0.18f) }
    var frameStatusText by remember { mutableStateOf("0 / 0") }
    var isImporting by remember { mutableStateOf(false) }

    val thumbCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(draft.frames) {
        draft.frames.forEach { frame ->
            if (!thumbCache.containsKey(frame.id)) {
                val bmp = CustomSpriteStore.decodeProcessedFrame(
                    filePath = frame.filePath,
                    bgRemoveEnabled = false,
                    bgTolerance = 0.18f,
                    bgFeather = 0.08f,
                    maxDim = 160
                )
                if (bmp != null) thumbCache[frame.id] = bmp.asImageBitmap()
            }
        }
    }

    LaunchedEffect(previewTapBurst) {
        if (previewTapBurst > 0) {
            previewHappyTicks = 22
            while (previewHappyTicks > 0) {
                delay(32L)
                previewHappyTicks -= 1
            }
        }
    }

    LaunchedEffect(previewPlaying, simulateBeat) {
        while (true) {
            delay(33L)
            previewPhase += if (previewPlaying) 0.11f else 0.04f
            previewBass = if (previewPlaying && simulateBeat) {
                ((sin(previewPhase * 2.8f) * 0.5f + 0.5f) * 0.72f + 0.14f).coerceIn(0f, 1f)
            } else {
                0.06f
            }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            isImporting = true
            scope.launch {
                val imported = mutableListOf<CustomSpriteFrame>()
                uris.forEach { uri ->
                    CustomSpriteStore.importFrameFromUri(
                        context = context,
                        deckSlug = deckSlug,
                        uri = uri,
                        defaultDurationMs = (1000 / draft.fps.coerceIn(1, 24)).coerceIn(60, 800)
                    )?.let(imported::add)
                }
                if (imported.isNotEmpty()) {
                    val nextFrames = draft.frames + imported
                    draft = draft.copy(frames = nextFrames)
                    if (selectedFrameId == null) selectedFrameId = imported.first().id
                }
                isImporting = false
            }
        }
    }

    val selectedIndex = draft.frames.indexOfFirst { it.id == selectedFrameId }
    val selectedFrame = if (selectedIndex in draft.frames.indices) draft.frames[selectedIndex] else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE0080A12))
            .systemBarsPadding()
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF131624))
                .border(1.5.dp, Brush.horizontalGradient(listOf(primary, secondary)), RoundedCornerShape(20.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "SPRITE CREATOR • 1:1 ENGINE",
                        color = primary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    Text(
                        "$deckTitle · Local Private Catalog",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF23273B))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // LIVE 60FPS PREVIEW WINDOW
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            ) {
                when (previewBackdrop) {
                    PreviewBackdrop.CHECKER -> {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cell = 18f
                            val cols = (size.width / cell).toInt() + 1
                            val rows = (size.height / cell).toInt() + 1
                            for (r in 0 until rows) {
                                for (c in 0 until cols) {
                                    val isLight = (r + c) % 2 == 0
                                    drawRect(
                                        color = if (isLight) Color(0xFF2A2E40) else Color(0xFF1B1E2B),
                                        topLeft = Offset(c * cell, r * cell),
                                        size = Size(cell, cell)
                                    )
                                }
                            }
                        }
                    }
                    PreviewBackdrop.DARK -> Box(Modifier.fillMaxSize().background(Color(0xFF0A0C14)))
                    PreviewBackdrop.PASTEL -> Box(Modifier.fillMaxSize().background(Color(0xFFFFEDF5)))
                    PreviewBackdrop.TINT -> Box(
                        Modifier.fillMaxSize().background(
                            Brush.radialGradient(listOf(primary.copy(alpha = 0.35f), Color(0xFF11131E)))
                        )
                    )
                }

                if (draft.frames.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clickable {
                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(primary.copy(alpha = 0.25f))
                                .border(1.5.dp, primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light)
                        }
                        Text(
                            if (isImporting) "Importing frames..." else "Tap to upload your 1st frame or series",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    CustomSpriteLiveOverlay(
                        profile = draft,
                        primary = primary,
                        secondary = secondary,
                        isPlaying = previewPlaying,
                        bassEnergy = previewBass,
                        animPhase = previewPhase,
                        happyTicks = previewHappyTicks,
                        modifier = Modifier
                            .size(164.dp)
                            .align(Alignment.Center),
                        onTap = { previewTapBurst += 1 },
                        onFrameInfoChanged = { idx, total, tag ->
                            frameStatusText = "F $idx/$total • ${tag.label}"
                        }
                    )
                }

                // Live Preview HUD badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xB0000000))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        "${draft.playMode.label} · $frameStatusText · ${draft.fps}FPS",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Backdrop Switcher
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    PreviewBackdrop.entries.forEach { bg ->
                        val active = previewBackdrop == bg
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) primary.copy(alpha = 0.9f) else Color(0x99000000))
                                .clickable { previewBackdrop = bg }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(bg.label, color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // PREVIEW TRANSPORT BAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CreatorMiniChip(if (previewPlaying) "⏸ PAUSE" else "▶ PLAY", previewPlaying, primary, Modifier.weight(1f)) {
                    previewPlaying = !previewPlaying
                }
                CreatorMiniChip(if (simulateBeat) "💓 BEAT ON" else "💓 BEAT OFF", simulateBeat, secondary, Modifier.weight(1f)) {
                    simulateBeat = !simulateBeat
                }
                CreatorMiniChip("✨ TAP TEST", previewHappyTicks > 0, primary, Modifier.weight(1f)) {
                    previewTapBurst += 1
                }
            }

            // FRAME ASSEMBLER STRIP WITH "+" MULTI-PHOTO UPLOAD
            Text(
                "FRAME SERIES (${draft.frames.size})",
                color = Color.White.copy(alpha = 0.72f),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                draft.frames.forEachIndexed { idx, frame ->
                    val isSel = frame.id == selectedFrameId
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (frame.enabled) Color(0xFF20253A) else Color(0xFF171822))
                            .border(
                                width = if (isSel) 2.dp else 1.dp,
                                color = if (isSel) primary else Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedFrameId = frame.id }
                    ) {
                        val thumb = thumbCache[frame.id]
                        if (thumb != null) {
                            Image(
                                bitmap = thumb,
                                contentDescription = "Frame ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                alpha = if (frame.enabled) 1f else 0.35f,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xC0000000))
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        ) {
                            Text("${idx + 1}", color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(if (frame.stateTag == SpriteStateTag.AUTO) Color(0x99000000) else primary.copy(alpha = 0.85f))
                                .padding(vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(frame.stateTag.label, color = Color.White, fontSize = 6.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }

                // "+" ADD FRAME / SERIES BUTTON
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(primary.copy(alpha = 0.16f))
                        .border(1.5.dp, primary, RoundedCornerShape(10.dp))
                        .clickable {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (isImporting) "…" else "+", color = primary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("ADD", color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // EDITOR TABS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SpriteEditorTab.entries.forEach { tab ->
                    CreatorMiniChip(tab.label, activeTab == tab, if (tab == SpriteEditorTab.CUTOUT) secondary else primary, Modifier.weight(1f)) {
                        activeTab = tab
                    }
                }
            }

            // SCROLLABLE TAB PANEL
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1A1E30))
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (activeTab) {
                    SpriteEditorTab.FRAMES -> {
                        if (selectedFrame == null) {
                            Text(
                                "Tap the + ADD button above to upload 1 or multiple character images to assemble your animated sprite series.",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 11.sp
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                CreatorMiniChip("◀", false, primary, Modifier.weight(1f)) {
                                    if (selectedIndex > 0) {
                                        val list = draft.frames.toMutableList()
                                        val tmp = list[selectedIndex - 1]
                                        list[selectedIndex - 1] = list[selectedIndex]
                                        list[selectedIndex] = tmp
                                        draft = draft.copy(frames = list)
                                    }
                                }
                                CreatorMiniChip("▶", false, primary, Modifier.weight(1f)) {
                                    if (selectedIndex in 0 until draft.frames.lastIndex) {
                                        val list = draft.frames.toMutableList()
                                        val tmp = list[selectedIndex + 1]
                                        list[selectedIndex + 1] = list[selectedIndex]
                                        list[selectedIndex] = tmp
                                        draft = draft.copy(frames = list)
                                    }
                                }
                                CreatorMiniChip("⧉ DUP", false, secondary, Modifier.weight(1.2f)) {
                                    val copy = selectedFrame.copy(id = UUID.randomUUID().toString().take(8))
                                    val list = draft.frames.toMutableList()
                                    list.add(selectedIndex + 1, copy)
                                    draft = draft.copy(frames = list)
                                    selectedFrameId = copy.id
                                }
                                CreatorMiniChip(if (selectedFrame.enabled) "ON" else "OFF", selectedFrame.enabled, primary, Modifier.weight(1f)) {
                                    val list = draft.frames.map { if (it.id == selectedFrame.id) it.copy(enabled = !it.enabled) else it }
                                    draft = draft.copy(frames = list)
                                }
                                CreatorMiniChip("🗑", false, Color(0xFFFF5C7C), Modifier.weight(1f)) {
                                    val list = draft.frames.filterNot { it.id == selectedFrame.id }
                                    draft = draft.copy(frames = list)
                                    selectedFrameId = list.firstOrNull()?.id
                                }
                            }

                            Text("STATE TAG (for STATE playback mode)", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                SpriteStateTag.entries.forEach { tag ->
                                    CreatorMiniChip(tag.label, selectedFrame.stateTag == tag, secondary) {
                                        val list = draft.frames.map { if (it.id == selectedFrame.id) it.copy(stateTag = tag) else it }
                                        draft = draft.copy(frames = list)
                                    }
                                }
                            }

                            EditorSliderRow(
                                label = "FRAME DURATION",
                                valueLabel = "${selectedFrame.durationMs} ms",
                                value = selectedFrame.durationMs.toFloat(),
                                range = 60f..1200f,
                                accent = primary
                            ) { v ->
                                val list = draft.frames.map { if (it.id == selectedFrame.id) it.copy(durationMs = v.toInt()) else it }
                                draft = draft.copy(frames = list)
                            }
                        }
                    }

                    SpriteEditorTab.CUTOUT -> {
                        EditorToggleRow(
                            label = "Auto Cutout (Corner Flood-Fill)",
                            checked = draft.bgRemoveEnabled,
                            accent = secondary
                        ) { draft = draft.copy(bgRemoveEnabled = it) }
                        Text(
                            "Removes solid backgrounds offline on-device. Transparent PNG/WebP files are preserved automatically.",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 9.5.sp
                        )
                        EditorSliderRow(
                            label = "COLOR TOLERANCE",
                            valueLabel = "${(draft.bgTolerance * 100).toInt()}%",
                            value = draft.bgTolerance,
                            range = 0.04f..0.55f,
                            accent = secondary
                        ) { draft = draft.copy(bgTolerance = it) }
                        EditorSliderRow(
                            label = "EDGE FEATHER",
                            valueLabel = "${(draft.bgFeather * 100).toInt()}%",
                            value = draft.bgFeather,
                            range = 0f..0.25f,
                            accent = primary
                        ) { draft = draft.copy(bgFeather = it) }
                    }

                    SpriteEditorTab.MOTION -> {
                        Text("PLAYBACK MODE", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            SpritePlayMode.entries.forEach { mode ->
                                CreatorMiniChip(mode.label, draft.playMode == mode, primary, Modifier.weight(1f)) {
                                    draft = draft.copy(playMode = mode)
                                }
                            }
                        }
                        EditorSliderRow(
                            label = "TARGET FPS",
                            valueLabel = "${draft.fps} fps",
                            value = draft.fps.toFloat(),
                            range = 2f..24f,
                            accent = secondary
                        ) { draft = draft.copy(fps = it.toInt()) }
                        EditorToggleRow("Bass Bounce & Squash", draft.bassBounce, primary) { draft = draft.copy(bassBounce = it) }
                        EditorToggleRow("Idle Breathing Drift", draft.idleBreath, primary) { draft = draft.copy(idleBreath = it) }
                        EditorToggleRow("Rhythmic Beat Tilt", draft.beatTilt, secondary) { draft = draft.copy(beatTilt = it) }
                        EditorToggleRow("Tap-to-Jump & Hearts", draft.tapJump, primary) { draft = draft.copy(tapJump = it) }
                        EditorToggleRow("Beat Sparkle Halo", draft.sparkleHalo, secondary) { draft = draft.copy(sparkleHalo = it) }
                    }

                    SpriteEditorTab.TRANSFORM -> {
                        EditorSliderRow("SCALE", "${"%.2f".format(draft.scale)}x", draft.scale, 0.4f..2.2f, primary) { draft = draft.copy(scale = it) }
                        EditorSliderRow("OFFSET X", "${(draft.offsetX * 100).toInt()}%", draft.offsetX, -0.5f..0.5f, secondary) { draft = draft.copy(offsetX = it) }
                        EditorSliderRow("OFFSET Y", "${(draft.offsetY * 100).toInt()}%", draft.offsetY, -0.5f..0.5f, secondary) { draft = draft.copy(offsetY = it) }
                        EditorSliderRow("ROTATION", "${draft.rotationDeg.toInt()}°", draft.rotationDeg, -45f..45f, primary) { draft = draft.copy(rotationDeg = it) }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CreatorMiniChip("FLIP H", draft.flipH, primary, Modifier.weight(1f)) { draft = draft.copy(flipH = !draft.flipH) }
                            CreatorMiniChip("FLIP V", draft.flipV, secondary, Modifier.weight(1f)) { draft = draft.copy(flipV = !draft.flipV) }
                            CreatorMiniChip("RESET", false, Color(0xFFFF8866), Modifier.weight(1f)) {
                                draft = draft.copy(scale = 1f, offsetX = 0f, offsetY = 0f, rotationDeg = 0f, flipH = false, flipV = false)
                            }
                        }
                    }
                }
            }

            // BOTTOM ACTIONS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CreatorMiniChip("RESET DECK", false, Color(0xFFFF5C7C)) {
                    CustomSpriteStore.deleteProfile(context, deckSlug, "mascot")
                    onResetDeck()
                }
                Spacer(Modifier.weight(1f))
                CreatorMiniChip("CANCEL", false, Color(0xFF7B829D)) { onDismiss() }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (draft.frames.isNotEmpty()) primary else Color(0xFF393E54))
                        .clickable(enabled = draft.frames.isNotEmpty()) {
                            CustomSpriteStore.saveProfile(context, draft)
                            onSaved(draft)
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(
                        "SAVE TO DECK",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatorMiniChip(
    label: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) accent.copy(alpha = 0.88f) else Color(0xFF23283D))
            .border(1.dp, if (active) Color.White.copy(alpha = 0.7f) else accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color.White.copy(alpha = 0.78f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(valueLabel, color = accent, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF333952)
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}

@Composable
private fun EditorToggleRow(
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                uncheckedTrackColor = Color(0xFF2D3348)
            )
        )
    }
}
