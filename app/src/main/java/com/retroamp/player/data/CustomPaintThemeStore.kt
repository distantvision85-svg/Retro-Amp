package com.retroamp.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.retroamp.player.ui.UltraAmpSkinPalette
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Local, on-device persistence for the user's Custom Theme Palette & Hand-Painted Skin Artwork.
 * Supports 4 local slots in filesDir/custom_paint_theme/ (Slot 0 uses legacy filenames for
 * 100% backward compatibility) with atomic writes and main-thread safe revision notifications.
 */
data class CustomPaintThemeConfig(
    val enabled: Boolean = false,
    val showPaintOverlay: Boolean = true,
    val paintOverlayAlpha: Float = 0.85f,
    val bgOuterHex: Long = 0xFF14161EL,
    val chassisDarkHex: Long = 0xFF232533L,
    val chassisMidHex: Long = 0xFF34384BL,
    val buttonFaceHex: Long = 0xFF42475EL,
    val bevelLightHex: Long = 0xFF6B718FL,
    val bevelDarkHex: Long = 0xFF12141CL,
    val titleBarActiveHex: Long = 0xFF273968L,
    val titleBarGoldHex: Long = 0xFFD9C06CL,
    val lcdBlackHex: Long = 0xFF000000L,
    val neonGreenHex: Long = 0xFF00FF41L,
    val dimGreenHex: Long = 0xFF0E5E24L,
    val playlistTextHex: Long = 0xFF00D639L,
    val playlistActiveBgHex: Long = 0xFF0000A8L,
    val playlistActiveTextHex: Long = 0xFFFFFFFFL,
    val amberPeakHex: Long = 0xFFFFD600L,
    val redPeakHex: Long = 0xFFFF3D00L,
    val ledOffHex: Long = 0xFF1F2B21L
) {
    /**
     * Derives the 5 secondary palette roles (bevelLight, bevelDark, dimGreen,
     * playlistActiveText, ledOff) from the 10 user-editable slots so custom palettes
     * stay cohesive and readable without requiring 17 separate sliders.
     */
    fun withDerivedAccents(): CustomPaintThemeConfig {
        val derivedBevelLight = blendArgb(chassisMidHex, 0xFFFFFFFFL, 0.28f)
        val derivedBevelDark = blendArgb(chassisDarkHex, 0xFF000000L, 0.42f)
        val derivedDimGreen = blendArgb(neonGreenHex, lcdBlackHex, 0.65f)
        val derivedLedOff = blendArgb(lcdBlackHex, neonGreenHex, 0.16f)
        val activeBgLum = relativeLuminance(playlistActiveBgHex)
        val derivedActiveText = if (activeBgLum > 0.42) 0xFF111318L else 0xFFFFFFFFL
        return copy(
            bevelLightHex = derivedBevelLight,
            bevelDarkHex = derivedBevelDark,
            dimGreenHex = derivedDimGreen,
            playlistActiveTextHex = derivedActiveText,
            ledOffHex = derivedLedOff
        )
    }

    fun toPalette(): UltraAmpSkinPalette = UltraAmpSkinPalette(
        bgOuter = Color(bgOuterHex),
        chassisDark = Color(chassisDarkHex),
        chassisMid = Color(chassisMidHex),
        buttonFace = Color(buttonFaceHex),
        bevelLight = Color(bevelLightHex),
        bevelDark = Color(bevelDarkHex),
        titleBarActive = Color(titleBarActiveHex),
        titleBarGold = Color(titleBarGoldHex),
        lcdBlack = Color(lcdBlackHex),
        neonGreen = Color(neonGreenHex),
        dimGreen = Color(dimGreenHex),
        playlistText = Color(playlistTextHex),
        playlistActiveBg = Color(playlistActiveBgHex),
        playlistActiveText = Color(playlistActiveTextHex),
        amberPeak = Color(amberPeakHex),
        redPeak = Color(redPeakHex),
        ledOff = Color(ledOffHex)
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("showPaintOverlay", showPaintOverlay)
        put("paintOverlayAlpha", paintOverlayAlpha.toDouble())
        put("bgOuterHex", bgOuterHex)
        put("chassisDarkHex", chassisDarkHex)
        put("chassisMidHex", chassisMidHex)
        put("buttonFaceHex", buttonFaceHex)
        put("bevelLightHex", bevelLightHex)
        put("bevelDarkHex", bevelDarkHex)
        put("titleBarActiveHex", titleBarActiveHex)
        put("titleBarGoldHex", titleBarGoldHex)
        put("lcdBlackHex", lcdBlackHex)
        put("neonGreenHex", neonGreenHex)
        put("dimGreenHex", dimGreenHex)
        put("playlistTextHex", playlistTextHex)
        put("playlistActiveBgHex", playlistActiveBgHex)
        put("playlistActiveTextHex", playlistActiveTextHex)
        put("amberPeakHex", amberPeakHex)
        put("redPeakHex", redPeakHex)
        put("ledOffHex", ledOffHex)
    }

    companion object {
        internal fun blendArgb(baseHex: Long, targetHex: Long, fraction: Float): Long {
            val t = fraction.coerceIn(0f, 1f)
            val r0 = ((baseHex shr 16) and 0xFFL).toInt()
            val g0 = ((baseHex shr 8) and 0xFFL).toInt()
            val b0 = (baseHex and 0xFFL).toInt()
            val r1 = ((targetHex shr 16) and 0xFFL).toInt()
            val g1 = ((targetHex shr 8) and 0xFFL).toInt()
            val b1 = (targetHex and 0xFFL).toInt()
            val r = (r0 + (r1 - r0) * t).roundToInt().coerceIn(0, 255)
            val g = (g0 + (g1 - g0) * t).roundToInt().coerceIn(0, 255)
            val b = (b0 + (b1 - b0) * t).roundToInt().coerceIn(0, 255)
            return 0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
        }

        internal fun relativeLuminance(argbHex: Long): Double {
            val r = ((argbHex shr 16) and 0xFFL).toDouble() / 255.0
            val g = ((argbHex shr 8) and 0xFFL).toDouble() / 255.0
            val b = (argbHex and 0xFFL).toDouble() / 255.0
            return 0.2126 * r + 0.7152 * g + 0.0722 * b
        }

        fun fromJson(obj: JSONObject?): CustomPaintThemeConfig {
            if (obj == null) return CustomPaintThemeConfig()
            val d = CustomPaintThemeConfig()
            return CustomPaintThemeConfig(
                enabled = obj.optBoolean("enabled", d.enabled),
                showPaintOverlay = obj.optBoolean("showPaintOverlay", d.showPaintOverlay),
                paintOverlayAlpha = obj.optDouble("paintOverlayAlpha", d.paintOverlayAlpha.toDouble()).toFloat().coerceIn(0f, 1f),
                bgOuterHex = obj.optLong("bgOuterHex", d.bgOuterHex),
                chassisDarkHex = obj.optLong("chassisDarkHex", d.chassisDarkHex),
                chassisMidHex = obj.optLong("chassisMidHex", d.chassisMidHex),
                buttonFaceHex = obj.optLong("buttonFaceHex", d.buttonFaceHex),
                bevelLightHex = obj.optLong("bevelLightHex", d.bevelLightHex),
                bevelDarkHex = obj.optLong("bevelDarkHex", d.bevelDarkHex),
                titleBarActiveHex = obj.optLong("titleBarActiveHex", d.titleBarActiveHex),
                titleBarGoldHex = obj.optLong("titleBarGoldHex", d.titleBarGoldHex),
                lcdBlackHex = obj.optLong("lcdBlackHex", d.lcdBlackHex),
                neonGreenHex = obj.optLong("neonGreenHex", d.neonGreenHex),
                dimGreenHex = obj.optLong("dimGreenHex", d.dimGreenHex),
                playlistTextHex = obj.optLong("playlistTextHex", d.playlistTextHex),
                playlistActiveBgHex = obj.optLong("playlistActiveBgHex", d.playlistActiveBgHex),
                playlistActiveTextHex = obj.optLong("playlistActiveTextHex", d.playlistActiveTextHex),
                amberPeakHex = obj.optLong("amberPeakHex", d.amberPeakHex),
                redPeakHex = obj.optLong("redPeakHex", d.redPeakHex),
                ledOffHex = obj.optLong("ledOffHex", d.ledOffHex)
            )
        }
    }
}

