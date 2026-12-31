package com.retroamp.player.ui

import android.graphics.Color as AndroidColor
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import com.retroamp.player.data.CustomPaintThemeStore
import com.retroamp.player.data.RemotePlayerPackSpec
import com.retroamp.player.data.toComposeColor
import kotlin.math.pow
import kotlin.math.sin

data class UltraAmpSkinPalette(
    val bgOuter: Color,
    val chassisDark: Color,
    val chassisMid: Color,
    val buttonFace: Color,
    val bevelLight: Color,
    val bevelDark: Color,
    val titleBarActive: Color,
    val titleBarGold: Color,
    val lcdBlack: Color,
    val neonGreen: Color,
    val dimGreen: Color,
    val playlistText: Color,
    val playlistActiveBg: Color,
    val playlistActiveText: Color,
    val amberPeak: Color,
    val redPeak: Color,
    val ledOff: Color
)

object UltraAmpColors {

    const val SKIN_CUSTOM = 5
    const val SKIN_LIVE = 6
    const val SKIN_PAINT_CUSTOM = 7
    const val MAX_SKIN_ID: Int = SKIN_PAINT_CUSTOM

    const val LIVE_OIL_SLICK = 0
    const val LIVE_AURORA = 1
    const val LIVE_NEON_PULSE = 2
    const val LIVE_PRISM_FLOW = 3
    const val LIVE_LIQUID_CHROME = 4
    const val LIVE_LAVA_EMBER = 5

    private val skins: List<UltraAmpSkinPalette> = listOf(
        // 0: CLASSIC ULTRA-AMP
        UltraAmpSkinPalette(
            bgOuter = Color(0xFF14161E),
            chassisDark = Color(0xFF232533),
            chassisMid = Color(0xFF34384B),
            buttonFace = Color(0xFF42475E),
            bevelLight = Color(0xFF6B718F),
            bevelDark = Color(0xFF12141C),
            titleBarActive = Color(0xFF273968),
            titleBarGold = Color(0xFFD9C06C),
            lcdBlack = Color(0xFF000000),
            neonGreen = Color(0xFF00FF41),
            dimGreen = Color(0xFF0E5E24),
            playlistText = Color(0xFF00D639),
            playlistActiveBg = Color(0xFF0000A8),
            playlistActiveText = Color(0xFFFFFFFF),
            amberPeak = Color(0xFFFFD600),
            redPeak = Color(0xFFFF3D00),
            ledOff = Color(0xFF1F2B21)
        ),
        // 1: MATRIX TERMINAL
        UltraAmpSkinPalette(
            bgOuter = Color(0xFF050A06),
            chassisDark = Color(0xFF0C170E),
            chassisMid = Color(0xFF132617),
            buttonFace = Color(0xFF1A3620),
            bevelLight = Color(0xFF2E6B3A),
            bevelDark = Color(0xFF040905),
            titleBarActive = Color(0xFF0D401A),
            titleBarGold = Color(0xFF7CFFA0),
            lcdBlack = Color(0xFF000501),
            neonGreen = Color(0xFF00FF66),
            dimGreen = Color(0xFF136B30),
            playlistText = Color(0xFF00E055),
            playlistActiveBg = Color(0xFF0A4D1F),
            playlistActiveText = Color(0xFFFFFFFF),
            amberPeak = Color(0xFFA8FF00),
            redPeak = Color(0xFFFF6D00),
            ledOff = Color(0xFF0F2414)
        ),
        // 2: AMBER CRT
        UltraAmpSkinPalette(
            bgOuter = Color(0xFF14100A),
            chassisDark = Color(0xFF241D14),
            chassisMid = Color(0xFF362B1E),
            buttonFace = Color(0xFF4A3B28),
            bevelLight = Color(0xFF7A6345),
            bevelDark = Color(0xFF120D07),
            titleBarActive = Color(0xFF5C3B0C),
            titleBarGold = Color(0xFFFFD166),
            lcdBlack = Color(0xFF0A0702),
            neonGreen = Color(0xFFFFB000),
            dimGreen = Color(0xFF785100),
            playlistText = Color(0xFFFFA000),
            playlistActiveBg = Color(0xFF6B3E00),
            playlistActiveText = Color(0xFFFFFFFF),
            amberPeak = Color(0xFFFFEA00),
            redPeak = Color(0xFFFF3D00),
            ledOff = Color(0xFF2B2012)
        ),
        // 3: MIDNIGHT CYAN
        UltraAmpSkinPalette(
            bgOuter = Color(0xFF0B101B),
            chassisDark = Color(0xFF151F33),
            chassisMid = Color(0xFF202F4D),
            buttonFace = Color(0xFF2B3F66),
            bevelLight = Color(0xFF4F6DA3),
            bevelDark = Color(0xFF090E1A),
            titleBarActive = Color(0xFF134E7A),
            titleBarGold = Color(0xFF8BE9FD),
            lcdBlack = Color(0xFF02060D),
            neonGreen = Color(0xFF00E5FF),
            dimGreen = Color(0xFF0F5C73),
            playlistText = Color(0xFF40D9FF),
            playlistActiveBg = Color(0xFF0B4F8A),
            playlistActiveText = Color(0xFFFFFFFF),
            amberPeak = Color(0xFF7C4DFF),
            redPeak = Color(0xFFFF4081),
            ledOff = Color(0xFF142436)
        ),
        // 4: CRIMSON PLASMA
        UltraAmpSkinPalette(
            bgOuter = Color(0xFF140B0D),
            chassisDark = Color(0xFF241418),
            chassisMid = Color(0xFF361D24),
            buttonFace = Color(0xFF4A2832),
            bevelLight = Color(0xFF7D4555),
            bevelDark = Color(0xFF12080A),
            titleBarActive = Color(0xFF6E1426),
            titleBarGold = Color(0xFFFFB3C1),
            lcdBlack = Color(0xFF0A0204),
            neonGreen = Color(0xFFFF4D6D),
            dimGreen = Color(0xFF751D2E),
            playlistText = Color(0xFFFF758F),
            playlistActiveBg = Color(0xFF7A1228),
            playlistActiveText = Color(0xFFFFFFFF),
            amberPeak = Color(0xFFFF9E00),
            redPeak = Color(0xFFFFFFFF),
            ledOff = Color(0xFF2B1419)
        )
    )

