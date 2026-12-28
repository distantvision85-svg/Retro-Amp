package com.retroamp.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.retroamp.player.ui.UltraAmpSkinPalette
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Local, on-device persistence for the user's Custom Theme Palette & Hand-Painted Skin Artwork.
 * Everything lives privately in filesDir/custom_paint_theme/ so users can freely paint, erase,
 * spray, add stickers, and customize colors on their own copy of Ultra-Amp with zero cloud upload.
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

    /** Incremented on every save/clear so live Compose screens reload instantaneously. */
    var revision by mutableIntStateOf(0)
        private set

    @Volatile
    var cachedConfig: CustomPaintThemeConfig = CustomPaintThemeConfig()
        private set

    private fun rootDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun configFile(context: Context): File = File(rootDir(context), CONFIG_FILE)
    fun paintFile(context: Context): File = File(rootDir(context), PAINT_FILE)

    fun loadConfig(context: Context): CustomPaintThemeConfig {
        val f = configFile(context)
        val cfg = if (!f.exists()) {
            CustomPaintThemeConfig()
        } else {
            runCatching { CustomPaintThemeConfig.fromJson(JSONObject(f.readText())) }
                .getOrElse { CustomPaintThemeConfig() }
        }
        cachedConfig = cfg
        return cfg
    }

    fun saveConfig(context: Context, config: CustomPaintThemeConfig) {
        cachedConfig = config
        runCatching { configFile(context).writeText(config.toJson().toString(2)) }
        revision += 1
    }

    fun loadPaintBitmap(context: Context): Bitmap? {
        val f = paintFile(context)
        if (!f.exists() || f.length() == 0L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inMutable = true
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(f.absolutePath, opts)
        }.getOrNull()
    }

    fun savePaintBitmap(context: Context, bitmap: Bitmap) {
        runCatching {
            FileOutputStream(paintFile(context)).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        revision += 1
    }

    fun clearPaintBitmap(context: Context) {
        runCatching { paintFile(context).delete() }
        revision += 1
    }
}