object CustomPaintThemeStore {
    private const val DIR_NAME = "custom_paint_theme"
    private const val CONFIG_FILE = "theme_config.json"
    private const val PAINT_FILE = "painted_skin.png"
    private const val ACTIVE_SLOT_FILE = "active_slot.txt"
    const val MAX_SLOTS = 4

    /** Incremented on the main thread on every save/clear/slot-switch so Compose screens reload safely. */
    var revision by mutableIntStateOf(0)
        private set

    @Volatile
    var activeSlotIndex: Int = 0
        private set

    @Volatile
    var cachedConfig: CustomPaintThemeConfig = CustomPaintThemeConfig()
        private set

    private fun rootDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    internal fun configFileName(slot: Int): String {
        val safe = slot.coerceIn(0, MAX_SLOTS - 1)
        return if (safe == 0) CONFIG_FILE else "theme_config_slot$safe.json"
    }

    internal fun paintFileName(slot: Int): String {
        val safe = slot.coerceIn(0, MAX_SLOTS - 1)
        return if (safe == 0) PAINT_FILE else "painted_skin_slot$safe.png"
    }

    private fun activeSlotFile(context: Context): File = File(rootDir(context), ACTIVE_SLOT_FILE)
    private fun configFile(context: Context, slot: Int = activeSlotIndex): File = File(rootDir(context), configFileName(slot))
    fun paintFile(context: Context, slot: Int = activeSlotIndex): File = File(rootDir(context), paintFileName(slot))