    private var currentPalette by mutableStateOf(skins[0])
    var activeDeckName by mutableStateOf<String?>(null)
        private set
    var activeDeckCategory by mutableStateOf<String?>(null)
        private set
    var isLiveSkin by mutableStateOf(false)
        private set
    var activeDeckFont: FontFamily by mutableStateOf(FontFamily.Monospace)
        private set
    var activeDialogCornerRadius: Dp by mutableStateOf(6.dp)
        private set

    var isLiveOverlayActive by mutableStateOf(false)
        private set

    fun shouldRunLiveSkinTicker(skinId: Int, playerStyleId: Int, hasRemotePack: Boolean): Boolean =
        skinId == SKIN_LIVE

    fun setLiveOverlayState(active: Boolean, effectId: Int) {
        isLiveOverlayActive = active
        if (active) liveEffectId = effectId.coerceIn(0, 5)
    }

    fun advanceLiveOverlayPhase(effectId: Int, phase: Float) {
        liveEffectId = effectId.coerceIn(0, 5)
        livePhase = phase
    }
    var liveEffectId by mutableIntStateOf(LIVE_OIL_SLICK)
        private set
    var livePhase by mutableFloatStateOf(0f)
        private set

    private val hsvBuf = ThreadLocal.withInitial { FloatArray(3) }

    fun hsvColor(hue: Float, sat: Float, value: Float): Color {
        val h = ((hue % 360f) + 360f) % 360f
        val buf = hsvBuf.get() ?: FloatArray(3)
        buf[0] = h
        buf[1] = sat.coerceIn(0f, 1f)
        buf[2] = value.coerceIn(0f, 1f)
        return Color(AndroidColor.HSVToColor(buf))
    }

