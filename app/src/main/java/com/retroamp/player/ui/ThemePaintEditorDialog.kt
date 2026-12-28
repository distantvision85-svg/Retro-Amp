package com.retroamp.player.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.retroamp.player.data.CustomPaintThemeConfig
import com.retroamp.player.data.CustomPaintThemeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val MAX_UNDO_STEPS = 8

private enum class PaintTool(val label: String, val icon: String) {
    PENCIL("PENCIL", "✎"),
    BRUSH("BRUSH", "🖌"),
    SPRAY("SPRAY", "💨"),
    ERASER("ERASE", "⌫"),
    FILL("FILL", "▣"),
    PICK("PICK", "💧"),
    STICKER("STKR", "★"),
    TEXT("TEXT", "T")
}

private val QUICK_SWATCHES = listOf(
    Color(0xFF00FF41), Color(0xFF00E5FF), Color(0xFF3A86FF), Color(0xFF8338EC),
    Color(0xFFFF006E), Color(0xFFFF595E), Color(0xFFFF9F1C), Color(0xFFFFD60A),
    Color(0xFFFFFFFF), Color(0xFFC0C8DC), Color(0xFF5A627A), Color(0xFF232533),
    Color(0xFF000000), Color(0xFFFF99C8), Color(0xFFA9DEF9), Color(0xFFB8F2E6)
)

private val STICKER_SET = listOf(
    "★", "♥", "🎀", "⚡", "🔥", "♪", "♫", "✨", "🌙", "☀",
    "💎", "🎧", "🎵", "🐾", "🦋", "🌸", "👑", "🎮", "😎", "🌈"
)

private data class PaletteSlot(
    val key: String,
    val label: String,
    val get: (CustomPaintThemeConfig) -> Long,
    val set: (CustomPaintThemeConfig, Long) -> CustomPaintThemeConfig
)

private val PALETTE_SLOTS = listOf(
    PaletteSlot("bgOuter", "OUTER BG", { it.bgOuterHex }, { c, v -> c.copy(bgOuterHex = v) }),
    PaletteSlot("chassisDark", "CHASSIS DARK", { it.chassisDarkHex }, { c, v -> c.copy(chassisDarkHex = v) }),
    PaletteSlot("chassisMid", "CHASSIS MID", { it.chassisMidHex }, { c, v -> c.copy(chassisMidHex = v) }),
    PaletteSlot("buttonFace", "BUTTON FACE", { it.buttonFaceHex }, { c, v -> c.copy(buttonFaceHex = v) }),
    PaletteSlot("titleBar", "TITLE BAR", { it.titleBarActiveHex }, { c, v -> c.copy(titleBarActiveHex = v) }),
    PaletteSlot("titleGold", "TITLE ACCENT", { it.titleBarGoldHex }, { c, v -> c.copy(titleBarGoldHex = v) }),
    PaletteSlot("lcdBg", "LCD SCREEN", { it.lcdBlackHex }, { c, v -> c.copy(lcdBlackHex = v) }),
    PaletteSlot("accent", "LED / ACCENT", { it.neonGreenHex }, { c, v -> c.copy(neonGreenHex = v) }),
    PaletteSlot("playlistTxt", "QUEUE TEXT", { it.playlistTextHex }, { c, v -> c.copy(playlistTextHex = v) }),
    PaletteSlot("activeBg", "ACTIVE ROW", { it.playlistActiveBgHex }, { c, v -> c.copy(playlistActiveBgHex = v) })
)

private data class ZoneGuideSpec(
    val label: String,
    val topFrac: Float,
    val heightFrac: Float
)

private val ZONE_GUIDES = listOf(
    ZoneGuideSpec("TITLE BAR", 0.08f, 0.12f),
    ZoneGuideSpec("LCD / VISUALIZER", 0.22f, 0.25f),
    ZoneGuideSpec("TRANSPORT", 0.50f, 0.10f),
    ZoneGuideSpec("10-BAND EQ", 0.62f, 0.14f),
    ZoneGuideSpec("PLAYLIST", 0.78f, 0.18f)
)