    private fun notifyRevisionOnMain() {
        val mainLooper = runCatching { Looper.getMainLooper() }.getOrNull()
        if (mainLooper == null || Looper.myLooper() == mainLooper) {
            revision += 1
        } else {
            Handler(mainLooper).post { revision += 1 }
        }
    }

    private fun writeTextAtomic(target: File, text: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun writeBitmapAtomic(target: File, bitmap: Bitmap) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(tmp).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.fd.sync()
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun getActiveSlot(context: Context): Int {
        val f = activeSlotFile(context)
        val loaded = if (f.exists()) {
            runCatching { f.readText().trim().toInt() }.getOrDefault(0)
        } else {
            0
        }.coerceIn(0, MAX_SLOTS - 1)
        activeSlotIndex = loaded
        return loaded
    }

    fun setActiveSlot(context: Context, slot: Int): CustomPaintThemeConfig {
        val safe = slot.coerceIn(0, MAX_SLOTS - 1)
        activeSlotIndex = safe
        runCatching { writeTextAtomic(activeSlotFile(context), safe.toString()) }
        val cfg = loadConfig(context, safe)
        notifyRevisionOnMain()
        return cfg
    }

    fun hasSlotArt(context: Context, slot: Int): Boolean {
        val f = paintFile(context, slot)
        return f.exists() && f.length() > 0L
    }

    fun loadConfig(context: Context, slot: Int = getActiveSlot(context)): CustomPaintThemeConfig {
        val safe = slot.coerceIn(0, MAX_SLOTS - 1)
        val f = configFile(context, safe)
        val cfg = if (!f.exists()) {
            CustomPaintThemeConfig()
        } else {
            runCatching { CustomPaintThemeConfig.fromJson(JSONObject(f.readText())) }
                .getOrElse { CustomPaintThemeConfig() }
        }
        if (safe == activeSlotIndex) {
            cachedConfig = cfg
        }
        return cfg
    }

    fun saveConfig(context: Context, config: CustomPaintThemeConfig, slot: Int = activeSlotIndex) {
        val safe = slot.coerceIn(0, MAX_SLOTS - 1)
        if (safe == activeSlotIndex) {
            cachedConfig = config
        }
        runCatching { writeTextAtomic(configFile(context, safe), config.toJson().toString(2)) }
        notifyRevisionOnMain()
    }

    fun loadPaintBitmap(context: Context, slot: Int = getActiveSlot(context)): Bitmap? {
        val f = paintFile(context, slot.coerceIn(0, MAX_SLOTS - 1))
        if (!f.exists() || f.length() == 0L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inMutable = true
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(f.absolutePath, opts)
        }.getOrNull()
    }

    fun savePaintBitmap(context: Context, bitmap: Bitmap, slot: Int = activeSlotIndex) {
        val safe = slot.coerceIn(0, MAX_SLOTS - 1)
        runCatching { writeBitmapAtomic(paintFile(context, safe), bitmap) }
        notifyRevisionOnMain()
    }

    /**
     * Atomically persists both the painted bitmap and theme config for the chosen slot,
     * activating that slot and emitting a single main-thread revision bump.
     */
    fun saveThemeAndBitmap(
        context: Context,
        config: CustomPaintThemeConfig,
        bitmap: Bitmap?,
        slot: Int = activeSlotIndex
    ) {
        val safe = slot.coerceIn(0, MAX_SLOTS - 1)
        activeSlotIndex = safe
        cachedConfig = config
        runCatching { writeTextAtomic(activeSlotFile(context), safe.toString()) }
        if (bitmap != null && !bitmap.isRecycled) {
            runCatching { writeBitmapAtomic(paintFile(context, safe), bitmap) }
        }
        runCatching { writeTextAtomic(configFile(context, safe), config.toJson().toString(2)) }
        notifyRevisionOnMain()
    }

    fun clearPaintBitmap(context: Context, slot: Int = activeSlotIndex) {
        val safe = slot.coerceIn(0, MAX_SLOTS - 1)
        runCatching { paintFile(context, safe).delete() }
        notifyRevisionOnMain()
    }

    /**
     * Iterative scanline flood-fill on an ARGB pixel buffer.
     * Returns true if at least one pixel was modified.
     */
    fun floodFillPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        startX: Int,
        startY: Int,
        replacementColor: Int,
        tolerance: Int = 28
    ): Boolean {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return false
        if (startX !in 0 until width || startY !in 0 until height) return false

        val targetColor = pixels[startY * width + startX]
        if (targetColor == replacementColor) return false

        val ta = (targetColor ushr 24) and 0xFF
        val tr = (targetColor ushr 16) and 0xFF
        val tg = (targetColor ushr 8) and 0xFF
        val tb = targetColor and 0xFF

        fun matches(c: Int): Boolean {
            if (c == replacementColor) return false
            if (c == targetColor) return true
            val ca = (c ushr 24) and 0xFF
            if (ta == 0 && ca == 0) return true
            val cr = (c ushr 16) and 0xFF
            val cg = (c ushr 8) and 0xFF
            val cb = c and 0xFF
            return abs(ca - ta) <= tolerance &&
                abs(cr - tr) <= tolerance &&
                abs(cg - tg) <= tolerance &&
                abs(cb - tb) <= tolerance
        }

        val visited = BooleanArray(width * height)
        val stackX = IntArray(width * height)
        val stackY = IntArray(width * height)
        var top = 0
        stackX[top] = startX
        stackY[top] = startY
        top += 1

        var changed = false
        while (top > 0) {
            top -= 1
            val x = stackX[top]
            val y = stackY[top]
            val rowOffset = y * width
            if (visited[rowOffset + x] || !matches(pixels[rowOffset + x])) continue

            var left = x
            while (left > 0 && !visited[rowOffset + left - 1] && matches(pixels[rowOffset + left - 1])) {
                left -= 1
            }
            var right = x
            while (right + 1 < width && !visited[rowOffset + right + 1] && matches(pixels[rowOffset + right + 1])) {
                right += 1
            }

            var spanAbove = false
            var spanBelow = false
            for (cx in left..right) {
                val idx = rowOffset + cx
                pixels[idx] = replacementColor
                visited[idx] = true
                changed = true

                if (y > 0) {
                    val upIdx = (y - 1) * width + cx
                    val upMatch = !visited[upIdx] && matches(pixels[upIdx])
                    if (!spanAbove && upMatch) {
                        stackX[top] = cx
                        stackY[top] = y - 1
                        top += 1
                        spanAbove = true
                    } else if (spanAbove && !upMatch) {
                        spanAbove = false
                    }
                }
                if (y + 1 < height) {
                    val dnIdx = (y + 1) * width + cx
                    val dnMatch = !visited[dnIdx] && matches(pixels[dnIdx])
                    if (!spanBelow && dnMatch) {
                        stackX[top] = cx
                        stackY[top] = y + 1
                        top += 1
                        spanBelow = true
                    } else if (spanBelow && !dnMatch) {
                        spanBelow = false
                    }
                }
            }
        }
        return changed
    }
}