    fun buildCustomPalette(primaryHue: Float, accentHue: Float, saturation: Float): UltraAmpSkinPalette {
        val s = saturation.coerceIn(0.15f, 1.0f)
        val pSat = (s * 0.55f).coerceIn(0.10f, 0.72f)
        val aSat = s.coerceIn(0.35f, 1.0f)
        return UltraAmpSkinPalette(
            bgOuter = hsvColor(primaryHue, pSat * 0.85f, 0.09f),
            chassisDark = hsvColor(primaryHue, pSat * 0.90f, 0.16f),
            chassisMid = hsvColor(primaryHue, pSat * 0.85f, 0.24f),
            buttonFace = hsvColor(primaryHue, pSat * 0.78f, 0.32f),
            bevelLight = hsvColor(primaryHue, pSat * 0.65f, 0.54f),
            bevelDark = hsvColor(primaryHue, pSat * 0.95f, 0.07f),
            titleBarActive = hsvColor(primaryHue, (s * 0.82f).coerceIn(0.20f, 0.92f), 0.44f),
            titleBarGold = hsvColor(accentHue, (aSat * 0.45f).coerceIn(0.15f, 0.55f), 0.96f),
            lcdBlack = hsvColor(primaryHue, pSat * 0.70f, 0.03f),
            neonGreen = hsvColor(accentHue, aSat, 1.0f),
            dimGreen = hsvColor(accentHue, aSat * 0.90f, 0.44f),
            playlistText = hsvColor(accentHue, (aSat * 0.88f).coerceIn(0.25f, 0.95f), 0.92f),
            playlistActiveBg = hsvColor(primaryHue, (s * 0.90f).coerceIn(0.25f, 0.95f), 0.52f),
            playlistActiveText = Color(0xFFFFFFFF),
            amberPeak = hsvColor(accentHue + 42f, aSat, 1.0f),
            redPeak = hsvColor(accentHue - 35f, aSat, 1.0f),
            ledOff = hsvColor(primaryHue, pSat * 0.60f, 0.18f)
        )
    }

    fun applySkin(
        skinId: Int,
        customPrimaryHue: Float = 215f,
        customAccentHue: Float = 135f,
        customSaturation: Float = 0.85f,
        liveEffect: Int = LIVE_OIL_SLICK
    ) {
        activeDeckName = null
        activeDeckCategory = null
        activeDeckFont = FontFamily.Monospace
        activeDialogCornerRadius = 6.dp
        when (skinId) {
            SKIN_CUSTOM -> {
                isLiveSkin = false
                currentPalette = buildCustomPalette(customPrimaryHue, customAccentHue, customSaturation)
            }
            SKIN_LIVE -> {
                isLiveSkin = true
                liveEffectId = liveEffect.coerceIn(0, 5)
                applyLiveFrame(liveEffectId, livePhase)
            }
            else -> {
                isLiveSkin = false
                currentPalette = if (skinId == SKIN_PAINT_CUSTOM) {
                    CustomPaintThemeStore.cachedConfig.toPalette()
                } else {
                    skins[skinId.coerceIn(0, skins.lastIndex)]
                }
            }
        }
    }

    fun applyLiveFrame(effectId: Int, phase: Float) {
        val p = ((phase % 1f) + 1f) % 1f
        val rad = (p * 2.0 * PI).toFloat()
        val w1 = 0.5f + 0.5f * sin(rad)
        val w2 = 0.5f + 0.5f * cos(rad * 1.5f)
        isLiveSkin = true
        liveEffectId = effectId.coerceIn(0, 5)
        livePhase = p

        currentPalette = when (liveEffectId) {
            LIVE_OIL_SLICK -> {
                // Dark petrol iridescence sweeping teal -> violet -> magenta -> gold
                val pHue = (210f + 95f * sin(rad) + 35f * cos(rad * 2f))
                val aHue = (165f + 130f * w1)
                buildCustomPalette(pHue, aHue, 0.88f)
            }
            LIVE_AURORA -> {
                // Northern lights emerald -> cyan -> arctic violet
                val pHue = 175f + 65f * sin(rad)
                val aHue = 135f + 85f * w2
                buildCustomPalette(pHue, aHue, 0.86f)
            }
            LIVE_NEON_PULSE -> {
                // Synthwave hot magenta <-> electric cyan pulse
                val pHue = 285f + 45f * sin(rad)
                val aHue = if (w1 > 0.5f) 185f + 25f * w2 else 320f - 25f * w2
                buildCustomPalette(pHue, aHue, 0.96f)
            }
            LIVE_PRISM_FLOW -> {
                // Smooth full-spectrum rainbow cycle
                val pHue = p * 360f
                val aHue = (p * 360f + 120f) % 360f
                buildCustomPalette(pHue, aHue, 0.90f)
            }
            LIVE_LIQUID_CHROME -> {
                // Polished metallic silver-blue with subtle holographic tint
                val pHue = 205f + 30f * sin(rad)
                val aHue = 190f + 55f * w1
                buildCustomPalette(pHue, aHue, 0.30f + 0.18f * w2)
            }
            else -> {
                // LIVE_LAVA_EMBER: molten obsidian, crimson, amber, gold
                val pHue = (352f + 24f * w1) % 360f
                val aHue = 22f + 28f * w2
                buildCustomPalette(pHue, aHue, 0.94f)
            }
        }
    }

