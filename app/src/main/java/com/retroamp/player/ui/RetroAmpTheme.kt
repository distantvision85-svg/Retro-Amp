package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class RetroAmpSkinPalette(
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

object RetroAmpColors {

    private val skins: List<RetroAmpSkinPalette> = listOf(
        // 0: CLASSIC RETRO-AMP
        RetroAmpSkinPalette(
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
        RetroAmpSkinPalette(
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
        RetroAmpSkinPalette(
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
        RetroAmpSkinPalette(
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
        RetroAmpSkinPalette(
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

    fun applySkin(skinId: Int) {
        currentPalette = skins[skinId.coerceIn(0, skins.lastIndex)]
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
}

fun Modifier.retroAmpBevel(
    recessed: Boolean = false,
    strokeWidth: Dp = 1.5.dp
): Modifier = this.drawBehind {
    val w = strokeWidth.toPx()
    val topLeft = if (recessed) RetroAmpColors.BevelDark else RetroAmpColors.BevelLight
    val bottomRight = if (recessed) RetroAmpColors.BevelLight else RetroAmpColors.BevelDark

    // Top & Left
    drawLine(topLeft, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = w)
    drawLine(topLeft, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = w)
    // Bottom & Right
    drawLine(bottomRight, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = w)
    drawLine(bottomRight, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = w)
}

@Composable
fun RetroAmpButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    fontSize: TextUnit = 12.sp
) {
    Box(
        modifier = modifier
            .background(if (active) RetroAmpColors.TitleBarActive else RetroAmpColors.ButtonFace)
            .retroAmpBevel(recessed = active)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) RetroAmpColors.NeonGreen else Color(0xFFE0E5F5),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            maxLines = 1
        )
    }
}