@Composable
fun ThemePaintEditorDialog(
    onApplyCustomTheme: (CustomPaintThemeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = PAINT, 1 = COLORS
    var activeSlotIdx by remember { mutableIntStateOf(CustomPaintThemeStore.activeSlotIndex) }
    var slotHasArt by remember { mutableStateOf(List(CustomPaintThemeStore.MAX_SLOTS) { false }) }
    var config by remember { mutableStateOf(CustomPaintThemeStore.cachedConfig) }
    var isSaving by remember { mutableStateOf(false) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    // Canvas bitmap state (720 x 1280 ARGB_8888, lightweight & crisp on phones)
    val canvasW = 720
    val canvasH = 1280
    val workBitmap = remember {
        Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
    }
    val workCanvas = remember(workBitmap) { AndroidCanvas(workBitmap) }
    val strokePaint = remember { Paint() }
    val eraserPaint = remember {
        Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            alpha = 255
        }
    }
    val sprayPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    }
    val stampPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    }
    val guideLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(145, 255, 255, 255)
            textSize = 20f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
        }
    }
    val strokePath = remember { Path() }

    val undoStack = remember { mutableStateListOf<Bitmap>() }
    val redoStack = remember { mutableStateListOf<Bitmap>() }
    var drawTick by remember { mutableIntStateOf(0) }

    // Paint tool state
    var tool by remember { mutableStateOf(PaintTool.BRUSH) }
    var brushColor by remember { mutableStateOf(Color(0xFFFF006E)) }
    var showBrushHsvPicker by remember { mutableStateOf(false) }
    var brushHue by remember { mutableFloatStateOf(334f) }
    var brushSat by remember { mutableFloatStateOf(1f) }
    var brushVal by remember { mutableFloatStateOf(1f) }
    var brushSize by remember { mutableFloatStateOf(22f) }
    var brushAlpha by remember { mutableFloatStateOf(1f) }
    var selectedSticker by remember { mutableStateOf(STICKER_SET.first()) }
    var customText by remember { mutableStateOf("ULTRA-AMP") }
    var showZoneGuides by remember { mutableStateOf(true) }

    // Color picker slot for COLORS tab (synced dynamically from config)
    var selectedSlotIdx by remember { mutableIntStateOf(1) }
    var customHue by remember { mutableFloatStateOf(210f) }
    var customSat by remember { mutableFloatStateOf(0.75f) }
    var customVal by remember { mutableFloatStateOf(0.85f) }

    fun syncPaletteSlidersFromConfig(cfg: CustomPaintThemeConfig, slotIdx: Int) {
        val safeIdx = slotIdx.coerceIn(0, PALETTE_SLOTS.lastIndex)
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(PALETTE_SLOTS[safeIdx].get(cfg).toInt(), hsv)
        customHue = hsv[0]
        customSat = hsv[1]
        customVal = hsv[2]
    }

    fun syncBrushSlidersFromColor(c: Color) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        brushHue = hsv[0]
        brushSat = hsv[1]
        brushVal = hsv[2]
    }

    fun clearHistoryStacks() {
        undoStack.forEach { if (!it.isRecycled) it.recycle() }
        undoStack.clear()
        redoStack.forEach { if (!it.isRecycled) it.recycle() }
        redoStack.clear()
    }

    suspend fun loadSlotIntoEditor(slot: Int) {
        val (loadedCfg, loadedBmp, artFlags) = withContext(Dispatchers.IO) {
            val cfg = CustomPaintThemeStore.loadConfig(context, slot)
            val raw = CustomPaintThemeStore.loadPaintBitmap(context, slot)
            val normalized = when {
                raw == null -> null
                raw.width == canvasW && raw.height == canvasH -> raw
                else -> {
                    val scaled = Bitmap.createScaledBitmap(raw, canvasW, canvasH, true)
                    if (scaled !== raw) raw.recycle()
                    scaled
                }
            }
            val flags = List(CustomPaintThemeStore.MAX_SLOTS) { idx ->
                CustomPaintThemeStore.hasSlotArt(context, idx)
            }
            Triple(cfg, normalized, flags)
        }
        clearHistoryStacks()
        config = loadedCfg
        slotHasArt = artFlags
        syncPaletteSlidersFromConfig(loadedCfg, selectedSlotIdx)
        if (!workBitmap.isRecycled) {
            workCanvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            if (loadedBmp != null) {
                workCanvas.drawBitmap(loadedBmp, 0f, 0f, null)
            }
            drawTick += 1
        }
        if (loadedBmp != null && !loadedBmp.isRecycled) {
            loadedBmp.recycle()
        }
        hasUnsavedChanges = false
        showDiscardConfirm = false
    }

    LaunchedEffect(Unit) {
        val initialSlot = withContext(Dispatchers.IO) { CustomPaintThemeStore.getActiveSlot(context) }
        activeSlotIdx = initialSlot
        loadSlotIntoEditor(initialSlot)
    }

    DisposableEffect(Unit) {
        onDispose {
            clearHistoryStacks()
            if (!workBitmap.isRecycled) workBitmap.recycle()
        }
    }

    fun pushUndoSnapshot() {
        if (workBitmap.isRecycled) return
        val snap = workBitmap.copy(Bitmap.Config.ARGB_8888, false)
        undoStack.add(snap)
        while (undoStack.size > MAX_UNDO_STEPS) {
            undoStack.removeAt(0).recycle()
        }
        redoStack.forEach { if (!it.isRecycled) it.recycle() }
        redoStack.clear()
    }

    fun applyBitmapCopy(src: Bitmap) {
        if (workBitmap.isRecycled || src.isRecycled) return
        workCanvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        workCanvas.drawBitmap(src, 0f, 0f, null)
        drawTick += 1
    }

    fun configureStrokePaint(isPencil: Boolean) {
        val alphaInt = (brushAlpha.coerceIn(0.15f, 1f) * 255f).roundToInt()
        strokePaint.apply {
            isAntiAlias = !isPencil
            color = brushColor.toArgb()
            alpha = alphaInt
            strokeCap = if (isPencil) Paint.Cap.SQUARE else Paint.Cap.ROUND
            strokeJoin = if (isPencil) Paint.Join.MITER else Paint.Join.ROUND
            strokeWidth = brushSize
            style = Paint.Style.STROKE
        }
    }

    fun configureEraserPaint() {
        eraserPaint.apply {
            isAntiAlias = true
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = brushSize
            style = Paint.Style.STROKE
        }
    }

    fun sprayAlongSegment(p0: Offset, p1: Offset) {
        val alphaInt = (brushAlpha.coerceIn(0.15f, 1f) * 255f).roundToInt()
        sprayPaint.color = brushColor.toArgb()
        sprayPaint.alpha = alphaInt
        val radius = brushSize * 1.35f
        val dist = hypot(p1.x - p0.x, p1.y - p0.y)
        val stepLen = max(6f, brushSize * 0.45f)
        val steps = max(1, (dist / stepLen).roundToInt()).coerceAtMost(24)
        val dotsPerStep = (brushSize * 0.65f).roundToInt().coerceIn(6, 26)
        for (s in 0..steps) {
            val t = if (steps == 0) 1f else s.toFloat() / steps.toFloat()
            val cx = p0.x + (p1.x - p0.x) * t
            val cy = p0.y + (p1.y - p0.y) * t
            repeat(dotsPerStep) {
                val angle = Random.nextFloat() * 2f * PI.toFloat()
                val r = sqrt(Random.nextFloat()) * radius
                val px = cx + cos(angle) * r
                val py = cy + sin(angle) * r
                val dotR = Random.nextFloat() * 2.0f + 0.9f
                workCanvas.drawCircle(px, py, dotR, sprayPaint)
            }
        }
    }

    fun applySingleTapTool(pt: Offset) {
        if (workBitmap.isRecycled) return
        val alphaInt = (brushAlpha.coerceIn(0.15f, 1f) * 255f).roundToInt()
        when (tool) {
            PaintTool.PICK -> {
                val px = pt.x.roundToInt().coerceIn(0, canvasW - 1)
                val py = pt.y.roundToInt().coerceIn(0, canvasH - 1)
                val sampled = workBitmap.getPixel(px, py)
                val picked = if (((sampled ushr 24) and 0xFF) < 16) {
                    Color(config.chassisDarkHex)
                } else {
                    Color(sampled)
                }
                brushColor = picked
                syncBrushSlidersFromColor(picked)
            }
            PaintTool.FILL -> {
                val sx = pt.x.roundToInt().coerceIn(0, canvasW - 1)
                val sy = pt.y.roundToInt().coerceIn(0, canvasH - 1)
                val argb = (alphaInt shl 24) or (brushColor.toArgb() and 0x00FFFFFF)
                val pixels = IntArray(canvasW * canvasH)
                workBitmap.getPixels(pixels, 0, canvasW, 0, 0, canvasW, canvasH)
                if (CustomPaintThemeStore.floodFillPixels(pixels, canvasW, canvasH, sx, sy, argb)) {
                    workBitmap.setPixels(pixels, 0, canvasW, 0, 0, canvasW, canvasH)
                    hasUnsavedChanges = true
                    drawTick += 1
                }
            }
            PaintTool.STICKER -> {
                stampPaint.apply {
                    textSize = (brushSize * 3.6f).coerceIn(36f, 220f)
                    isFakeBoldText = false
                    color = brushColor.toArgb()
                    alpha = alphaInt
                }
                val fm = stampPaint.fontMetrics
                val baseline = pt.y - (fm.ascent + fm.descent) / 2f
                workCanvas.drawText(selectedSticker, pt.x, baseline, stampPaint)
                hasUnsavedChanges = true
                drawTick += 1
            }
            PaintTool.TEXT -> {
                if (customText.isNotBlank()) {
                    stampPaint.apply {
                        textSize = (brushSize * 2.4f).coerceIn(26f, 140f)
                        isFakeBoldText = true
                        color = brushColor.toArgb()
                        alpha = alphaInt
                    }
                    val fm = stampPaint.fontMetrics
                    val baseline = pt.y - (fm.ascent + fm.descent) / 2f
                    workCanvas.drawText(customText.trim(), pt.x, baseline, stampPaint)
                    hasUnsavedChanges = true
                    drawTick += 1
                }
            }
            else -> Unit
        }
    }

    fun requestClose() {
        if (hasUnsavedChanges && !isSaving) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF10131C))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // HEADER BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1C2233), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF3A4666), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ULTRA-AMP PAINT STUDIO",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UltraAmpButton(
                        label = "CANCEL",
                        active = false,
                        onClick = { requestClose() },
                        fontSize = 8.5.sp
                    )
                    UltraAmpButton(
                        label = if (isSaving) "SAVING..." else "SAVE & APPLY",
                        active = true,
                        onClick = {
                            if (!isSaving && !workBitmap.isRecycled) {
                                isSaving = true
                                val updated = config.withDerivedAccents().copy(enabled = true)
                                val snapshot = workBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                val targetSlot = activeSlotIdx
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        try {
                                            CustomPaintThemeStore.saveThemeAndBitmap(
                                                context = context,
                                                config = updated,
                                                bitmap = snapshot,
                                                slot = targetSlot
                                            )
                                        } finally {
                                            if (!snapshot.isRecycled) snapshot.recycle()
                                        }
                                    }
                                    hasUnsavedChanges = false
                                    onApplyCustomTheme(updated)
                                    onDismiss()
                                }
                            }
                        },
                        fontSize = 8.5.sp
                    )
                }
            }

            // UNSAVED DISCARD CONFIRMATION BANNER
            if (showDiscardConfirm) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF3B1A22), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFFFF595E), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DISCARD UNSAVED EDITS?",
                        color = Color(0xFFFFD6D6),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UltraAmpButton(
                            label = "KEEP EDITING",
                            active = true,
                            onClick = { showDiscardConfirm = false },
                            fontSize = 7.5.sp
                        )
                        UltraAmpButton(
                            label = "DISCARD",
                            active = false,
                            onClick = onDismiss,
                            fontSize = 7.5.sp
                        )
                    }
                }
            }

            // 4-SLOT LOCAL THEME SWITCHER + TAB SWITCHER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (slot in 0 until CustomPaintThemeStore.MAX_SLOTS) {
                    val hasArt = slotHasArt.getOrElse(slot) { false }
                    val marker = if (hasArt) "● " else ""
                    UltraAmpButton(
                        label = "${marker}SLOT ${slot + 1}",
                        active = activeSlotIdx == slot,
                        onClick = {
                            if (activeSlotIdx != slot && !isSaving) {
                                activeSlotIdx = slot
                                scope.launch { loadSlotIntoEditor(slot) }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        fontSize = 7.5.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UltraAmpButton(
                    label = "PAINT EDITOR",
                    active = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
                UltraAmpButton(
                    label = "PALETTE COLORS",
                    active = activeTab == 1,
                    onClick = {
                        activeTab = 1
                        syncPaletteSlidersFromConfig(config, selectedSlotIdx)
                    },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
            }

            if (activeTab == 0) {
                // TOOL ROW
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaintTool.entries.forEach { t ->
                        UltraAmpButton(
                            label = "${t.icon} ${t.label}",
                            active = tool == t,
                            onClick = { tool = t },
                            fontSize = 7.5.sp
                        )
                    }
                    UltraAmpButton(
                        label = if (undoStack.isNotEmpty()) "UNDO (${undoStack.size})" else "UNDO",
                        active = undoStack.isNotEmpty(),
                        onClick = {
                            if (undoStack.isNotEmpty() && !workBitmap.isRecycled) {
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                redoStack.add(workBitmap.copy(Bitmap.Config.ARGB_8888, false))
                                while (redoStack.size > MAX_UNDO_STEPS) {
                                    redoStack.removeAt(0).recycle()
                                }
                                applyBitmapCopy(prev)
                                prev.recycle()
                                hasUnsavedChanges = true
                            }
                        },
                        fontSize = 7.5.sp
                    )
                    UltraAmpButton(
                        label = if (redoStack.isNotEmpty()) "REDO (${redoStack.size})" else "REDO",
                        active = redoStack.isNotEmpty(),
                        onClick = {
                            if (redoStack.isNotEmpty() && !workBitmap.isRecycled) {
                                val next = redoStack.removeAt(redoStack.lastIndex)
                                undoStack.add(workBitmap.copy(Bitmap.Config.ARGB_8888, false))
                                while (undoStack.size > MAX_UNDO_STEPS) {
                                    undoStack.removeAt(0).recycle()
                                }
                                applyBitmapCopy(next)
                                next.recycle()
                                hasUnsavedChanges = true
                            }
                        },
                        fontSize = 7.5.sp
                    )
                    UltraAmpButton(
                        label = "CLEAR",
                        active = false,
                        onClick = {
                            if (!workBitmap.isRecycled) {
                                pushUndoSnapshot()
                                workCanvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                                hasUnsavedChanges = true
                                drawTick += 1
                            }
                        },
                        fontSize = 7.5.sp
                    )
                }

                // INTERACTIVE PAINT CANVAS (matches phone 9:16 proportion)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val imgSnap = remember(drawTick) { workBitmap.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .aspectRatio(canvasW.toFloat() / canvasH.toFloat())
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(config.chassisDarkHex))
                            .border(2.dp, Color(config.neonGreenHex).copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .pointerInput(tool, brushColor, brushSize, brushAlpha, selectedSticker, customText) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val sx = canvasW.toFloat() / size.width.coerceAtLeast(1)
                                    val sy = canvasH.toFloat() / size.height.coerceAtLeast(1)
                                    val startPt = Offset(down.position.x * sx, down.position.y * sy)
                                    down.consume()

                                    if (tool == PaintTool.PICK) {
                                        applySingleTapTool(startPt)
                                        return@awaitEachGesture
                                    }

                                    pushUndoSnapshot()

                                    if (tool == PaintTool.FILL || tool == PaintTool.STICKER || tool == PaintTool.TEXT) {
                                        applySingleTapTool(startPt)
                                        return@awaitEachGesture
                                    }

                                    var prev = startPt
                                    var lastMid = startPt
                                    if (tool == PaintTool.SPRAY) {
                                        sprayAlongSegment(startPt, startPt)
                                    } else {
                                        val p = if (tool == PaintTool.ERASER) {
                                            configureEraserPaint()
                                            eraserPaint
                                        } else {
                                            configureStrokePaint(isPencil = tool == PaintTool.PENCIL)
                                            strokePaint
                                        }
                                        p.style = Paint.Style.FILL
                                        workCanvas.drawCircle(startPt.x, startPt.y, brushSize / 2f, p)
                                        p.style = Paint.Style.STROKE
                                    }
                                    hasUnsavedChanges = true
                                    drawTick += 1

                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        val cur = Offset(change.position.x * sx, change.position.y * sy)
                                        if (tool == PaintTool.SPRAY) {
                                            sprayAlongSegment(prev, cur)
                                        } else {
                                            val mid = Offset((prev.x + cur.x) * 0.5f, (prev.y + cur.y) * 0.5f)
                                            val p = if (tool == PaintTool.ERASER) {
                                                configureEraserPaint()
                                                eraserPaint
                                            } else {
                                                configureStrokePaint(isPencil = tool == PaintTool.PENCIL)
                                                strokePaint
                                            }
                                            strokePath.reset()
                                            strokePath.moveTo(lastMid.x, lastMid.y)
                                            strokePath.quadTo(prev.x, prev.y, mid.x, mid.y)
                                            workCanvas.drawPath(strokePath, p)
                                            lastMid = mid
                                        }
                                        prev = cur
                                        drawTick += 1
                                        change.consume()
                                    }
                                }
                            }
                    ) {
                        Image(
                            bitmap = imgSnap,
                            contentDescription = "Hand-painted skin canvas",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (showZoneGuides) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val gCol = Color.White.copy(alpha = 0.28f)
                                val sw = 2f
                                val x = size.width * 0.06f
                                val w = size.width * 0.88f
                                ZONE_GUIDES.forEach { z ->
                                    val y = size.height * z.topFrac
                                    val h = size.height * z.heightFrac
                                    drawRect(gCol, Offset(x, y), Size(w, h), style = Stroke(sw))
                                    drawContext.canvas.nativeCanvas.drawText(
                                        z.label,
                                        x + 10f,
                                        y + 24f,
                                        guideLabelPaint
                                    )
                                }
                            }
                        }
                    }
                }

                // STICKER / TEXT STRIP (contextual)
                if (tool == PaintTool.STICKER) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        STICKER_SET.forEach { st ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selectedSticker == st) Color(0xFF334A7A) else Color(0xFF1E2436))
                                    .border(1.dp, if (selectedSticker == st) UltraAmpColors.NeonGreen else Color(0xFF3C4560), RoundedCornerShape(6.dp))
                                    .clickable { selectedSticker = st },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(st, fontSize = 16.sp)
                            }
                        }
                    }
                } else if (tool == PaintTool.TEXT) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { customText = it },
                        label = { Text("Stamp Text", fontSize = 9.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // SWATCH PALETTE + CUSTOM BRUSH HSV TOGGLE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UltraAmpButton(
                        label = if (showBrushHsvPicker) "HSV: ON" else "HSV",
                        active = showBrushHsvPicker,
                        onClick = {
                            showBrushHsvPicker = !showBrushHsvPicker
                            if (showBrushHsvPicker) syncBrushSlidersFromColor(brushColor)
                        },
                        fontSize = 7.5.sp
                    )
                    QUICK_SWATCHES.forEach { sw ->
                        val active = brushColor == sw
                        Box(
                            modifier = Modifier
                                .size(if (active) 28.dp else 23.dp)
                                .clip(CircleShape)
                                .background(sw)
                                .border(if (active) 2.5.dp else 1.dp, if (active) Color.White else Color(0xFF4A536D), CircleShape)
                                .clickable {
                                    brushColor = sw
                                    syncBrushSlidersFromColor(sw)
                                }
                        )
                    }
                }

                if (showBrushHsvPicker) {
                    fun updateBrushFromHsv() {
                        brushColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(brushHue, brushSat, brushVal)))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF171C2B), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(brushColor)
                                .border(1.5.dp, Color.White, CircleShape)
                        )
                        Text("H", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 7.5.sp)
                        Slider(
                            value = brushHue,
                            onValueChange = { brushHue = it; updateBrushFromHsv() },
                            valueRange = 0f..360f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("S", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 7.5.sp)
                        Slider(
                            value = brushSat,
                            onValueChange = { brushSat = it; updateBrushFromHsv() },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(0.8f)
                        )
                        Text("V", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 7.5.sp)
                        Slider(
                            value = brushVal,
                            onValueChange = { brushVal = it; updateBrushFromHsv() },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }

                // SIZE + OPACITY + GUIDES + OVERLAY TOGGLE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("SZ ${brushSize.roundToInt()}", color = Color(0xFFD0D8EE), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    Slider(
                        value = brushSize,
                        onValueChange = { brushSize = it },
                        valueRange = 2f..80f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = UltraAmpColors.NeonGreen, activeTrackColor = UltraAmpColors.NeonGreen)
                    )
                    Text("OP ${(brushAlpha * 100).roundToInt()}%", color = Color(0xFFD0D8EE), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    Slider(
                        value = brushAlpha,
                        onValueChange = { brushAlpha = it },
                        valueRange = 0.15f..1f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = UltraAmpColors.TitleBarGold, activeTrackColor = UltraAmpColors.TitleBarGold)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UltraAmpButton(
                        label = if (showZoneGuides) "GUIDES: ON" else "GUIDES: OFF",
                        active = showZoneGuides,
                        onClick = { showZoneGuides = !showZoneGuides },
                        fontSize = 7.5.sp
                    )
                    UltraAmpButton(
                        label = if (config.showPaintOverlay) "OVERLAY: ON" else "OVERLAY: OFF",
                        active = config.showPaintOverlay,
                        onClick = {
                            config = config.copy(showPaintOverlay = !config.showPaintOverlay)
                            hasUnsavedChanges = true
                        },
                        fontSize = 7.5.sp
                    )
                    Text("APP OP ${(config.paintOverlayAlpha * 100).roundToInt()}%", color = Color(0xFFD0D8EE), fontFamily = FontFamily.Monospace, fontSize = 7.5.sp)
                    Slider(
                        value = config.paintOverlayAlpha,
                        onValueChange = {
                            config = config.copy(paintOverlayAlpha = it)
                            hasUnsavedChanges = true
                        },
                        valueRange = 0.05f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                // TAB 1: FULL PALETTE CUSTOMIZER
                val activeSlot = PALETTE_SLOTS[selectedSlotIdx.coerceIn(0, PALETTE_SLOTS.lastIndex)]
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Live mini-player preview card (uses derived bevels & contrast-safe active text)
                    val p = config.withDerivedAccents().toPalette()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.bgOuter)
                            .padding(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.chassisDark, RoundedCornerShape(6.dp))
                                .border(1.dp, p.bevelLight, RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(p.titleBarActive, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("ULTRA-AMP PREVIEW • SLOT ${activeSlotIdx + 1}", color = p.titleBarGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                                Text("320kbps", color = p.neonGreen, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .background(p.lcdBlack, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text("01. Custom Painted Deck", color = p.neonGreen, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("⏮", "▶", "⏹", "⏭").forEach { g ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(26.dp)
                                            .background(p.buttonFace, RoundedCornerShape(4.dp))
                                            .border(1.dp, p.bevelLight, RoundedCornerShape(4.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(g, color = p.titleBarGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(p.playlistActiveBg, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text("Active Queue Row", color = p.playlistActiveText, fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                            }
                            Text("Inactive Queue Row", color = p.playlistText, fontFamily = FontFamily.Monospace, fontSize = 8.sp, modifier = Modifier.padding(horizontal = 6.dp))
                        }
                    }

                    // Slot selector grid
                    PALETTE_SLOTS.chunked(2).forEachIndexed { rIdx, pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEachIndexed { cIdx, slot ->
                                val idx = rIdx * 2 + cIdx
                                val isSel = idx == selectedSlotIdx
                                val col = Color(slot.get(config))
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSel) Color(0xFF2B3B5E) else Color(0xFF1A2030))
                                        .border(1.dp, if (isSel) UltraAmpColors.NeonGreen else Color(0xFF39425B), RoundedCornerShape(6.dp))
                                        .clickable {
                                            selectedSlotIdx = idx
                                            syncPaletteSlidersFromConfig(config, idx)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(col)
                                            .border(1.dp, Color.White, CircleShape)
                                    )
                                    Text(slot.label, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // HSV sliders for active slot
                    fun applyHsv() {
                        val argb = android.graphics.Color.HSVToColor(floatArrayOf(customHue, customSat, customVal)).toLong() and 0xFFFFFFFFL
                        config = activeSlot.set(config, argb)
                        hasUnsavedChanges = true
                    }
                    Text("EDITING: ${activeSlot.label} (BEVELS & CONTRAST AUTO-DERIVED)", color = UltraAmpColors.TitleBarGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    Text("HUE ${customHue.roundToInt()}°", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    Slider(value = customHue, onValueChange = { customHue = it; applyHsv() }, valueRange = 0f..360f)
                    Text("SATURATION ${(customSat * 100).roundToInt()}%", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    Slider(value = customSat, onValueChange = { customSat = it; applyHsv() }, valueRange = 0f..1f)
                    Text("BRIGHTNESS ${(customVal * 100).roundToInt()}%", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    Slider(value = customVal, onValueChange = { customVal = it; applyHsv() }, valueRange = 0f..1f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QUICK_SWATCHES.forEach { sw ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(sw)
                                    .border(1.dp, Color.White, CircleShape)
                                    .clickable {
                                        val argb = sw.toArgb().toLong() and 0xFFFFFFFFL
                                        config = activeSlot.set(config, argb)
                                        hasUnsavedChanges = true
                                        syncPaletteSlidersFromConfig(config, selectedSlotIdx)
                                    }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    UltraAmpButton(
                        label = "RESET PALETTE TO DEFAULT",
                        active = false,
                        onClick = {
                            val resetCfg = CustomPaintThemeConfig(
                                showPaintOverlay = config.showPaintOverlay,
                                paintOverlayAlpha = config.paintOverlayAlpha
                            )
                            config = resetCfg
                            hasUnsavedChanges = true
                            syncPaletteSlidersFromConfig(resetCfg, selectedSlotIdx)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 8.sp
                    )
                }
            }
        }
    }
}