    fun liveGradientColors(effectId: Int, phase: Float, isTitleBar: Boolean): List<Color> {
        val p = ((phase % 1f) + 1f) % 1f
        val rad = (p * 2.0 * PI).toFloat()
        val shift = p * 360f
        val vHi = if (isTitleBar) 0.52f else 0.19f
        val vLo = if (isTitleBar) 0.28f else 0.10f
        val sBoost = if (isTitleBar) 0.90f else 0.62f

        return when (effectId.coerceIn(0, 5)) {
            LIVE_OIL_SLICK -> listOf(
                hsvColor(265f + 55f * sin(rad), sBoost, vLo),
                hsvColor(175f + 40f * cos(rad), sBoost, vHi),
                hsvColor(310f + 45f * sin(rad + 1.4f), sBoost * 0.95f, vHi * 0.92f),
                hsvColor(48f + 30f * cos(rad + 2.1f), sBoost * 0.85f, vLo * 1.15f),
                hsvColor(210f + 50f * sin(rad + 3.0f), sBoost, vLo)
            )
            LIVE_AURORA -> listOf(
                hsvColor(215f + 25f * sin(rad), sBoost * 0.85f, vLo),
                hsvColor(152f + 28f * cos(rad), sBoost, vHi),
                hsvColor(186f + 22f * sin(rad + 1.2f), sBoost, vHi * 0.95f),
                hsvColor(272f + 25f * cos(rad + 2.0f), sBoost * 0.9f, vLo * 1.2f)
            )
            LIVE_NEON_PULSE -> {
                val pulse = 0.78f + 0.22f * sin(rad * 2f)
                listOf(
                    hsvColor(295f, sBoost, vHi * pulse),
                    hsvColor(255f, sBoost * 0.9f, vLo),
                    hsvColor(190f, sBoost, vHi * (1.75f - pulse).coerceIn(0.65f, 1.1f)),
                    hsvColor(325f, sBoost, vLo * 1.1f)
                )
            }
            LIVE_PRISM_FLOW -> listOf(
                hsvColor(shift, sBoost, vHi),
                hsvColor(shift + 90f, sBoost, vLo * 1.15f),
                hsvColor(shift + 180f, sBoost, vHi),
                hsvColor(shift + 270f, sBoost, vLo * 1.15f)
            )
            LIVE_LIQUID_CHROME -> {
                val glint = if (isTitleBar) 0.68f else 0.27f
                listOf(
                    hsvColor(215f, 0.16f, vLo),
                    hsvColor(200f + 35f * sin(rad), 0.24f, glint),
                    hsvColor(235f, 0.14f, vLo * 0.9f),
                    hsvColor(185f + 40f * cos(rad), 0.28f, glint * 0.9f),
                    hsvColor(220f, 0.18f, vLo)
                )
            }
            else -> listOf(
                hsvColor(352f, sBoost, vLo),
                hsvColor(12f + 12f * sin(rad), sBoost, vHi),
                hsvColor(36f + 10f * cos(rad), sBoost, vHi * 0.92f),
                hsvColor(345f, sBoost, vLo * 0.85f)
            )
        }
    }

    val BgOuter: Color get() = currentPalette.bgOuter
    val ChassisDark: Color get() = currentPalette.chassisDark
    val ChassisMid: Color get() = currentPalette.chassisMid
    val ButtonFace: Color get() = currentPalette.buttonFace
    val BevelLight: Color get() = currentPalette.bevelLight
    val BevelDark: Color get() = currentPalette.bevelDark
    val TitleBarActive: Color get() = currentPalette.titleBarActive
    val TitleBarGold: Color get() = currentPalette.titleBarGold
    val LcdBlack: Color get() = currentPalette.lcdBlack
    val NeonGreen: Color get() = currentPalette.neonGreen
    val DimGreen: Color get() = currentPalette.dimGreen
    val PlaylistText: Color get() = currentPalette.playlistText
    val PlaylistActiveBg: Color get() = currentPalette.playlistActiveBg
    val PlaylistActiveText: Color get() = currentPalette.playlistActiveText
    val AmberPeak: Color get() = currentPalette.amberPeak
    val RedPeak: Color get() = currentPalette.redPeak
    val LedOff: Color get() = currentPalette.ledOff

    val IsLightTheme: Boolean
        get() = (0.299f * currentPalette.chassisDark.red +
            0.587f * currentPalette.chassisDark.green +
            0.114f * currentPalette.chassisDark.blue) > 0.56f

