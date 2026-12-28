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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroamp.player.data.ButtonStylePreset
import com.retroamp.player.data.CustomDeckLayoutConfig
import com.retroamp.player.data.CustomElementOverride
import com.retroamp.player.data.CustomSpriteFrame
import com.retroamp.player.data.CustomSpriteProfile
import com.retroamp.player.data.CustomSpriteStore
import com.retroamp.player.data.DeckElementSlot
import com.retroamp.player.data.RemoteSkinLayout
import com.retroamp.player.data.SkinRect
import com.retroamp.player.data.SpritePlayMode
import com.retroamp.player.data.SpriteStateTag
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class SpriteEditorTab(val label: String) {
    PLAYER("PLAYER"),
    BUTTONS("BUTTONS"),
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
 * or inside the Sprite Creator preview window. Reacts immediately on touch-down & hold, and pops
 * a spring jump + sparkle burst on release!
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
    var isTouched by remember { mutableStateOf(false) }
    val latestOnTap by rememberUpdatedState(onTap)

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
                if (bmp != null) bitmapCache[key] = bmp.asImageBitmap()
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
        fps = profile.fps,
        isTouched = isTouched
    )

    val activeFrame = if (activeIdx in enabledFrames.indices) enabledFrames[activeIdx] else null
    LaunchedEffect(activeIdx, enabledFrames.size, activeFrame?.stateTag, isTouched) {
        if (activeFrame != null) {
            onFrameInfoChanged?.invoke(activeIdx + 1, enabledFrames.size, if (isTouched) SpriteStateTag.TAP else activeFrame.stateTag)
        }
    }

    val bmp = activeFrame?.let { bitmapCache["${it.id}|$cacheKeySuffix"] }

    val bassBounceOffset = if (profile.bassBounce && isPlaying) -bassEnergy * 10f else 0f
    val breathScale = if (profile.idleBreath) 1f + sin(animPhase * 1.4f) * (if (isPlaying) 0.03f else 0.025f) else 1f
    val beatScaleBoost = if (profile.bassBounce && isPlaying) bassEnergy * 0.08f else 0f
    val tapJumpOffset = if (profile.tapJump && happyTicks > 0) -sin((happyTicks / 22f) * PI).toFloat() * 18f else 0f
    val tapScaleBoost = if (profile.tapJump && happyTicks > 0) 0.10f * sin((happyTicks / 22f) * PI).toFloat() else 0f
    val touchSquashX = if (isTouched) 1.12f else 1f
    val touchSquashY = if (isTouched) 0.88f else 1f
    val tiltDeg = if (isTouched) 6f else if (profile.beatTilt && isPlaying) sin(animPhase * 2.1f) * (2.5f + bassEnergy * 5.5f) else if (profile.idleBreath) sin(animPhase * 0.8f) * 1.5f else 0f

    val finalScaleX = profile.scale * touchSquashX * (breathScale + beatScaleBoost + tapScaleBoost) * (if (profile.flipH) -1f else 1f)
    val finalScaleY = profile.scale * touchSquashY * (breathScale - beatScaleBoost * 0.4f + tapScaleBoost) * (if (profile.flipV) -1f else 1f)

    Box(
        modifier = modifier.then(
            if (onTap != null) {
                Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isTouched = true
                        val up = waitForUpOrCancellation()
                        isTouched = false
                        if (up != null) latestOnTap?.invoke()
                    }
                }
            } else Modifier
        ),
        contentAlignment = Alignment.Center
    ) {
        if ((profile.sparkleHalo && (isPlaying || happyTicks > 0)) || isTouched) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val glowAlpha = if (isTouched) 0.52f else if (happyTicks > 0) 0.42f else (0.14f + bassEnergy * 0.24f)
                val radius = size.minDimension * (if (isTouched) 0.52f else 0.42f + bassEnergy * 0.08f)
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
                        translationY = profile.offsetY * size.height + bassBounceOffset + tapJumpOffset + (if (isTouched) 4f else 0f)
                        scaleX = finalScaleX
                        scaleY = finalScaleY
                        rotationZ = profile.rotationDeg + tiltDeg
                    }
            )
        } else if (enabledFrames.isEmpty()) {
            Text("NO FRAMES", color = Color.White.copy(alpha = 0.5f), fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        }

        if (happyTicks > 0 || isTouched) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val progress = if (isTouched) 0.22f else 1f - (happyTicks / 22f).coerceIn(0f, 1f)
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
 * Interactive touch-reactive deck button (State 1 Normal <-> State 2 Pressed -> State 1 Released).
 * Works on both the live player deck and inside the Studio live touch-test pad.
 */
@Composable
fun InteractiveDeckButton(
    slot: DeckElementSlot,
    override: CustomElementOverride?,
    primary: Color,
    secondary: Color,
    isActive: Boolean,
    isPlaying: Boolean,
    bassEnergy: Float,
    modifier: Modifier = Modifier,
    nativeButtonBmp: ImageBitmap? = null,
    nativePressedBmp: ImageBitmap? = null,
    onPressChanged: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit
) {
    val style = override?.buttonStyle ?: ButtonStylePreset.ORIGINAL
    val pressScale = override?.pressScale ?: 0.90f
    val pressGlow = override?.pressGlow ?: true
    val scale = override?.scale ?: 1.0f
    val rot = override?.rotationDeg ?: 0f
    val flipH = override?.flipH ?: false

    var isPressed by remember { mutableStateOf(false) }
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnPressChanged by rememberUpdatedState(onPressChanged)

    var state1Bmp by remember(override?.state1Path, override?.bgRemoveEnabled, override?.bgTolerance, override?.bgFeather) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var state2Bmp by remember(override?.state2Path, override?.bgRemoveEnabled, override?.bgTolerance, override?.bgFeather) {
        mutableStateOf<ImageBitmap?>(null)
    }

    LaunchedEffect(override?.state1Path, override?.bgRemoveEnabled, override?.bgTolerance, override?.bgFeather) {
        val p = override?.state1Path
        state1Bmp = if (!p.isNullOrBlank()) {
            CustomSpriteStore.decodeProcessedFrame(
                filePath = p,
                bgRemoveEnabled = override.bgRemoveEnabled,
                bgTolerance = override.bgTolerance,
                bgFeather = override.bgFeather,
                maxDim = 320
            )?.asImageBitmap()
        } else null
    }
    LaunchedEffect(override?.state2Path, override?.bgRemoveEnabled, override?.bgTolerance, override?.bgFeather) {
        val p = override?.state2Path
        state2Bmp = if (!p.isNullOrBlank()) {
            CustomSpriteStore.decodeProcessedFrame(
                filePath = p,
                bgRemoveEnabled = override.bgRemoveEnabled,
                bgTolerance = override.bgTolerance,
                bgFeather = override.bgFeather,
                maxDim = 320
            )?.asImageBitmap()
        } else null
    }

    val glyph = when {
        slot == DeckElementSlot.PLAY_BTN && isPlaying -> "⏸"
        slot == DeckElementSlot.PLAY_BTN -> "▶"
        else -> slot.defaultGlyph
    }

    val effectiveScale = scale * (if (isPressed) pressScale else 1f)
    val effectiveScaleX = effectiveScale * (if (flipH) -1f else 1f)

    Box(
        modifier = modifier.pointerInput(slot.id) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                latestOnPressChanged?.invoke(true)
                val up = waitForUpOrCancellation()
                isPressed = false
                latestOnPressChanged?.invoke(false)
                if (up != null) latestOnClick()
            }
        },
        contentAlignment = Alignment.Center
    ) {
        // Optional press glow halo (State 2 touch highlight)
        if (isPressed && pressGlow) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.62f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(primary.copy(alpha = 0.55f), secondary.copy(alpha = 0.25f), Color.Transparent),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
            }
        }

        val userImg = if (isPressed) (state2Bmp ?: state1Bmp) else state1Bmp
        val nativeImg = if (isPressed) (nativePressedBmp ?: nativeButtonBmp) else nativeButtonBmp
        val activeImg = userImg ?: if (style == ButtonStylePreset.ORIGINAL) nativeImg else null
        if (activeImg != null && (style == ButtonStylePreset.CUSTOM_IMAGE || style == ButtonStylePreset.ORIGINAL)) {
            if (slot == DeckElementSlot.PLAY_BTN && isPlaying && userImg == null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * (0.48f + bassEnergy * 0.10f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(primary.copy(alpha = 0.36f + bassEnergy * 0.25f), Color.Transparent),
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center
                    )
                }
            }
            Image(
                bitmap = activeImg,
                contentDescription = slot.label,
                contentScale = if (userImg == null) ContentScale.FillBounds else ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = effectiveScaleX
                        scaleY = effectiveScale
                        rotationZ = rot
                        translationY = if (isPressed) 2.5f else 0f
                        alpha = if (isPressed && state2Bmp == null && nativePressedBmp == null) 0.86f else 1f
                    }
            )
            if (isActive && (slot == DeckElementSlot.SHUFFLE_BTN || slot == DeckElementSlot.REPEAT_BTN || slot == DeckElementSlot.FAV_BTN)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (slot == DeckElementSlot.SHUFFLE_BTN) primary else secondary)
                        .border(1.dp, Color.White, CircleShape)
                )
            }
        } else {
            when (style) {
                ButtonStylePreset.ORIGINAL -> {
                    // Transparent hit-zone over original deck art + active/playing/pressed indicator
                    if (slot == DeckElementSlot.PLAY_BTN && (isPlaying || isPressed)) {
                        Box(
                            modifier = Modifier
                                .size((30f + bassEnergy * 7f).dp)
                                .graphicsLayer { scaleX = effectiveScale; scaleY = effectiveScale }
                                .clip(CircleShape)
                                .background(primary.copy(alpha = if (isPressed) 0.55f else 0.25f + bassEnergy * 0.25f))
                                .border(if (isPressed) 2.4.dp else 1.8.dp, if (isPressed) Color.White else primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(glyph, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    } else if (isActive && (slot == DeckElementSlot.SHUFFLE_BTN || slot == DeckElementSlot.REPEAT_BTN)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (slot == DeckElementSlot.SHUFFLE_BTN) primary else secondary)
                                .border(1.dp, Color.White, CircleShape)
                        )
                    } else if (isPressed) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.75f)
                                .clip(CircleShape)
                                .background(primary.copy(alpha = 0.24f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        )
                    }
                }

                ButtonStylePreset.GLOSSY_PILL -> {
                    val shape = if (slot == DeckElementSlot.PLAY_BTN) CircleShape else RoundedCornerShape(14.dp)
                    val topC = if (isPressed) secondary else primary
                    val botC = if (isPressed) primary.copy(alpha = 0.85f) else Color(0xFF1E2233)
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.88f)
                            .graphicsLayer { scaleX = effectiveScaleX; scaleY = effectiveScale; rotationZ = rot }
                            .clip(shape)
                            .background(Brush.verticalGradient(listOf(topC, botC)))
                            .border(if (isPressed) 2.dp else 1.3.dp, Color.White.copy(alpha = if (isPressed) 0.95f else 0.65f), shape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(glyph, color = Color.White, fontSize = if (slot == DeckElementSlot.PLAY_BTN) 16.sp else 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }

                ButtonStylePreset.NEON_RING -> {
                    val shape = CircleShape
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.88f)
                            .graphicsLayer { scaleX = effectiveScaleX; scaleY = effectiveScale; rotationZ = rot }
                            .clip(shape)
                            .background(if (isPressed) primary.copy(alpha = 0.45f) else Color(0xCC0C0F1C))
                            .border(
                                width = if (isPressed) 2.6.dp else 1.8.dp,
                                brush = Brush.linearGradient(if (isPressed) listOf(Color.White, secondary) else listOf(primary, secondary)),
                                shape = shape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(glyph, color = if (isPressed) Color.White else secondary, fontSize = if (slot == DeckElementSlot.PLAY_BTN) 16.sp else 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                ButtonStylePreset.KAWAII_BOW -> {
                    val shape = RoundedCornerShape(18.dp)
                    val bg = if (isPressed) Color(0xFFFF8EC7) else Color(0xFFFFD8EC)
                    val borderC = if (isPressed) Color.White else primary
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.88f)
                            .graphicsLayer { scaleX = effectiveScaleX; scaleY = effectiveScale; rotationZ = rot }
                            .clip(shape)
                            .background(bg)
                            .border(2.dp, borderC, shape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (isPressed) "🎀" else glyph, color = Color(0xFF4A1936), fontSize = if (slot == DeckElementSlot.PLAY_BTN) 15.sp else 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                ButtonStylePreset.PIXEL_RETRO -> {
                    val shape = RoundedCornerShape(4.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.86f)
                            .graphicsLayer {
                                scaleX = effectiveScaleX
                                scaleY = effectiveScale
                                rotationZ = rot
                                translationY = if (isPressed) 3f else 0f
                            }
                            .clip(shape)
                            .background(if (isPressed) primary else Color(0xFF282D42))
                            .border(2.dp, if (isPressed) Color.White else secondary, shape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(glyph, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }

                ButtonStylePreset.CHROME_GEM -> {
                    val shape = CircleShape
                    val grad = if (isPressed) {
                        listOf(Color.White, primary, Color(0xFF3E445A))
                    } else {
                        listOf(Color(0xFFF5F7FF), Color(0xFFA9B4CC), Color(0xFF535B70))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.88f)
                            .graphicsLayer { scaleX = effectiveScaleX; scaleY = effectiveScale; rotationZ = rot }
                            .clip(shape)
                            .background(Brush.linearGradient(grad))
                            .border(1.8.dp, Color.White, shape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(glyph, color = if (isPressed) Color.White else Color(0xFF1A1E2B), fontSize = if (slot == DeckElementSlot.PLAY_BTN) 15.sp else 12.sp, fontWeight = FontWeight.Black)
                    }
                }

                ButtonStylePreset.HEART_BADGE -> {
                    val shape = CircleShape
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.88f)
                            .graphicsLayer { scaleX = effectiveScaleX; scaleY = effectiveScale; rotationZ = rot }
                            .clip(shape)
                            .background(if (isPressed) Color(0xFFFF3D7F) else Color(0xDDFF6FA3))
                            .border(1.8.dp, Color.White, shape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (isPressed) "💖" else glyph, color = Color.White, fontSize = if (slot == DeckElementSlot.PLAY_BTN) 15.sp else 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                ButtonStylePreset.CUSTOM_IMAGE -> {
                    // Fallback placeholder until user uploads State 1 / State 2 art
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.85f)
                            .graphicsLayer { scaleX = effectiveScaleX; scaleY = effectiveScale }
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPressed) primary.copy(alpha = 0.7f) else Color(0xAA202438))
                            .border(1.5.dp, secondary, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (isPressed) "S2" else glyph, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Full-featured Deck & Sprite Studio modal:
 * - PLAYER tab: Shows the selected player chassis, tap-to-edit every graphic element, and touch-and-hold drag to reposition!
 * - BUTTONS tab: 8 button styles + State 1 (Normal) / State 2 (Pressed) image upload + live touch test pad!
 * - FRAMES / CUTOUT / MOTION / TRANSFORM tabs: 1:1 Sprite Creator with "+" multi-photo frame series and live 60fps preview!
 */
@Composable
fun SpriteCreatorDialog(
    deckSlug: String,
    deckTitle: String,
    chassisBmp: ImageBitmap?,
    layout: RemoteSkinLayout,
    primary: Color,
    secondary: Color,
    initialProfile: CustomSpriteProfile?,
    initialDeckConfig: CustomDeckLayoutConfig,
    onDismiss: () -> Unit,
    onSaved: (CustomSpriteProfile?, CustomDeckLayoutConfig) -> Unit,
    onResetDeck: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draftSprite by remember(deckSlug) {
        mutableStateOf(
            initialProfile ?: CustomSpriteProfile(
                deckSlug = deckSlug,
                title = "$deckTitle Sprite",
                elementSlot = "mascot"
            )
        )
    }
    var draftDeck by remember(deckSlug) { mutableStateOf(initialDeckConfig) }
    var selectedSlot by remember(deckSlug) { mutableStateOf(DeckElementSlot.MASCOT) }
    var selectedFrameId by remember(deckSlug) { mutableStateOf(draftSprite.frames.firstOrNull()?.id) }
    var activeTab by remember { mutableStateOf(SpriteEditorTab.PLAYER) }
    var previewBackdrop by remember { mutableStateOf(PreviewBackdrop.CHECKER) }
    var previewPlaying by remember { mutableStateOf(true) }
    var simulateBeat by remember { mutableStateOf(true) }
    var previewHappyTicks by remember { mutableIntStateOf(0) }
    var previewTapBurst by remember { mutableIntStateOf(0) }
    var previewPhase by remember { mutableFloatStateOf(0f) }
    var previewBass by remember { mutableFloatStateOf(0.18f) }
    var frameStatusText by remember { mutableStateOf("0 / 0") }
    var isImporting by remember { mutableStateOf(false) }
    var draggingSlot by remember { mutableStateOf<DeckElementSlot?>(null) }
    var buttonTestPressed by remember { mutableStateOf(false) }
    var pendingUploadTarget by remember { mutableStateOf("state1") }

    val thumbCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(draftSprite.frames) {
        draftSprite.frames.forEach { frame ->
            if (!thumbCache.containsKey(frame.id)) {
                val bmp = CustomSpriteStore.decodeProcessedFrame(frame.filePath, false, 0.18f, 0.08f, 160)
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

    // Multi-photo picker for Sprite Frames series
    val multiFramePicker = rememberLauncherForActivityResult(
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
                        defaultDurationMs = (1000 / draftSprite.fps.coerceIn(1, 24)).coerceIn(60, 800)
                    )?.let(imported::add)
                }
                if (imported.isNotEmpty()) {
                    val nextFrames = draftSprite.frames + imported
                    draftSprite = draftSprite.copy(frames = nextFrames)
                    if (selectedFrameId == null) selectedFrameId = imported.first().id
                }
                isImporting = false
            }
        }
    }

    // Single-photo picker for Button State 1 / State 2 or Logo upload
    val singleElementPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isImporting = true
            val targetSlot = selectedSlot
            val targetState = pendingUploadTarget
            scope.launch {
                val path = CustomSpriteStore.importSingleImageFromUri(
                    context = context,
                    deckSlug = deckSlug,
                    prefix = "${targetSlot.id}_$targetState",
                    uri = uri,
                    maxSide = 384
                )
                if (path != null) {
                    val cur = draftDeck.elements[targetSlot.id] ?: CustomElementOverride(slotId = targetSlot.id)
                    val updated = if (targetState == "state2") {
                        cur.copy(state2Path = path, buttonStyle = ButtonStylePreset.CUSTOM_IMAGE)
                    } else {
                        cur.copy(state1Path = path, buttonStyle = ButtonStylePreset.CUSTOM_IMAGE)
                    }
                    draftDeck = draftDeck.copy(elements = draftDeck.elements + (targetSlot.id to updated))
                }
                isImporting = false
            }
        }
    }

    fun updateSlotOverride(slot: DeckElementSlot, transform: (CustomElementOverride) -> CustomElementOverride) {
        val cur = draftDeck.elements[slot.id] ?: CustomElementOverride(slotId = slot.id)
        draftDeck = draftDeck.copy(elements = draftDeck.elements + (slot.id to transform(cur)))
    }

    val selectedIndex = draftSprite.frames.indexOfFirst { it.id == selectedFrameId }
    val selectedFrame = if (selectedIndex in draftSprite.frames.indices) draftSprite.frames[selectedIndex] else null
    val currentElem = draftDeck.elements[selectedSlot.id] ?: CustomElementOverride(slotId = selectedSlot.id)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE8070911))
            .systemBarsPadding()
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF121524))
                .border(1.5.dp, Brush.horizontalGradient(listOf(primary, secondary)), RoundedCornerShape(20.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "ULTRA-AMP DECK & SPRITE STUDIO",
                        color = primary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp
                    )
                    Text(
                        "$deckTitle · Tap to edit · Hold & drag to move",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF23273B))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // TOP STUDIO TABS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SpriteEditorTab.entries.forEach { tab ->
                    val accent = when (tab) {
                        SpriteEditorTab.PLAYER, SpriteEditorTab.BUTTONS, SpriteEditorTab.CUTOUT -> secondary
                        else -> primary
                    }
                    CreatorMiniChip(tab.label, activeTab == tab, accent) { activeTab = tab }
                }
            }

            // MAIN TAB BODY
            when (activeTab) {
                // =========================================================================
                // TAB 1: INTERACTIVE PLAYER STAGE (Tap to Edit + Touch-and-Hold Drag Move!)
                // =========================================================================
                SpriteEditorTab.PLAYER -> {
                    val activeRect = currentElem.customRect ?: CustomSpriteStore.defaultElementRect(layout, selectedSlot)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A0C14))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(6.dp)
                                .aspectRatio(0.60f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, primary.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        ) {
                            val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                            val density = LocalDensity.current

                            if (chassisBmp != null) {
                                Image(
                                    bitmap = chassisBmp,
                                    contentDescription = deckTitle,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(Modifier.fillMaxSize().background(Color(0xFF191D2E)))
                            }

                            // Interactive Element Overlays (Tap to select, Touch-and-Hold to drag & reposition!)
                            DeckElementSlot.entries.forEach { slot ->
                                val elemOv = draftDeck.elements[slot.id]
                                val rect = elemOv?.customRect ?: CustomSpriteStore.defaultElementRect(layout, slot)
                                val isSel = selectedSlot == slot
                                val isDrag = draggingSlot == slot
                                val latestRect by rememberUpdatedState(rect)

                                val pxX = (rect.x * stageW).roundToInt()
                                val pxY = (rect.y * stageH).roundToInt()
                                val dpW = with(density) { (rect.w * stageW).toDp() }
                                val dpH = with(density) { (rect.h * stageH).toDp() }

                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset(pxX, pxY) }
                                        .width(dpW)
                                        .height(dpH)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isDrag -> Color(0x55FFD54F)
                                                isSel -> primary.copy(alpha = 0.24f)
                                                else -> Color(0x28000000)
                                            }
                                        )
                                        .border(
                                            width = if (isDrag) 2.5.dp else if (isSel) 2.dp else 1.dp,
                                            color = when {
                                                isDrag -> Color(0xFFFFD54F)
                                                isSel -> Color.White
                                                else -> secondary.copy(alpha = 0.72f)
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { selectedSlot = slot }
                                        .pointerInput(slot.id, stageW, stageH) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    selectedSlot = slot
                                                    draggingSlot = slot
                                                },
                                                onDragEnd = { draggingSlot = null },
                                                onDragCancel = { draggingSlot = null },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val cur = latestRect
                                                    val nx = (cur.x + dragAmount.x / stageW).coerceIn(0f, (1f - cur.w).coerceAtLeast(0f))
                                                    val ny = (cur.y + dragAmount.y / stageH).coerceIn(0f, (1f - cur.h).coerceAtLeast(0f))
                                                    updateSlotOverride(slot) { it.copy(customRect = cur.copy(x = nx, y = ny)) }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Live mini-preview inside the draggable slot
                                    if (slot == DeckElementSlot.MASCOT && draftSprite.frames.any { it.enabled }) {
                                        CustomSpriteLiveOverlay(
                                            profile = draftSprite,
                                            primary = primary,
                                            secondary = secondary,
                                            isPlaying = previewPlaying,
                                            bassEnergy = previewBass,
                                            animPhase = previewPhase,
                                            happyTicks = previewHappyTicks,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else if (slot.isButton || elemOv?.state1Path != null) {
                                        InteractiveDeckButton(
                                            slot = slot,
                                            override = elemOv,
                                            primary = primary,
                                            secondary = secondary,
                                            isActive = false,
                                            isPlaying = false,
                                            bassEnergy = 0f,
                                            modifier = Modifier.fillMaxSize(),
                                            onClick = { selectedSlot = slot }
                                        )
                                    }

                                    // Slot label pill
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(1.5.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (isDrag) Color(0xEEFFD54F) else if (isSel) primary else Color(0xBB000000))
                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            if (isDrag) "MOVE" else slot.label,
                                            color = if (isDrag) Color.Black else Color.White,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 6.5.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                        }

                        // Status HUD overlay
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xC0000000))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                if (draggingSlot != null) {
                                    "DRAGGING ${draggingSlot!!.label} (${(activeRect.x * 100).toInt()}%, ${(activeRect.y * 100).toInt()}%)"
                                } else {
                                    "SELECTED: ${selectedSlot.label} · Hold & drag to move"
                                },
                                color = if (draggingSlot != null) Color(0xFFFFD54F) else Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Selected Element Quick Controls Strip
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1A1E30))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (selectedSlot == DeckElementSlot.MASCOT) {
                                CreatorMiniChip("🎞 EDIT SPRITE FRAMES", true, primary, Modifier.weight(1.3f)) {
                                    activeTab = SpriteEditorTab.FRAMES
                                }
                            } else {
                                CreatorMiniChip("🎛 EDIT STYLE & STATES", true, secondary, Modifier.weight(1.3f)) {
                                    activeTab = SpriteEditorTab.BUTTONS
                                }
                            }
                            CreatorMiniChip("↺ RESET POS", false, Color(0xFFFF8866), Modifier.weight(0.9f)) {
                                updateSlotOverride(selectedSlot) { it.copy(customRect = null) }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                EditorSliderRow(
                                    label = "WIDTH",
                                    valueLabel = "${(activeRect.w * 100).toInt()}%",
                                    value = activeRect.w,
                                    range = 0.08f..0.75f,
                                    accent = primary
                                ) { nw ->
                                    updateSlotOverride(selectedSlot) {
                                        it.copy(customRect = activeRect.copy(w = nw, x = activeRect.x.coerceAtMost(1f - nw)))
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                EditorSliderRow(
                                    label = "HEIGHT",
                                    valueLabel = "${(activeRect.h * 100).toInt()}%",
                                    value = activeRect.h,
                                    range = 0.05f..0.45f,
                                    accent = secondary
                                ) { nh ->
                                    updateSlotOverride(selectedSlot) {
                                        it.copy(customRect = activeRect.copy(h = nh, y = activeRect.y.coerceAtMost(1f - nh)))
                                    }
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // TAB 2: BUTTON & ELEMENT STYLE + STATE 1 <-> STATE 2 TOUCH REACTION EDITOR
                // =========================================================================
                SpriteEditorTab.BUTTONS -> {
                    // Element selector pills (Buttons + Logo)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        DeckElementSlot.entries.filter { it != DeckElementSlot.MASCOT }.forEach { slot ->
                            CreatorMiniChip(slot.label, selectedSlot == slot, primary) { selectedSlot = slot }
                        }
                    }

                    // Live Press-and-Hold Touch Test Pad
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B0E17))
                            .border(1.dp, if (buttonTestPressed) secondary else Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        InteractiveDeckButton(
                            slot = if (selectedSlot == DeckElementSlot.MASCOT) DeckElementSlot.PLAY_BTN else selectedSlot,
                            override = currentElem,
                            primary = primary,
                            secondary = secondary,
                            isActive = false,
                            isPlaying = false,
                            bassEnergy = previewBass,
                            modifier = Modifier.size(84.dp),
                            onPressChanged = { buttonTestPressed = it },
                            onClick = {}
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (buttonTestPressed) secondary.copy(alpha = 0.9f) else Color(0xAA000000))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                if (buttonTestPressed) "STATE 2: PRESSED!" else "STATE 1: NORMAL · Press & hold to test",
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Scrollable Button Style + State 1 / State 2 Upload Controls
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
                        Text("BUTTON STYLE PRESETS", color = Color.White.copy(alpha = 0.72f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            ButtonStylePreset.entries.forEach { preset ->
                                CreatorMiniChip(preset.label, currentElem.buttonStyle == preset, secondary) {
                                    updateSlotOverride(selectedSlot) { it.copy(buttonStyle = preset) }
                                }
                            }
                        }

                        Text("TOUCH REACTION IMAGES (STATE 1 → STATE 2 WHILE PRESSED)", color = Color.White.copy(alpha = 0.72f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // State 1 Upload Card
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF23283D))
                                    .border(1.dp, primary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        pendingUploadTarget = "state1"
                                        singleElementPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("STATE 1 (NORMAL)", color = primary, fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    if (currentElem.state1Path != null) "✓ UPLOADED (TAP SWAP)" else "+ UPLOAD IMAGE",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            // State 2 Upload Card
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF23283D))
                                    .border(1.dp, secondary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        pendingUploadTarget = "state2"
                                        singleElementPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("STATE 2 (PRESSED)", color = secondary, fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    if (currentElem.state2Path != null) "✓ UPLOADED (TAP SWAP)" else "+ UPLOAD IMAGE",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (currentElem.state1Path != null || currentElem.state2Path != null) {
                            CreatorMiniChip("🗑 CLEAR UPLOADED IMAGES", false, Color(0xFFFF5C7C), Modifier.fillMaxWidth()) {
                                updateSlotOverride(selectedSlot) {
                                    it.copy(state1Path = null, state2Path = null, buttonStyle = ButtonStylePreset.ORIGINAL)
                                }
                            }
                        }

                        EditorToggleRow("Auto Cutout (Uploaded Images)", currentElem.bgRemoveEnabled, secondary) { v ->
                            updateSlotOverride(selectedSlot) { it.copy(bgRemoveEnabled = v) }
                        }
                        EditorToggleRow("Neon Glow Halo on Press", currentElem.pressGlow, primary) { v ->
                            updateSlotOverride(selectedSlot) { it.copy(pressGlow = v) }
                        }
                        EditorSliderRow(
                            label = "PRESS SQUASH / POP",
                            valueLabel = "${"%.2f".format(currentElem.pressScale)}x",
                            value = currentElem.pressScale,
                            range = 0.75f..1.15f,
                            accent = secondary
                        ) { v -> updateSlotOverride(selectedSlot) { it.copy(pressScale = v) } }
                        EditorSliderRow(
                            label = "BUTTON SCALE",
                            valueLabel = "${"%.2f".format(currentElem.scale)}x",
                            value = currentElem.scale,
                            range = 0.5f..1.8f,
                            accent = primary
                        ) { v -> updateSlotOverride(selectedSlot) { it.copy(scale = v) } }
                        EditorSliderRow(
                            label = "ROTATION",
                            valueLabel = "${currentElem.rotationDeg.toInt()}°",
                            value = currentElem.rotationDeg,
                            range = -45f..45f,
                            accent = primary
                        ) { v -> updateSlotOverride(selectedSlot) { it.copy(rotationDeg = v) } }
                    }
                }

                // =========================================================================
                // TABS 3-6: SPRITE CREATOR (Live 60fps Preview + Frame Assembler + Editors)
                // =========================================================================
                else -> {
                    // LIVE 60FPS SPRITE PREVIEW WINDOW
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(166.dp)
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
                                            drawRect(
                                                color = if ((r + c) % 2 == 0) Color(0xFF2A2E40) else Color(0xFF1B1E2B),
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

                        if (draftSprite.frames.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .clickable {
                                        multiFramePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(primary.copy(alpha = 0.25f))
                                        .border(1.5.dp, primary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Light)
                                }
                                Text(
                                    if (isImporting) "Importing frames..." else "Tap to upload your 1st sprite frame or series",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            CustomSpriteLiveOverlay(
                                profile = draftSprite,
                                primary = primary,
                                secondary = secondary,
                                isPlaying = previewPlaying,
                                bassEnergy = previewBass,
                                animPhase = previewPhase,
                                happyTicks = previewHappyTicks,
                                modifier = Modifier
                                    .size(144.dp)
                                    .align(Alignment.Center),
                                onTap = { previewTapBurst += 1 },
                                onFrameInfoChanged = { idx, total, tag ->
                                    frameStatusText = "F $idx/$total • ${tag.label}"
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xB0000000))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "${draftSprite.playMode.label} · $frameStatusText · ${draftSprite.fps}FPS",
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            PreviewBackdrop.entries.forEach { bg ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (previewBackdrop == bg) primary.copy(alpha = 0.9f) else Color(0x99000000))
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CreatorMiniChip(if (previewPlaying) "⏸ PAUSE" else "▶ PLAY", previewPlaying, primary, Modifier.weight(1f)) {
                            previewPlaying = !previewPlaying
                        }
                        CreatorMiniChip(if (simulateBeat) "💓 BEAT ON" else "💓 BEAT OFF", simulateBeat, secondary, Modifier.weight(1f)) {
                            simulateBeat = !simulateBeat
                        }
                        CreatorMiniChip("✨ TOUCH TEST", previewHappyTicks > 0, primary, Modifier.weight(1f)) {
                            previewTapBurst += 1
                        }
                    }

                    // FRAME ASSEMBLER STRIP WITH "+" MULTI-PHOTO UPLOAD
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        draftSprite.frames.forEachIndexed { idx, frame ->
                            val isSel = frame.id == selectedFrameId
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (frame.enabled) Color(0xFF20253A) else Color(0xFF171822))
                                    .border(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) primary else Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedFrameId = frame.id }
                            ) {
                                thumbCache[frame.id]?.let { thumb ->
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
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(primary.copy(alpha = 0.16f))
                                .border(1.5.dp, primary, RoundedCornerShape(10.dp))
                                .clickable {
                                    multiFramePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (isImporting) "…" else "+", color = primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("ADD", color = Color.White, fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // SCROLLABLE SPRITE EDITOR PANEL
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
                                        "Tap + ADD above to upload 1 or multiple character images to assemble your animated sprite series.",
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 10.5.sp
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        CreatorMiniChip("◀", false, primary, Modifier.weight(1f)) {
                                            if (selectedIndex > 0) {
                                                val list = draftSprite.frames.toMutableList()
                                                val tmp = list[selectedIndex - 1]
                                                list[selectedIndex - 1] = list[selectedIndex]
                                                list[selectedIndex] = tmp
                                                draftSprite = draftSprite.copy(frames = list)
                                            }
                                        }
                                        CreatorMiniChip("▶", false, primary, Modifier.weight(1f)) {
                                            if (selectedIndex in 0 until draftSprite.frames.lastIndex) {
                                                val list = draftSprite.frames.toMutableList()
                                                val tmp = list[selectedIndex + 1]
                                                list[selectedIndex + 1] = list[selectedIndex]
                                                list[selectedIndex] = tmp
                                                draftSprite = draftSprite.copy(frames = list)
                                            }
                                        }
                                        CreatorMiniChip("⧉ DUP", false, secondary, Modifier.weight(1.2f)) {
                                            val copy = selectedFrame.copy(id = UUID.randomUUID().toString().take(8))
                                            val list = draftSprite.frames.toMutableList()
                                            list.add(selectedIndex + 1, copy)
                                            draftSprite = draftSprite.copy(frames = list)
                                            selectedFrameId = copy.id
                                        }
                                        CreatorMiniChip(if (selectedFrame.enabled) "ON" else "OFF", selectedFrame.enabled, primary, Modifier.weight(1f)) {
                                            val list = draftSprite.frames.map { if (it.id == selectedFrame.id) it.copy(enabled = !it.enabled) else it }
                                            draftSprite = draftSprite.copy(frames = list)
                                        }
                                        CreatorMiniChip("🗑", false, Color(0xFFFF5C7C), Modifier.weight(1f)) {
                                            val list = draftSprite.frames.filterNot { it.id == selectedFrame.id }
                                            draftSprite = draftSprite.copy(frames = list)
                                            selectedFrameId = list.firstOrNull()?.id
                                        }
                                    }

                                    Text("STATE TAG (TAP triggers on touch!)", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        SpriteStateTag.entries.forEach { tag ->
                                            CreatorMiniChip(tag.label, selectedFrame.stateTag == tag, secondary) {
                                                val list = draftSprite.frames.map { if (it.id == selectedFrame.id) it.copy(stateTag = tag) else it }
                                                draftSprite = draftSprite.copy(frames = list)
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
                                        val list = draftSprite.frames.map { if (it.id == selectedFrame.id) it.copy(durationMs = v.toInt()) else it }
                                        draftSprite = draftSprite.copy(frames = list)
                                    }
                                }
                            }

                            SpriteEditorTab.CUTOUT -> {
                                EditorToggleRow("Auto Cutout (Corner Flood-Fill)", draftSprite.bgRemoveEnabled, secondary) {
                                    draftSprite = draftSprite.copy(bgRemoveEnabled = it)
                                }
                                Text(
                                    "Removes solid backgrounds offline on-device. Native transparent PNG/WebP files are preserved.",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 9.5.sp
                                )
                                EditorSliderRow("COLOR TOLERANCE", "${(draftSprite.bgTolerance * 100).toInt()}%", draftSprite.bgTolerance, 0.04f..0.55f, secondary) {
                                    draftSprite = draftSprite.copy(bgTolerance = it)
                                }
                                EditorSliderRow("EDGE FEATHER", "${(draftSprite.bgFeather * 100).toInt()}%", draftSprite.bgFeather, 0f..0.25f, primary) {
                                    draftSprite = draftSprite.copy(bgFeather = it)
                                }
                            }

                            SpriteEditorTab.MOTION -> {
                                Text("PLAYBACK MODE", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    SpritePlayMode.entries.forEach { mode ->
                                        CreatorMiniChip(mode.label, draftSprite.playMode == mode, primary, Modifier.weight(1f)) {
                                            draftSprite = draftSprite.copy(playMode = mode)
                                        }
                                    }
                                }
                                EditorSliderRow("TARGET FPS", "${draftSprite.fps} fps", draftSprite.fps.toFloat(), 2f..24f, secondary) {
                                    draftSprite = draftSprite.copy(fps = it.toInt())
                                }
                                EditorToggleRow("Bass Bounce & Squash", draftSprite.bassBounce, primary) { draftSprite = draftSprite.copy(bassBounce = it) }
                                EditorToggleRow("Idle Breathing Drift", draftSprite.idleBreath, primary) { draftSprite = draftSprite.copy(idleBreath = it) }
                                EditorToggleRow("Rhythmic Beat Tilt", draftSprite.beatTilt, secondary) { draftSprite = draftSprite.copy(beatTilt = it) }
                                EditorToggleRow("Touch Squash, Jump & Hearts", draftSprite.tapJump, primary) { draftSprite = draftSprite.copy(tapJump = it) }
                                EditorToggleRow("Beat Sparkle Halo", draftSprite.sparkleHalo, secondary) { draftSprite = draftSprite.copy(sparkleHalo = it) }
                            }

                            SpriteEditorTab.TRANSFORM -> {
                                EditorSliderRow("SCALE", "${"%.2f".format(draftSprite.scale)}x", draftSprite.scale, 0.4f..2.2f, primary) { draftSprite = draftSprite.copy(scale = it) }
                                EditorSliderRow("OFFSET X", "${(draftSprite.offsetX * 100).toInt()}%", draftSprite.offsetX, -0.5f..0.5f, secondary) { draftSprite = draftSprite.copy(offsetX = it) }
                                EditorSliderRow("OFFSET Y", "${(draftSprite.offsetY * 100).toInt()}%", draftSprite.offsetY, -0.5f..0.5f, secondary) { draftSprite = draftSprite.copy(offsetY = it) }
                                EditorSliderRow("ROTATION", "${draftSprite.rotationDeg.toInt()}°", draftSprite.rotationDeg, -45f..45f, primary) { draftSprite = draftSprite.copy(rotationDeg = it) }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CreatorMiniChip("FLIP H", draftSprite.flipH, primary, Modifier.weight(1f)) { draftSprite = draftSprite.copy(flipH = !draftSprite.flipH) }
                                    CreatorMiniChip("FLIP V", draftSprite.flipV, secondary, Modifier.weight(1f)) { draftSprite = draftSprite.copy(flipV = !draftSprite.flipV) }
                                    CreatorMiniChip("RESET", false, Color(0xFFFF8866), Modifier.weight(1f)) {
                                        draftSprite = draftSprite.copy(scale = 1f, offsetX = 0f, offsetY = 0f, rotationDeg = 0f, flipH = false, flipV = false)
                                    }
                                }
                            }

                            else -> {}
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
                CreatorMiniChip("RESET ALL", false, Color(0xFFFF5C7C)) {
                    CustomSpriteStore.deleteProfile(context, deckSlug, "mascot")
                    CustomSpriteStore.deleteDeckConfig(context, deckSlug)
                    onResetDeck()
                }
                Spacer(Modifier.weight(1f))
                CreatorMiniChip("CANCEL", false, Color(0xFF7B829D)) { onDismiss() }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(primary)
                        .clickable {
                            val savedSprite = if (draftSprite.frames.isNotEmpty()) {
                                CustomSpriteStore.saveProfile(context, draftSprite)
                                draftSprite
                            } else {
                                null
                            }
                            CustomSpriteStore.saveDeckConfig(context, draftDeck)
                            onSaved(savedSprite, draftDeck)
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(
                        "SAVE DECK",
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
            Text(label, color = Color.White.copy(alpha = 0.78f), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            Text(valueLabel, color = accent, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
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
            modifier = Modifier.height(24.dp)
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
        Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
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
