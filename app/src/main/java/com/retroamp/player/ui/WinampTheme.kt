package com.retroamp.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

object WinampColors {
    val BgOuter = Color(0xFF14161E)
    val ChassisDark = Color(0xFF232533)
    val ChassisMid = Color(0xFF34384B)
    val ButtonFace = Color(0xFF42475E)
    val BevelLight = Color(0xFF6B718F)
    val BevelDark = Color(0xFF12141C)
    val TitleBarActive = Color(0xFF273968)
    val TitleBarGold = Color(0xFFD9C06C)
    val LcdBlack = Color(0xFF000000)
    val NeonGreen = Color(0xFF00FF41)
    val DimGreen = Color(0xFF0E5E24)
    val PlaylistText = Color(0xFF00D639)
    val PlaylistActiveBg = Color(0xFF0000A8)
    val PlaylistActiveText = Color(0xFFFFFFFF)
    val AmberPeak = Color(0xFFFFD600)
    val RedPeak = Color(0xFFFF3D00)
    val LedOff = Color(0xFF1F2B21)
}

fun Modifier.winampBevel(
    recessed: Boolean = false,
    strokeWidth: Dp = 1.5.dp
): Modifier = this.drawBehind {
    val w = strokeWidth.toPx()
    val topLeft = if (recessed) WinampColors.BevelDark else WinampColors.BevelLight
    val bottomRight = if (recessed) WinampColors.BevelLight else WinampColors.BevelDark

    // Top & Left
    drawLine(topLeft, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = w)
    drawLine(topLeft, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = w)
    // Bottom & Right
    drawLine(bottomRight, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = w)
    drawLine(bottomRight, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = w)
}

@Composable
fun WinampButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    fontSize: TextUnit = 12.sp
) {
    Box(
        modifier = modifier
            .background(if (active) WinampColors.TitleBarActive else WinampColors.ButtonFace)
            .winampBevel(recessed = active)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) WinampColors.NeonGreen else Color(0xFFE0E5F5),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            maxLines = 1
        )
    }
}