    fun relativeLuminance(c: Color): Float {
        fun lin(v: Float): Float = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    }

    fun contrastRatio(a: Color, b: Color): Float {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05f) / (lo + 0.05f)
    }

    fun bestOnColor(bg: Color): Color {
        val darkInk = Color(0xFF0D2116)
        val lightInk = Color(0xFFFFFFFF)
        return if (contrastRatio(darkInk, bg) >= contrastRatio(lightInk, bg)) darkInk else lightInk
    }

    fun ensureContrast(fg: Color, bg: Color, minRatio: Float = 4.5f): Color {
        if (contrastRatio(fg, bg) >= minRatio) return fg
        val target = bestOnColor(bg)
        var step = 0.15f
        while (step <= 1.0f) {
            val candidate = mixColor(fg, target, step)
            if (contrastRatio(candidate, bg) >= minRatio) return candidate
            step += 0.12f
        }
        return target
    }

    val TextPrimary: Color
        get() = ensureContrast(
            if (IsLightTheme) Color(0xFF0F2418) else Color(0xFFF2F7FF),
            currentPalette.chassisDark,
            minRatio = 7.0f
        )

    val TextSecondary: Color
        get() = ensureContrast(
            if (IsLightTheme) Color(0xFF3E2B18) else Color(0xFFC5D4EA),
            currentPalette.chassisDark,
            minRatio = 5.5f
        )

    val SectionHeaderText: Color
        get() = ensureContrast(
            if (IsLightTheme) Color(0xFF4A2B11) else currentPalette.titleBarGold,
            currentPalette.chassisMid,
            minRatio = 7.0f
        )

    val SurfaceCard: Color
        get() = if (IsLightTheme) {
            Color(
                red = (currentPalette.chassisMid.red * 0.96f + 0.04f).coerceIn(0f, 1f),
                green = (currentPalette.chassisMid.green * 0.96f + 0.04f).coerceIn(0f, 1f),
                blue = (currentPalette.chassisMid.blue * 0.96f + 0.04f).coerceIn(0f, 1f),
                alpha = 1f
            )
        } else {
            currentPalette.lcdBlack.copy(alpha = 0.72f)
        }

    private fun mixColor(a: Color, b: Color, t: Float): Color {
        val f = t.coerceIn(0f, 1f)
        return Color(
            red = a.red * (1f - f) + b.red * f,
            green = a.green * (1f - f) + b.green * f,
            blue = a.blue * (1f - f) + b.blue * f,
            alpha = 1f
        )
    }

    /**
     * Synchronizes all standardized sub-menus (Preferences, Chat, Fullscreen Video HUD,
     * Visualizer HUD, Playlist Dialogs) to match the active parent deck's exact palette
     * while guaranteeing high contrast on both light pastel and dark decks.
     */
    fun applyBuiltInDeckMetadata(name: String, category: String) {
        activeDeckName = name
        activeDeckCategory = category
    }

    fun applyBuiltInDeckPalette(mode: FullSkinMode) {
        when (mode) {
            FullSkinMode.PIXEL_PLATFORMER_16BIT -> {
                isLiveSkin = false
                activeDeckFont = PixelArcadeFont
                activeDeckName = "16-Bit Platformer"
                activeDeckCategory = "16-BIT ARCADE"
                val chassisDark = Color(0xFF1B3554)
                val titleBg = Color(0xFF1B3554)
                val activeBg = Color(0xFFE5B749)
                currentPalette = UltraAmpSkinPalette(
                    bgOuter = Color(0xFF112238),
                    chassisDark = chassisDark,
                    chassisMid = Color(0xFF23446B),
                    buttonFace = Color(0xFF284A73),
                    bevelLight = Color(0xFFFFE07D),
                    bevelDark = Color(0xFF8E6334),
                    titleBarActive = titleBg,
                    titleBarGold = Color(0xFFFFE07D),
                    lcdBlack = Color(0xFF112238),
                    neonGreen = Color(0xFF47B84F),
                    dimGreen = Color(0xFFA68B6B),
                    playlistText = Color(0xFFF8FAFC),
                    playlistActiveBg = activeBg,
                    playlistActiveText = Color(0xFF2B1603),
                    amberPeak = Color(0xFFFFE07D),
                    redPeak = Color(0xFFD94646),
                    ledOff = Color(0xFF1E3A5F)
                )
            }
            FullSkinMode.HELLO_KITTY_KEROPPI_DUO -> {
                isLiveSkin = false
                activeDeckFont = FontFamily.Monospace
                activeDeckName = "Hello Kitty & Keroppi"
                activeDeckCategory = "INTERACTIVE KAWAII"
                val chassisDark = Color(0xFF1F1228)
                val titleBg = Color(0xFF881337)
                val activeBg = Color(0xFFE11D48)
                currentPalette = UltraAmpSkinPalette(
                    bgOuter = Color(0xFF130B1A),
                    chassisDark = chassisDark,
                    chassisMid = Color(0xFF2D193B),
                    buttonFace = Color(0xFF3E2252),
                    bevelLight = Color(0xFFFF85B3),
                    bevelDark = Color(0xFF110917),
                    titleBarActive = titleBg,
                    titleBarGold = ensureContrast(Color(0xFFFFE4F0), titleBg, 7.0f),
                    lcdBlack = Color(0xFF180E22),
                    neonGreen = ensureContrast(Color(0xFF4ADE80), chassisDark, 4.8f),
                    dimGreen = ensureContrast(Color(0xFFFFB8D2), chassisDark, 4.6f),
                    playlistText = ensureContrast(Color(0xFFFFF5FA), Color(0xFF180E22), 7.0f),
                    playlistActiveBg = activeBg,
                    playlistActiveText = bestOnColor(activeBg),
                    amberPeak = Color(0xFFF59E0B),
                    redPeak = Color(0xFFFF2E63),
                    ledOff = Color(0xFF432A54)
                )
            }
            FullSkinMode.KEROPPI_POND -> {
                isLiveSkin = false
                activeDeckFont = PondGardenFont
                activeDialogCornerRadius = 26.dp
                activeDeckName = "Pond Garden"
                activeDeckCategory = "BOTANICAL"
                val chassisDark = Color(0xFFEFE6CE)
                val chassisMid = Color(0xFFF9F3E1)
                val lcdBg = Color(0xFFFAF5E8)
                val titleBg = Color(0xFF7A4B24)
                val activeBg = Color(0xFF2E6F3A)
                currentPalette = UltraAmpSkinPalette(
                    bgOuter = Color(0xFFDFE5CB),
                    chassisDark = chassisDark,
                    chassisMid = chassisMid,
                    buttonFace = Color(0xFFE7D8B6),
                    bevelLight = Color(0xFF9C6B3B),
                    bevelDark = Color(0xFF5A3517),
                    titleBarActive = titleBg,
                    titleBarGold = ensureContrast(Color(0xFFFFF8E1), titleBg, 6.5f),
                    lcdBlack = lcdBg,
                    neonGreen = ensureContrast(Color(0xFF2E6F3A), chassisDark, 4.8f),
                    dimGreen = ensureContrast(Color(0xFF5A3E24), chassisDark, 4.8f),
                    playlistText = ensureContrast(Color(0xFF2A1E14), lcdBg, 7.0f),
                    playlistActiveBg = activeBg,
                    playlistActiveText = bestOnColor(activeBg),
                    amberPeak = Color(0xFF0284C7),
                    redPeak = Color(0xFFD9264E),
                    ledOff = Color(0xFFB3DFB6)
                )
            }
            FullSkinMode.WARP_CORE_ENGINEERING -> {
                isLiveSkin = false
                activeDeckFont = WarpCoreFont
                activeDeckName = "USS Resonance Warp Core"
                activeDeckCategory = "SCI-FI"
                val chassisDark = Color(0xFF08101B)
                val titleBg = Color(0xFF14263B)
                val activeBg = Color(0xFF134B6E)
                currentPalette = UltraAmpSkinPalette(
                    bgOuter = Color(0xFF04070D),
                    chassisDark = chassisDark,
                    chassisMid = Color(0xFF112134),
                    buttonFace = Color(0xFF182D45),
                    bevelLight = Color(0xFF4AD2FF),
                    bevelDark = Color(0xFF050A12),
                    titleBarActive = titleBg,
                    titleBarGold = ensureContrast(Color(0xFFFFBC52), titleBg, 7.0f),
                    lcdBlack = Color(0xFF0B1624),
                    neonGreen = ensureContrast(Color(0xFF4AD2FF), chassisDark, 7.0f),
                    dimGreen = ensureContrast(Color(0xFF96B5CE), chassisDark, 4.8f),
                    playlistText = ensureContrast(Color(0xFFE6FAFF), Color(0xFF0B1624), 7.0f),
                    playlistActiveBg = activeBg,
                    playlistActiveText = bestOnColor(activeBg),
                    amberPeak = Color(0xFFE89E2C),
                    redPeak = Color(0xFFFF6B6B),
                    ledOff = Color(0xFF162A40)
                )
            }
            else -> Unit
        }
    }

    fun applyRemoteDeckPalette(spec: RemotePlayerPackSpec) {
        val pal = spec.palette
        val sTop = pal.shellTop.toComposeColor()
        val sMid = pal.shellMid.toComposeColor()
        val sBot = pal.shellBottom.toComposeColor()
        val border = pal.borderAccent.toComposeColor()
        val primary = pal.primaryAccent.toComposeColor()
        val secondary = pal.secondaryAccent.toComposeColor()
        val screen = pal.screenBg.toComposeColor()
        val txtPri = pal.textPrimary.toComposeColor()
        val txtSec = pal.textSecondary.toComposeColor()

        isLiveSkin = false
        activeDeckName = spec.name
        activeDeckCategory = spec.category

        currentPalette = if (pal.lightMode) {
            val cDark = mixColor(sTop, sMid, 0.35f)
            val cMid = sTop
            val btnFace = mixColor(sTop, border, 0.20f)
            val titleBg = primary
            val lcdBg = mixColor(sTop, Color.White, 0.48f)
            val activeBg = primary
            UltraAmpSkinPalette(
                bgOuter = sBot,
                chassisDark = cDark,
                chassisMid = cMid,
                buttonFace = btnFace,
                bevelLight = mixColor(border, Color.White, 0.25f),
                bevelDark = mixColor(border, Color(0xFF102418), 0.42f),
                titleBarActive = titleBg,
                titleBarGold = bestOnColor(titleBg),
                lcdBlack = lcdBg,
                neonGreen = ensureContrast(primary, cDark, 4.6f),
                dimGreen = ensureContrast(txtSec, cDark, 4.6f),
                playlistText = ensureContrast(txtPri, lcdBg, 7.0f),
                playlistActiveBg = activeBg,
                playlistActiveText = bestOnColor(activeBg),
                amberPeak = ensureContrast(secondary, cDark, 3.5f),
                redPeak = ensureContrast(primary, cDark, 4.5f),
                ledOff = mixColor(sMid, border, 0.28f)
            )
        } else {
            val cDark = sMid
            val cMid = sTop
            val titleBg = mixColor(sTop, primary, 0.42f)
            val activeBg = mixColor(primary, sTop, 0.35f)
            UltraAmpSkinPalette(
                bgOuter = sBot,
                chassisDark = cDark,
                chassisMid = cMid,
                buttonFace = mixColor(sTop, border, 0.24f),
                bevelLight = border,
                bevelDark = mixColor(sBot, Color.Black, 0.45f),
                titleBarActive = titleBg,
                titleBarGold = ensureContrast(secondary, titleBg, 4.8f),
                lcdBlack = screen,
                neonGreen = ensureContrast(primary, cDark, 4.6f),
                dimGreen = ensureContrast(txtSec, cDark, 4.6f),
                playlistText = ensureContrast(txtPri, screen, 7.0f),
                playlistActiveBg = activeBg,
                playlistActiveText = bestOnColor(activeBg),
                amberPeak = secondary,
                redPeak = primary,
                ledOff = mixColor(screen, sMid, 0.35f)
            )
        }
    }
}

