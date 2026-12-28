package com.retroamp.player.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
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
import androidx.compose.foundation.layout.width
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private enum class PaintTool(val label: String, val icon: String) {
    PENCIL("PENCIL", "✎"),
    BRUSH("BRUSH", "🖌"),
    SPRAY("SPRAY", "💨"),
    ERASER("ERASE", "⌫"),
    FILL("FILL", "▣"),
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

@Composable
fun ThemePaintEditorDialog(
    onApplyCustomTheme: (CustomPaintThemeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = PAINT, 1 = COLORS
    var config by remember { mutableStateOf(CustomPaintThemeStore.cachedConfig) }
    var isSaving by remember { mutableStateOf(false) }

    // Canvas bitmap state (720 x 1280 ARGB_8888, lightweight & crisp on phones)
    val canvasW = 720
    val canvasH = 1280
    val workBitmap = remember {
        Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
    }
    val undoStack = remember { mutableStateListOf<Bitmap>() }
    val redoStack = remember { mutableStateListOf<Bitmap>() }
    var drawTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val (loadedCfg, loadedBmp) = withContext(Dispatchers.IO) {
            val cfg = CustomPaintThemeStore.loadConfig(context)
            val raw = CustomPaintThemeStore.loadPaintBitmap(context)
            val normalized = when {
                raw == null -> null
                raw.width == canvasW && raw.height == canvasH -> raw
                else -> {
                    val scaled = Bitmap.createScaledBitmap(raw, canvasW, canvasH, true)
                    if (scaled !== raw) raw.recycle()
                    scaled
                }
            }
            cfg to normalized
        }
        config = loadedCfg
        if (loadedBmp != null) {
            if (!workBitmap.isRecycled) {
                val c = AndroidCanvas(workBitmap)
                c.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                c.drawBitmap(loadedBmp, 0f, 0f, null)
                drawTick += 1
            }
            loadedBmp.recycle()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            undoStack.forEach { if (!it.isRecycled) it.recycle() }
            undoStack.clear()
            redoStack.forEach { if (!it.isRecycled) it.recycle() }
            redoStack.clear()
            if (!workBitmap.isRecycled) workBitmap.recycle()
        }
    }

    // Paint tool state
    var tool by remember { mutableStateOf(PaintTool.BRUSH) }
    var brushColor by remember { mutableStateOf(Color(0xFFFF006E)) }
    var brushSize by remember { mutableFloatStateOf(22f) }
    var brushAlpha by remember { mutableFloatStateOf(1f) }
    var selectedSticker by remember { mutableStateOf(STICKER_SET.first()) }
    var customText by remember { mutableStateOf("ULTRA-AMP") }
    var showZoneGuides by remember { mutableStateOf(true) }

    // Color picker slot for COLORS tab
    var selectedSlotIdx by remember { mutableIntStateOf(1) }
    var customHue by remember { mutableFloatStateOf(210f) }
    var customSat by remember { mutableFloatStateOf(0.75f) }
    var customVal by remember { mutableFloatStateOf(0.85f) }

    fun pushUndoSnapshot() {
        val snap = workBitmap.copy(Bitmap.Config.ARGB_8888, false)
        undoStack.add(snap)
        if (undoStack.size > 12) {
            undoStack.removeAt(0).recycle()
        }
        redoStack.forEach { it.recycle() }
        redoStack.clear()
    }

    fun applyBitmapCopy(src: Bitmap) {
        val c = AndroidCanvas(workBitmap)
        c.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        c.drawBitmap(src, 0f, 0f, null)
        drawTick += 1
    }

    fun drawStrokeSegment(p0: Offset, p1: Offset, isFirstDot: Boolean) {
        val c = AndroidCanvas(workBitmap)
        val alphaInt = (brushAlpha.coerceIn(0.1f, 1f) * 255f).roundToInt()
        val paint = Paint().apply {
            isAntiAlias = tool != PaintTool.PENCIL
            color = brushColor.toArgb()
            alpha = alphaInt
            strokeCap = if (tool == PaintTool.PENCIL) Paint.Cap.SQUARE else Paint.Cap.ROUND
            strokeJoin = if (tool == PaintTool.PENCIL) Paint.Join.MITER else Paint.Join.ROUND
            strokeWidth = brushSize
            style = Paint.Style.STROKE
        }
        when (tool) {
            PaintTool.PENCIL, PaintTool.BRUSH -> {
                if (isFirstDot) {
                    paint.style = Paint.Style.FILL
                    c.drawCircle(p1.x, p1.y, brushSize / 2f, paint)
                } else {
                    c.drawLine(p0.x, p0.y, p1.x, p1.y, paint)
                }
            }
            PaintTool.ERASER -> {
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                paint.alpha = 255
                if (isFirstDot) {
                    paint.style = Paint.Style.FILL
                    c.drawCircle(p1.x, p1.y, brushSize / 2f, paint)
                } else {
                    c.drawLine(p0.x, p0.y, p1.x, p1.y, paint)
                }
            }
            PaintTool.SPRAY -> {
                paint.style = Paint.Style.FILL
                paint.isAntiAlias = true
                val radius = brushSize * 1.4f
                val dots = (brushSize * 0.9f).roundToInt().coerceIn(8, 38)
                repeat(dots) {
                    val angle = Random.nextFloat() * 2f * PI.toFloat()
                    val dist = sqrt(Random.nextFloat()) * radius
                    val px = p1.x + cos(angle) * dist
                    val py = p1.y + sin(angle) * dist
                    val dotR = Random.nextFloat() * 2.2f + 1.0f
                    c.drawCircle(px, py, dotR, paint)
                }
            }
            PaintTool.FILL -> {
                if (isFirstDot) {
                    val fillPaint = Paint().apply {
                        color = brushColor.toArgb()
                        alpha = alphaInt
                        style = Paint.Style.FILL
                    }
                    c.drawRect(0f, 0f, canvasW.toFloat(), canvasH.toFloat(), fillPaint)
                }
            }
            PaintTool.STICKER -> {
                if (isFirstDot) {
                    val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = (brushSize * 3.6f).coerceIn(36f, 220f)
                        textAlign = Paint.Align.CENTER
                        color = brushColor.toArgb()
                        alpha = alphaInt
                    }
                    val fm = sp.fontMetrics
                    val baseline = p1.y - (fm.ascent + fm.descent) / 2f
                    c.drawText(selectedSticker, p1.x, baseline, sp)
                }
            }
            PaintTool.TEXT -> {
                if (isFirstDot && customText.isNotBlank()) {
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = (brushSize * 2.4f).coerceIn(26f, 140f)
                        textAlign = Paint.Align.CENTER
                        isFakeBoldText = true
                        color = brushColor.toArgb()
                        alpha = alphaInt
                    }
                    val fm = tp.fontMetrics
                    val baseline = p1.y - (fm.ascent + fm.descent) / 2f
                    c.drawText(customText.trim(), p1.x, baseline, tp)
                }
            }
        }
        drawTick += 1
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF10131C))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    text = "ULTRA-AMP PAINT & CUSTOMIZER",
                    color = UltraAmpColors.TitleBarGold,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UltraAmpButton(
                        label = "CANCEL",
                        active = false,
                        onClick = onDismiss,
                        fontSize = 8.5.sp
                    )
                    UltraAmpButton(
                        label = if (isSaving) "SAVING..." else "SAVE & APPLY",
                        active = true,
                        onClick = {
                            if (!isSaving && !workBitmap.isRecycled) {
                                isSaving = true
                                val updated = config.copy(enabled = true)
                                val snapshot = workBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        try {
                                            CustomPaintThemeStore.savePaintBitmap(context, snapshot)
                                            CustomPaintThemeStore.saveConfig(context, updated)
                                        } finally {
                                            if (!snapshot.isRecycled) snapshot.recycle()
                                        }
                                    }
                                    onApplyCustomTheme(updated)
                                    onDismiss()
                                }
                            }
                        },
                        fontSize = 8.5.sp
                    )
                }
            }

            // TAB SWITCHER
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UltraAmpButton(
                    label = "PAINT EDITOR (BRUSH / SPRAY / STICKERS)",
                    active = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier.weight(1f),
                    fontSize = 8.sp
                )
                UltraAmpButton(
                    label = "PALETTE COLORS",
                    active = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier.weight(0.65f),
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
                        label = "UNDO",
                        active = false,
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                redoStack.add(workBitmap.copy(Bitmap.Config.ARGB_8888, false))
                                if (redoStack.size > 12) {
                                    redoStack.removeAt(0).recycle()
                                }
                                applyBitmapCopy(prev)
                                prev.recycle()
                            }
                        },
                        fontSize = 7.5.sp
                    )
                    UltraAmpButton(
                        label = "REDO",
                        active = false,
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                val next = redoStack.removeAt(redoStack.lastIndex)
                                undoStack.add(workBitmap.copy(Bitmap.Config.ARGB_8888, false))
                                applyBitmapCopy(next)
                                next.recycle()
                            }
                        },
                        fontSize = 7.5.sp
                    )
                    UltraAmpButton(
                        label = "CLEAR",
                        active = false,
                        onClick = {
                            pushUndoSnapshot()
                            AndroidCanvas(workBitmap).drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                            drawTick += 1
                        },
                        fontSize = 7.5.sp
                    )
                }

                // INTERACTIVE PAINT CANVAS (matches phone 9:16 proportion!)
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
                                    pushUndoSnapshot()
                                    val sx = canvasW.toFloat() / size.width.coerceAtLeast(1)
                                    val sy = canvasH.toFloat() / size.height.coerceAtLeast(1)
                                    var prev = Offset(down.position.x * sx, down.position.y * sy)
                                    drawStrokeSegment(prev, prev, isFirstDot = true)
                                    down.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        val cur = Offset(change.position.x * sx, change.position.y * sy)
                                        drawStrokeSegment(prev, cur, isFirstDot = false)
                                        prev = cur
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
                            // Subtle dashed guide boxes showing where real player controls sit
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val gCol = Color.White.copy(alpha = 0.28f)
                                val sw = 2f
                                drawRect(gCol, Offset(size.width * 0.06f, size.height * 0.08f), Size(size.width * 0.88f, size.height * 0.12f), style = Stroke(sw))
                                drawRect(gCol, Offset(size.width * 0.06f, size.height * 0.22f), Size(size.width * 0.88f, size.height * 0.25f), style = Stroke(sw))
                                drawRect(gCol, Offset(size.width * 0.06f, size.height * 0.50f), Size(size.width * 0.88f, size.height * 0.10f), style = Stroke(sw))
                                drawRect(gCol, Offset(size.width * 0.06f, size.height * 0.62f), Size(size.width * 0.88f, size.height * 0.14f), style = Stroke(sw))
                                drawRect(gCol, Offset(size.width * 0.06f, size.height * 0.78f), Size(size.width * 0.88f, size.height * 0.18f), style = Stroke(sw))
                            }
                        }
                    }
                }

                // STICKER / TEXT STRIP (contextual!)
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

                // SWATCH PALETTE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QUICK_SWATCHES.forEach { sw ->
                        val active = brushColor == sw
                        Box(
                            modifier = Modifier
                                .size(if (active) 28.dp else 23.dp)
                                .clip(CircleShape)
                                .background(sw)
                                .border(if (active) 2.5.dp else 1.dp, if (active) Color.White else Color(0xFF4A536D), CircleShape)
                                .clickable { brushColor = sw }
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
                        onClick = { config = config.copy(showPaintOverlay = !config.showPaintOverlay) },
                        fontSize = 7.5.sp
                    )
                    Text("APP OP ${(config.paintOverlayAlpha * 100).roundToInt()}%", color = Color(0xFFD0D8EE), fontFamily = FontFamily.Monospace, fontSize = 7.5.sp)
                    Slider(
                        value = config.paintOverlayAlpha,
                        onValueChange = { config = config.copy(paintOverlayAlpha = it) },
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
                    // Live mini-player preview card
                    val p = config.toPalette()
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
                                Text("ULTRA-AMP PREVIEW", color = p.titleBarGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp)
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
                                            val hsv = FloatArray(3)
                                            android.graphics.Color.colorToHSV(col.toArgb(), hsv)
                                            customHue = hsv[0]
                                            customSat = hsv[1]
                                            customVal = hsv[2]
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
                    }
                    Text("EDITING: ${activeSlot.label}", color = UltraAmpColors.TitleBarGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                    Text("HUE ${customHue.roundToInt()}°", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    Slider(value = customHue, onValueChange = { customHue = it; applyHsv() }, valueRange = 0f..360f)
                    Text("SATURATION ${(customSat * 100).roundToInt()}%", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    Slider(value = customSat, onValueChange = { customSat = it; applyHsv() }, valueRange = 0f..1f)
                    Text("BRIGHTNESS ${(customVal * 100).roundToInt()}%", color = Color(0xFFC8D2EC), fontFamily = FontFamily.Monospace, fontSize = 8.sp)
                    Slider(value = customVal, onValueChange = { customVal = it; applyHsv() }, valueRange = 0f..1f)

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QUICK_SWATCHES.take(8).forEach { sw ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(sw)
                                    .border(1.dp, Color.White, CircleShape)
                                    .clickable {
                                        val argb = sw.toArgb().toLong() and 0xFFFFFFFFL
                                        config = activeSlot.set(config, argb)
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(sw.toArgb(), hsv)
                                        customHue = hsv[0]
                                        customSat = hsv[1]
                                        customVal = hsv[2]
                                    }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    UltraAmpButton(
                        label = "RESET PALETTE TO DEFAULT",
                        active = false,
                        onClick = { config = CustomPaintThemeConfig(showPaintOverlay = config.showPaintOverlay, paintOverlayAlpha = config.paintOverlayAlpha) },
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 8.sp
                    )
                }
            }
        }
    }
}