fun Modifier.ultraAmpLiveTitleBackground(): Modifier = this.drawBehind {
    if (UltraAmpColors.isLiveSkin) {
        val phase = UltraAmpColors.livePhase
        val shiftX = size.width * 0.35f * sin(phase * 2f * PI.toFloat())
        val colors = UltraAmpColors.liveGradientColors(UltraAmpColors.liveEffectId, phase, isTitleBar = true)
        drawRect(
            brush = Brush.linearGradient(
                colors = colors,
                start = Offset(-shiftX, 0f),
                end = Offset(size.width - shiftX, size.height)
            )
        )
    } else {
        drawRect(color = UltraAmpColors.TitleBarActive)
    }
}

fun Modifier.ultraAmpLiveChassisBackground(outer: Boolean = false): Modifier = this.drawBehind {
    if (UltraAmpColors.isLiveSkin) {
        val phase = UltraAmpColors.livePhase
        val shift = size.height * 0.25f * sin(phase * 2f * PI.toFloat())
        val colors = UltraAmpColors.liveGradientColors(UltraAmpColors.liveEffectId, phase, isTitleBar = false)
        val darkened = if (outer) colors.map { it.copy(alpha = 0.72f) } else colors
        drawRect(color = if (outer) UltraAmpColors.BgOuter else UltraAmpColors.ChassisDark)
        drawRect(
            brush = Brush.linearGradient(
                colors = darkened,
                start = Offset(0f, -shift),
                end = Offset(size.width, size.height - shift)
            )
        )
    } else {
        drawRect(color = if (outer) UltraAmpColors.BgOuter else UltraAmpColors.ChassisDark)
    }
}

fun Modifier.ultraAmpBevel(
    recessed: Boolean = false,
    strokeWidth: Dp = 1.5.dp
): Modifier = this.drawBehind {
    val w = strokeWidth.toPx()
    val topLeft = if (recessed) UltraAmpColors.BevelDark else UltraAmpColors.BevelLight
    val bottomRight = if (recessed) UltraAmpColors.BevelLight else UltraAmpColors.BevelDark

    // Top & Left
    drawLine(topLeft, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = w)
    drawLine(topLeft, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = w)
    // Bottom & Right
    drawLine(bottomRight, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = w)
    drawLine(bottomRight, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = w)
}


fun Modifier.ultraAmpDialogSurface(bg: Color = UltraAmpColors.ChassisMid): Modifier {
    val r = UltraAmpColors.activeDialogCornerRadius
    val shape = RoundedCornerShape(r)
    return if (r >= 14.dp) {
        this
            .clip(shape)
            .background(bg)
            .border(2.4.dp, UltraAmpColors.BevelLight, shape)
    } else {
        this
            .clip(shape)
            .background(bg)
            .ultraAmpBevel(recessed = false)
    }
}

fun Modifier.ultraAmpDialogHeaderBar(): Modifier {
    val r = (UltraAmpColors.activeDialogCornerRadius - 10.dp).coerceAtLeast(4.dp)
    return this.clip(RoundedCornerShape(r))
}

object UltraAmpHaptics {
    @Volatile
    var enabled: Boolean = true

    fun tap(view: View) {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun tick(view: View) {
        if (!enabled) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

@Composable
fun UltraAmpButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    fontSize: TextUnit = 12.sp,
    contentDescriptionText: String = label
) {
    val view = LocalView.current
    val btnBg = if (active) UltraAmpColors.TitleBarActive else UltraAmpColors.ButtonFace
    val labelColor = if (active) {
        UltraAmpColors.ensureContrast(UltraAmpColors.TitleBarGold, btnBg, 7.0f)
    } else {
        UltraAmpColors.bestOnColor(btnBg)
    }
    Box(
        modifier = modifier
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Button
            }
            .background(btnBg)
            .ultraAmpBevel(recessed = active)
            .clickable {
                UltraAmpHaptics.tap(view)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = labelColor,
            fontFamily = UltraAmpColors.activeDeckFont,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            maxLines = 1
        )
    }
}

@Composable
fun UltraAmpCheckboxToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    fontSize: TextUnit = 10.sp
) {
    val view = LocalView.current
    val r = if (UltraAmpColors.activeDialogCornerRadius >= 14.dp) 14.dp else 6.dp
    val shape = RoundedCornerShape(r)
    val rowBg = if (checked) UltraAmpColors.SurfaceCard else UltraAmpColors.ButtonFace.copy(alpha = 0.72f)
    val rowBorder = if (checked) UltraAmpColors.TitleBarActive else UltraAmpColors.BevelLight.copy(alpha = 0.75f)
    val textColor = UltraAmpColors.bestOnColor(rowBg)
    val subColor = UltraAmpColors.ensureContrast(UltraAmpColors.TextSecondary, rowBg, 5.0f)
    val boxBg = if (checked) UltraAmpColors.TitleBarActive else UltraAmpColors.LcdBlack
    val boxBorder = if (checked) UltraAmpColors.TitleBarActive else UltraAmpColors.BevelDark
    val checkColor = UltraAmpColors.bestOnColor(boxBg)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rowBg)
            .border(if (checked) 1.6.dp else 1.1.dp, rowBorder, shape)
            .clickable {
                UltraAmpHaptics.tap(view)
                onCheckedChange()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(boxBg)
                .border(1.6.dp, boxBorder, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Text(
                    text = "✓",
                    color = checkColor,
                    fontFamily = UltraAmpColors.activeDeckFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }
        }
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = textColor,
                fontFamily = UltraAmpColors.activeDeckFont,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = subColor,
                    fontFamily = UltraAmpColors.activeDeckFont,
                    fontSize = 8.5.sp
                )
            }
        }
    }
}
