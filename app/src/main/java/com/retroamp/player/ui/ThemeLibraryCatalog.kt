package com.retroamp.player.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

data class ThemeLibraryEntry(
    val id: Int,
    val conceptNumber: Int,
    val category: String,
    val name: String,
    val palette: UltraAmpSkinPalette
)

object ThemeLibraryCatalog {

    val categories: List<String> = listOf(
        "CYBERPUNK",
        "SPARTAN HUD",
        "DIGITAL RAIN",
        "ATOMPUNK",
        "RETRO PC",
        "BOW-KITTY",
        "JESTER PUNK",
        "FROG POND",
        "BLACK CAT",
        "CLOUD PUP",
        "CITYSCAPES",
        "JUNGLE RUINS",
        "STARSHIP TECH"
    )

    private fun makePalette(
        bg: Long,
        chassis: Long,
        button: Long,
        title: Long,
        titleText: Long,
        lcd: Long,
        accent: Long,
        amber: Long,
        red: Long,
        lightMode: Boolean = false
    ): UltraAmpSkinPalette {
        val bgColor = Color(bg)
        val chassisDark = Color(chassis)
        val buttonColor = Color(button)
        val chassisMid = lerp(chassisDark, buttonColor, 0.5f)
        val bevelLight = if (lightMode) Color(0xFFFFFFFF) else lerp(buttonColor, Color.White, 0.28f)
        val bevelDark = if (lightMode) lerp(chassisDark, Color.Black, 0.28f) else lerp(bgColor, Color.Black, 0.45f)
        val titleColor = Color(title)
        val lcdColor = Color(lcd)
        val accentColor = Color(accent)
        val dimAccent = lerp(accentColor, lcdColor, 0.58f)
        val playlistText = if (lightMode) lerp(accentColor, Color.Black, 0.35f) else lerp(accentColor, Color.White, 0.12f)
        val activeText = if ((0.299f * titleColor.red + 0.587f * titleColor.green + 0.114f * titleColor.blue) > 0.58f) {
            Color(0xFF141824)
        } else {
            Color(0xFFFFFFFF)
        }
        val ledOff = lerp(chassisDark, lcdColor, 0.35f)
        return UltraAmpSkinPalette(
            bgOuter = bgColor,
            chassisDark = chassisDark,
            chassisMid = chassisMid,
            buttonFace = buttonColor,
            bevelLight = bevelLight,
            bevelDark = bevelDark,
            titleBarActive = titleColor,
            titleBarGold = Color(titleText),
            lcdBlack = lcdColor,
            neonGreen = accentColor,
            dimGreen = dimAccent,
            playlistText = playlistText,
            playlistActiveBg = titleColor,
            playlistActiveText = activeText,
            amberPeak = Color(amber),
            redPeak = Color(red),
            ledOff = ledOff
        )
    }

    val entries: List<ThemeLibraryEntry> = listOf(
        // === CYBERPUNK / HI-FI (1-7) ===
        ThemeLibraryEntry(7, 1, "CYBERPUNK", "NEON CYBERDECK", makePalette(
            0xFF0A0814, 0xFF161129, 0xFF281F47, 0xFF6B148C, 0xFF7DF9FF, 0xFF05030A, 0xFF00F0FF, 0xFFFF2A85, 0xFFFFEA00
        )),
        ThemeLibraryEntry(8, 2, "CYBERPUNK", "TACTICAL PHOSPHOR", makePalette(
            0xFF0A100B, 0xFF152017, 0xFF233627, 0xFF1E4D2B, 0xFFA7FF83, 0xFF040805, 0xFF4BFF7A, 0xFFFFD166, 0xFFFF5252
        )),
        ThemeLibraryEntry(9, 3, "CYBERPUNK", "GHOST GLASS OLED", makePalette(
            0xFF05070B, 0xFF0F141D, 0xFF1C2536, 0xFF24344D, 0xFFE2F1FF, 0xFF020408, 0xFF8BE9FD, 0xFFB388FF, 0xFFFF6E91
        )),
        ThemeLibraryEntry(10, 4, "CYBERPUNK", "SOLAR MECHA MK-IV", makePalette(
            0xFF14110D, 0xFF241E17, 0xFF3A3024, 0xFF9C420E, 0xFFFFE082, 0xFF0A0805, 0xFFFFAB00, 0xFFFF6D00, 0xFFFF3D00
        )),
        ThemeLibraryEntry(11, 5, "CYBERPUNK", "OUTRUN SYNTHWAVE", makePalette(
            0xFF12061F, 0xFF220C38, 0xFF39175C, 0xFF9E1970, 0xFFFFE66D, 0xFF0A0312, 0xFFFF2E97, 0xFF00F5D4, 0xFFFFBE0B
        )),
        ThemeLibraryEntry(12, 6, "CYBERPUNK", "CRIMSON STEALTH", makePalette(
            0xFF0D0607, 0xFF1C0C0F, 0xFF2E1419, 0xFF6E0E1E, 0xFFFF9AA2, 0xFF070203, 0xFFFF2A44, 0xFFFF9100, 0xFFFFFFFF
        )),
        ThemeLibraryEntry(13, 7, "CYBERPUNK", "CHROME Y2K LIQUID", makePalette(
            0xFF1B2029, 0xFF2B3240, 0xFF495469, 0xFF5D6D8A, 0xFFF2F7FF, 0xFF0B0F17, 0xFF9BE7FF, 0xFFC5CAE9, 0xFFFF80AB
        )),

        // === SPARTAN HUD (8-17) ===
        ThemeLibraryEntry(14, 8, "SPARTAN HUD", "MJOLNIR VISOR", makePalette(
            0xFF0F140E, 0xFF1F2A1D, 0xFF31422E, 0xFF8C6214, 0xFFFFE082, 0xFF070B06, 0xFFFFC107, 0xFF4FC3F7, 0xFFFF5252
        )),
        ThemeLibraryEntry(15, 9, "SPARTAN HUD", "FIELD DATAPAD", makePalette(
            0xFF111619, 0xFF1E262B, 0xFF2F3B42, 0xFF2E5C46, 0xFFB9F6CA, 0xFF080C0E, 0xFF69F0AE, 0xFFFFD54F, 0xFFFF6E40
        )),
        ThemeLibraryEntry(16, 10, "SPARTAN HUD", "AI HOLOGRAM CORE", makePalette(
            0xFF080A1C, 0xFF121738, 0xFF1F285C, 0xFF2C4CC7, 0xFFA6E3FF, 0xFF040612, 0xFF5CE1E6, 0xFFB388FF, 0xFFFF4081
        )),
        ThemeLibraryEntry(17, 11, "SPARTAN HUD", "FORERUNNER MONOLITH", makePalette(
            0xFF101318, 0xFF1E232C, 0xFF303847, 0xFF1B6CA8, 0xFFE0F7FA, 0xFF080A0E, 0xFF40C4FF, 0xFFFFAB40, 0xFFFF5252
        )),
        ThemeLibraryEntry(18, 12, "SPARTAN HUD", "DROP-OPS VISOR", makePalette(
            0xFF0C0F14, 0xFF171D26, 0xFF252F3D, 0xFF3A495E, 0xFFFFD740, 0xFF06080B, 0xFFFFC400, 0xFF64B5F6, 0xFFFF5252
        )),
        ThemeLibraryEntry(19, 13, "SPARTAN HUD", "PLASMA SHELL", makePalette(
            0xFF11081F, 0xFF21103B, 0xFF341A5C, 0xFF6A1B9A, 0xFF80D8FF, 0xFF090412, 0xFFE040FB, 0xFF40C4FF, 0xFFFF4081
        )),
        ThemeLibraryEntry(20, 14, "SPARTAN HUD", "WARLORD FORGE", makePalette(
            0xFF170B08, 0xFF29140E, 0xFF422118, 0xFF8C2318, 0xFFFFCC80, 0xFF0D0503, 0xFFFF5722, 0xFFFFB300, 0xFFFF1744
        )),
        ThemeLibraryEntry(21, 15, "SPARTAN HUD", "ORBITAL BRIDGE", makePalette(
            0xFF0A111A, 0xFF142130, 0xFF22364F, 0xFF1D4E89, 0xFFB3E5FC, 0xFF050A10, 0xFF29B6F6, 0xFFFFCA28, 0xFFFF5252
        )),
        ThemeLibraryEntry(22, 16, "SPARTAN HUD", "SENTINEL GOLD", makePalette(
            0xFF14110A, 0xFF262013, 0xFF3D331E, 0xFF9E7B19, 0xFFFFF59D, 0xFF0A0804, 0xFFFFD54F, 0xFF4FC3F7, 0xFFFF7043
        )),
        ThemeLibraryEntry(23, 17, "SPARTAN HUD", "CRYO-DECK SPACE", makePalette(
            0xFF071117, 0xFF10222E, 0xFF1B384A, 0xFF1A6582, 0xFFE0F7FA, 0xFF030A0E, 0xFF84FFFF, 0xFF80D8FF, 0xFFFF6E40
        )),

        // === DIGITAL RAIN (18-27) ===
        ThemeLibraryEntry(24, 18, "DIGITAL RAIN", "DIGITAL RAIN", makePalette(
            0xFF030A04, 0xFF09170B, 0xFF122B16, 0xFF0E4F1D, 0xFF9EFFB3, 0xFF010502, 0xFF00FF41, 0xFFAEEA00, 0xFFFF6D00
        )),
        ThemeLibraryEntry(25, 19, "DIGITAL RAIN", "OPERATOR CONSOLE", makePalette(
            0xFF090D0A, 0xFF141C16, 0xFF223026, 0xFF264D32, 0xFFC8E6C9, 0xFF040805, 0xFF39FF14, 0xFFFFD740, 0xFFFF5252
        )),
        ThemeLibraryEntry(26, 20, "DIGITAL RAIN", "MAINFRAME CORE", makePalette(
            0xFF0A1014, 0xFF142026, 0xFF223640, 0xFF1B5E63, 0xFFA7FFEB, 0xFF04080A, 0xFF1DE9B6, 0xFFFFAB40, 0xFFFF5252
        )),
        ThemeLibraryEntry(27, 21, "DIGITAL RAIN", "DUAL-CORE PILL", makePalette(
            0xFF0C0A14, 0xFF191529, 0xFF292242, 0xFF8E1537, 0xFF80D8FF, 0xFF06050A, 0xFF00B0FF, 0xFFFF1744, 0xFFFFD740
        )),
        ThemeLibraryEntry(28, 22, "DIGITAL RAIN", "CONSTRUCT WHITE", makePalette(
            0xFFE6ECEF, 0xFFF4F7F9, 0xFFDCE4EA, 0xFF263238, 0xFFFFFFFF, 0xFF10161A, 0xFF00C853, 0xFF00B0FF, 0xFFFF1744, lightMode = true
        )),
        ThemeLibraryEntry(29, 23, "DIGITAL RAIN", "MACHINE SENTINEL", makePalette(
            0xFF0D0B0C, 0xFF1C1719, 0xFF2E2629, 0xFF6B141F, 0xFFFF8A80, 0xFF060405, 0xFFFF1744, 0xFFFF9100, 0xFF00E676
        )),
        ThemeLibraryEntry(30, 24, "DIGITAL RAIN", "CODE WIREFRAME", makePalette(
            0xFF020804, 0xFF07140B, 0xFF0F2616, 0xFF0A5C28, 0xFFB9F6CA, 0xFF000402, 0xFF00E676, 0xFF64FFDA, 0xFFFFAB00
        )),
        ThemeLibraryEntry(31, 25, "DIGITAL RAIN", "AGENT GLASS NOIR", makePalette(
            0xFF0B0D0E, 0xFF171C1E, 0xFF262E32, 0xFF37474F, 0xFFCFD8DC, 0xFF050708, 0xFF69F0AE, 0xFFB0BEC5, 0xFFFF5252
        )),
        ThemeLibraryEntry(32, 26, "DIGITAL RAIN", "1999 GREEN LCD", makePalette(
            0xFF131A12, 0xFF212E1F, 0xFF334730, 0xFF425E3D, 0xFFDCEDC8, 0xFF0D170C, 0xFF8BC34A, 0xFFCDDC39, 0xFFFF7043
        )),
        ThemeLibraryEntry(33, 27, "DIGITAL RAIN", "SOURCE GOLD CODE", makePalette(
            0xFF120E04, 0xFF211A08, 0xFF382C0E, 0xFF8C6D14, 0xFFFFF9C4, 0xFF0A0802, 0xFFFFD600, 0xFFFFAB00, 0xFFFF6D00
        )),

        // === ATOMPUNK (28-37) ===
        ThemeLibraryEntry(34, 28, "ATOMPUNK", "ATOMIC TERMINAL", makePalette(
            0xFF09120A, 0xFF132415, 0xFF1E3821, 0xFF265C2B, 0xFFB9F6CA, 0xFF040A05, 0xFF3CFF64, 0xFFFFEA00, 0xFFFF5252
        )),
        ThemeLibraryEntry(35, 29, "ATOMPUNK", "MOJAVE AMBER", makePalette(
            0xFF140E06, 0xFF261A0C, 0xFF3D2A14, 0xFF8A520B, 0xFFFFE082, 0xFF0B0702, 0xFFFFB300, 0xFFFF6F00, 0xFFFF3D00
        )),
        ThemeLibraryEntry(36, 30, "ATOMPUNK", "VAULT BLUE & GOLD", makePalette(
            0xFF0A1424, 0xFF132642, 0xFF1E3B66, 0xFF1565C0, 0xFFFFD54F, 0xFF050B14, 0xFFFFCA28, 0xFF42A5F5, 0xFFFF5252
        )),
        ThemeLibraryEntry(37, 31, "ATOMPUNK", "POWER ARMOR HUD", makePalette(
            0xFF171410, 0xFF29231C, 0xFF40372C, 0xFF7D5A1C, 0xFFFFE082, 0xFF0C0A07, 0xFFFFAB00, 0xFFFF6D00, 0xFFFF1744
        )),
        ThemeLibraryEntry(38, 32, "ATOMPUNK", "WASTELAND TUBE", makePalette(
            0xFF1A120B, 0xFF2E1F13, 0xFF47311E, 0xFF7A4419, 0xFFFFE0B2, 0xFF0F0905, 0xFFFFA726, 0xFFFFCC80, 0xFFFF5722
        )),
        ThemeLibraryEntry(39, 33, "ATOMPUNK", "ROCKET JUKEBOX", makePalette(
            0xFF12181A, 0xFF1F2B2E, 0xFF2E4247, 0xFFC62828, 0xFFFFF3E0, 0xFF090F12, 0xFF26C6DA, 0xFFFFCA28, 0xFFFF5252
        )),
        ThemeLibraryEntry(40, 34, "ATOMPUNK", "STEALTH BUNKER", makePalette(
            0xFF0D0F12, 0xFF191D24, 0xFF292F3B, 0xFF3E4A5C, 0xFFE0E6ED, 0xFF07090B, 0xFF78909C, 0xFFFFB300, 0xFFFF3D00
        )),
        ThemeLibraryEntry(41, 35, "ATOMPUNK", "SYNTH LAB WHITE", makePalette(
            0xFFE8EEF2, 0xFFF5F8FA, 0xFFD9E3EA, 0xFF0288D1, 0xFFFFFFFF, 0xFF0E1B24, 0xFF00B0FF, 0xFF26C6DA, 0xFFFF5252, lightMode = true
        )),
        ThemeLibraryEntry(42, 36, "ATOMPUNK", "STEEL BULKHEAD", makePalette(
            0xFF141619, 0xFF24282E, 0xFF383E47, 0xFF546E7A, 0xFFFFCC80, 0xFF0A0C0E, 0xFFFF9800, 0xFFFFCA28, 0xFFFF5252
        )),
        ThemeLibraryEntry(43, 37, "ATOMPUNK", "VINTAGE CRT TERM", makePalette(
            0xFF0C140E, 0xFF18261B, 0xFF263B2B, 0xFF2E6B3E, 0xFFC8E6C9, 0xFF050D07, 0xFF69F0AE, 0xFFFFD54F, 0xFFFF6E40
        )),

        // === RETRO PC (38-47) ===
        ThemeLibraryEntry(44, 38, "RETRO PC", "SYSTEM 7 CLASSIC", makePalette(
            0xFFD6D6D6, 0xFFEAEAEA, 0xFFCFCFCF, 0xFF3B3B3B, 0xFFFFFFFF, 0xFF141414, 0xFF2979FF, 0xFF00C853, 0xFFFF1744, lightMode = true
        )),
        ThemeLibraryEntry(45, 39, "RETRO PC", "WIN 95 CHROME", makePalette(
            0xFF008080, 0xFFC0C0C0, 0xFFD4D0C8, 0xFF000080, 0xFFFFFFFF, 0xFF000000, 0xFF00FF00, 0xFFFFFF00, 0xFFFF0000, lightMode = true
        )),
        ThemeLibraryEntry(46, 40, "RETRO PC", "C64 BASIC BLUE", makePalette(
            0xFF201D5E, 0xFF352879, 0xFF4B3FA3, 0xFF6C5EB5, 0xFFDCD8FF, 0xFF241B66, 0xFF70A4B2, 0xFFB8C76F, 0xFF9A6759
        )),
        ThemeLibraryEntry(47, 41, "RETRO PC", "WORKBENCH 1.3", makePalette(
            0xFF003B7A, 0xFF0055AA, 0xFF1970C7, 0xFFFF8800, 0xFF000000, 0xFF00244D, 0xFFFFFFFF, 0xFFFF8800, 0xFFFF3D00
        )),
        ThemeLibraryEntry(48, 42, "RETRO PC", "DOS TURBO TUI", makePalette(
            0xFF000066, 0xFF000088, 0xFF003399, 0xFF00AAAA, 0xFFFFFF55, 0xFF000044, 0xFFFFFF55, 0xFF55FFFF, 0xFFFF5555
        )),
        ThemeLibraryEntry(49, 43, "RETRO PC", "IBM 5151 GREEN", makePalette(
            0xFF060E07, 0xFF0F1F11, 0xFF19331C, 0xFF1B5E20, 0xFFA5D6A7, 0xFF020803, 0xFF33FF33, 0xFF76FF03, 0xFFFF6E40
        )),
        ThemeLibraryEntry(50, 44, "RETRO PC", "NEXTSTEP 1989", makePalette(
            0xFF2B2B2B, 0xFF424242, 0xFF595959, 0xFF1A1A1A, 0xFFEEEEEE, 0xFF0D0D0D, 0xFFBDBDBD, 0xFFFFD54F, 0xFFFF5252
        )),
        ThemeLibraryEntry(51, 45, "RETRO PC", "IRIX INDIGO 1993", makePalette(
            0xFF1E1A36, 0xFF2E2952, 0xFF443E73, 0xFF3949AB, 0xFFE8EAF6, 0xFF121024, 0xFF4DD0E1, 0xFFFFCA28, 0xFFFF5252
        )),
        ThemeLibraryEntry(52, 46, "RETRO PC", "HERCULES AMBER", makePalette(
            0xFF120C03, 0xFF211606, 0xFF36240B, 0xFF784B00, 0xFFFFE082, 0xFF0A0601, 0xFFFFAA00, 0xFFFFD600, 0xFFFF3D00
        )),
        ThemeLibraryEntry(53, 47, "RETRO PC", "APPLE IIE BEIGE", makePalette(
            0xFFC7BEA8, 0xFFDDD5C0, 0xFFC4B99E, 0xFF388E3C, 0xFFFFFFFF, 0xFF0A140A, 0xFF64DD17, 0xFFFFAB00, 0xFFD50000, lightMode = true
        )),

        // === BOW-KITTY (48-57) ===
        ThemeLibraryEntry(54, 48, "BOW-KITTY", "CLASSIC BOW-KITTY", makePalette(
            0xFFFFEEF4, 0xFFFFF7FA, 0xFFFFD6E6, 0xFFE91E63, 0xFFFFFFFF, 0xFF240B16, 0xFFFF4081, 0xFFFFCA28, 0xFFFF1744, lightMode = true
        )),
        ThemeLibraryEntry(55, 49, "BOW-KITTY", "CYBER HARAJUKU", makePalette(
            0xFF17081C, 0xFF290F33, 0xFF401850, 0xFFD81B60, 0xFFFFE4F2, 0xFF0D0412, 0xFFFF4081, 0xFF18FFFF, 0xFFFFEA00
        )),
        ThemeLibraryEntry(56, 50, "BOW-KITTY", "Y2K PINK SHELL", makePalette(
            0xFF2B1224, 0xFF421C38, 0xFF612B53, 0xFFEC407A, 0xFFFFFFFF, 0xFF1A0916, 0xFFFF80AB, 0xFF80D8FF, 0xFFFF4081
        )),
        ThemeLibraryEntry(57, 51, "BOW-KITTY", "STRAWBERRY MILK", makePalette(
            0xFFFFF3EC, 0xFFFFFAF7, 0xFFFADBD8, 0xFFD9778A, 0xFFFFFFFF, 0xFF2E1A1E, 0xFFF06292, 0xFFFFCC80, 0xFFE53935, lightMode = true
        )),
        ThemeLibraryEntry(58, 52, "BOW-KITTY", "GOTHIC PUNK-KITTY", makePalette(
            0xFF0D090E, 0xFF1C131F, 0xFF2E2033, 0xFFC2185B, 0xFFFFC1E3, 0xFF070408, 0xFFFF2E7E, 0xFFEA80FC, 0xFFFFFFFF
        )),
        ThemeLibraryEntry(59, 53, "BOW-KITTY", "8-BIT KAWAII", makePalette(
            0xFFFFE4F0, 0xFFFFF0F7, 0xFFFFC1DC, 0xFFFF4081, 0xFFFFFFFF, 0xFF290E1D, 0xFFFF80AB, 0xFFFFD54F, 0xFF7C4DFF, lightMode = true
        )),
        ThemeLibraryEntry(60, 54, "BOW-KITTY", "DREAMY PASTEL SKY", makePalette(
            0xFFEAF4FF, 0xFFF5FAFF, 0xFFD6E9FF, 0xFFF48FB1, 0xFFFFFFFF, 0xFF162233, 0xFF64B5F6, 0xFFFF80AB, 0xFFFFD54F, lightMode = true
        )),
        ThemeLibraryEntry(61, 55, "BOW-KITTY", "ROSE-GOLD LUXURY", makePalette(
            0xFF1F1418, 0xFF332127, 0xFF4D333C, 0xFFB56E7C, 0xFFFFF0F3, 0xFF120B0D, 0xFFF8BBD0, 0xFFFFD180, 0xFFFF5252
        )),
        ThemeLibraryEntry(62, 56, "BOW-KITTY", "STRAWBERRY DINER", makePalette(
            0xFFFFF0F3, 0xFFFFF8FA, 0xFFFFD1DC, 0xFFD32F2F, 0xFFFFFFFF, 0xFF210B0E, 0xFFFF5252, 0xFF26C6DA, 0xFFFFCA28, lightMode = true
        )),
        ThemeLibraryEntry(63, 57, "BOW-KITTY", "HOLO CHROME PINK", makePalette(
            0xFF1D1A26, 0xFF2F2A3D, 0xFF48405E, 0xFFAB47BC, 0xFFF8BBD0, 0xFF100E17, 0xFFFF80AB, 0xFF80D8FF, 0xFFEA80FC
        )),

        // === JESTER PUNK (58-62) ===
        ThemeLibraryEntry(64, 58, "JESTER PUNK", "JESTER PUNK", makePalette(
            0xFF110D17, 0xFF1E1729, 0xFF302542, 0xFF6A1B9A, 0xFFFFC1E3, 0xFF0A070F, 0xFFFF4081, 0xFFCE93D8, 0xFFFF1744
        )),
        ThemeLibraryEntry(65, 59, "JESTER PUNK", "CYBER-GOTH NEON", makePalette(
            0xFF07050D, 0xFF120C1F, 0xFF211638, 0xFF7B1FA2, 0xFFFF80AB, 0xFF040208, 0xFFE040FB, 0xFFFF2E97, 0xFF7C4DFF
        )),
        ThemeLibraryEntry(66, 60, "JESTER PUNK", "VELVET & LACE", makePalette(
            0xFF1A0F1E, 0xFF2B1933, 0xFF42274F, 0xFF8E24AA, 0xFFF8BBD0, 0xFF120A17, 0xFFF48FB1, 0xFFCE93D8, 0xFFFF4081
        )),
        ThemeLibraryEntry(67, 61, "JESTER PUNK", "Y2K SMOKE-PURPLE", makePalette(
            0xFF16111F, 0xFF261E36, 0xFF3D3057, 0xFF5E35B1, 0xFFFFB2DD, 0xFF0D0A14, 0xFFFF4081, 0xFFB388FF, 0xFFEA80FC
        )),
        ThemeLibraryEntry(68, 62, "JESTER PUNK", "PASTEL GOTH 8-BIT", makePalette(
            0xFF141024, 0xFF231C3D, 0xFF372C5E, 0xFF7E57C2, 0xFFFFC1E3, 0xFF0B0817, 0xFFFF80AB, 0xFFB39DDB, 0xFFFF4081
        )),

        // === FROG POND (63-72) ===
        ThemeLibraryEntry(69, 63, "FROG POND", "LILY-PAD CLASSIC", makePalette(
            0xFFE6F7EC, 0xFFF2FCF5, 0xFFC5EBD3, 0xFF2E7D32, 0xFFFFFFFF, 0xFF0B1F11, 0xFF00E676, 0xFFFF5252, 0xFFFFD54F, lightMode = true
        )),
        ThemeLibraryEntry(70, 64, "FROG POND", "RAINY UMBRELLA", makePalette(
            0xFF162426, 0xFF22363A, 0xFF324F54, 0xFF2E7D6F, 0xFFE0F7FA, 0xFF0C1618, 0xFF64FFDA, 0xFF80D8FF, 0xFFAEEA00
        )),
        ThemeLibraryEntry(71, 65, "FROG POND", "8-BIT POND POCKET", makePalette(
            0xFF10241A, 0xFF1C3B2B, 0xFF2C5942, 0xFF4CAF50, 0xFFFFFFFF, 0xFF08140E, 0xFF76FF03, 0xFFFF6E40, 0xFFFF5252
        )),
        ThemeLibraryEntry(72, 66, "FROG POND", "NEON FROG DECK", makePalette(
            0xFF06100A, 0xFF0E2115, 0xFF173623, 0xFF1B5E20, 0xFFB9F6CA, 0xFF030A05, 0xFF00FF66, 0xFFAEEA00, 0xFFFF3D00
        )),
        ThemeLibraryEntry(73, 67, "FROG POND", "MATCHA CAFE", makePalette(
            0xFFF2EFE4, 0xFFFAF8F0, 0xFFE0E6D1, 0xFF557A46, 0xFFFFFFFF, 0xFF1C2918, 0xFF81C784, 0xFFE57373, 0xFFFFB74D, lightMode = true
        )),
        ThemeLibraryEntry(74, 68, "FROG POND", "Y2K LIME SHELL", makePalette(
            0xFF15240E, 0xFF233B17, 0xFF365924, 0xFF558B2F, 0xFFCCFF90, 0xFF0A1406, 0xFF76FF03, 0xFFB2FF59, 0xFFFFEA00
        )),
        ThemeLibraryEntry(75, 69, "FROG POND", "TERRARIUM GLASS", makePalette(
            0xFF0D1A12, 0xFF172B1F, 0xFF244230, 0xFF33691E, 0xFFDCEDC8, 0xFF07100B, 0xFFC6FF00, 0xFF69F0AE, 0xFFFFAB40
        )),
        ThemeLibraryEntry(76, 70, "FROG POND", "90S STRIPED DECK", makePalette(
            0xFF8BC34A, 0xFFA5D66B, 0xFFC5E1A5, 0xFFD32F2F, 0xFFFFFFFF, 0xFF0B2414, 0xFF00E676, 0xFFFFEA00, 0xFFFF5252, lightMode = true
        )),
        ThemeLibraryEntry(77, 71, "FROG POND", "PASTEL MINT CLOUD", makePalette(
            0xFFEBF9F2, 0xFFF5FDF9, 0xFFD4F2E3, 0xFF66BB6A, 0xFFFFFFFF, 0xFF162B22, 0xFF4DD0E1, 0xFFFFD54F, 0xFFF48FB1, lightMode = true
        )),
        ThemeLibraryEntry(78, 72, "FROG POND", "POND FIREFLY", makePalette(
            0xFF09171A, 0xFF11292E, 0xFF1B3F47, 0xFF1B5E5A, 0xFFFFF59D, 0xFF050E10, 0xFF1DE9B6, 0xFFFFD54F, 0xFFFFAB00
        )),

        // === BLACK CAT (73-82) ===
        ThemeLibraryEntry(79, 73, "BLACK CAT", "ESPRESSO KITTY", makePalette(
            0xFF12100E, 0xFF211C18, 0xFF332B24, 0xFF2979A8, 0xFFE1F5FE, 0xFF0A0807, 0xFF4FC3F7, 0xFFFFCC80, 0xFFFF7043
        )),
        ThemeLibraryEntry(80, 74, "BLACK CAT", "MIDNIGHT CAFE", makePalette(
            0xFF1C130E, 0xFF2E2017, 0xFF473224, 0xFF6D4C41, 0xFFFFF3E0, 0xFF120B07, 0xFFFFB74D, 0xFFFFCC80, 0xFFFF7043
        )),
        ThemeLibraryEntry(81, 75, "BLACK CAT", "CYBER-CAT OLED", makePalette(
            0xFF07090D, 0xFF11161F, 0xFF1D2533, 0xFF0277BD, 0xFFB3E5FC, 0xFF030508, 0xFF29B6F6, 0xFFFFAB40, 0xFFFF5252
        )),
        ThemeLibraryEntry(82, 76, "BLACK CAT", "Y2K COCOA SHELL", makePalette(
            0xFF1A140F, 0xFF2B2118, 0xFF423325, 0xFF5D4037, 0xFFB3E5FC, 0xFF0F0B08, 0xFF4FC3F7, 0xFFFFCA28, 0xFFFF8A65
        )),
        ThemeLibraryEntry(83, 77, "BLACK CAT", "8-BIT ALLEY-CAT", makePalette(
            0xFF111214, 0xFF1E2024, 0xFF30333A, 0xFF4E342E, 0xFF81D4FA, 0xFF0A0B0D, 0xFF4FC3F7, 0xFFFFCC80, 0xFFFF7043
        )),
        ThemeLibraryEntry(84, 78, "BLACK CAT", "MINT-CHOCO CREAM", makePalette(
            0xFF1F140E, 0xFF332117, 0xFF4D3324, 0xFF5D4037, 0xFFA7FFEB, 0xFF140C08, 0xFF64FFDA, 0xFF80D8FF, 0xFFFFAB91
        )),
        ThemeLibraryEntry(85, 79, "BLACK CAT", "VINYL NOIR", makePalette(
            0xFF14110E, 0xFF241E19, 0xFF382F27, 0xFF4E342E, 0xFFFFE0B2, 0xFF0A0908, 0xFF4FC3F7, 0xFFD7A86E, 0xFFFF7043
        )),
        ThemeLibraryEntry(86, 80, "BLACK CAT", "PLUSH CHARCOAL", makePalette(
            0xFF171A21, 0xFF242833, 0xFF363D4D, 0xFF4FC3F7, 0xFF141824, 0xFF0F1117, 0xFF81D4FA, 0xFFFFE0B2, 0xFFFF8A80
        )),
        ThemeLibraryEntry(87, 81, "BLACK CAT", "STEAMPUNK BRASS", makePalette(
            0xFF1A140D, 0xFF2B2116, 0xFF453624, 0xFF8D6E3F, 0xFFFFF8E1, 0xFF0F0B07, 0xFF4FC3F7, 0xFFFFD54F, 0xFFFF7043
        )),
        ThemeLibraryEntry(88, 82, "BLACK CAT", "OBSIDIAN GLASS", makePalette(
            0xFF0B0E12, 0xFF161C24, 0xFF252E3B, 0xFF2C3E50, 0xFFE1F5FE, 0xFF06080B, 0xFF4FC3F7, 0xFFD7B889, 0xFFFF7043
        )),

        // === CLOUD PUP (83-92) ===
        ThemeLibraryEntry(89, 83, "CLOUD PUP", "CLOUD-PUP CLASSIC", makePalette(
            0xFFEBF6FF, 0xFFF7FBFF, 0xFFD4ECFF, 0xFF64B5F6, 0xFFFFFFFF, 0xFF132238, 0xFF80D8FF, 0xFFF48FB1, 0xFFFFD54F, lightMode = true
        )),
        ThemeLibraryEntry(90, 84, "CLOUD PUP", "CINNAMON BAKERY", makePalette(
            0xFFF7F2EA, 0xFFFDFBF7, 0xFFDCEEF7, 0xFFA66E4E, 0xFFFFFFFF, 0xFF1A2A33, 0xFF64B5F6, 0xFFD49A6A, 0xFFE57373, lightMode = true
        )),
        ThemeLibraryEntry(91, 85, "CLOUD PUP", "STARLIGHT CLOUD", makePalette(
            0xFF10182E, 0xFF1B2747, 0xFF2B3D6B, 0xFF3F51B5, 0xFFFFF59D, 0xFF0A1021, 0xFF80D8FF, 0xFFF48FB1, 0xFFFFD54F
        )),
        ThemeLibraryEntry(92, 86, "CLOUD PUP", "Y2K ICE-BLUE", makePalette(
            0xFFD9ECF7, 0xFFEDF7FC, 0xFFC2E0F2, 0xFF5C9EAD, 0xFFFFFFFF, 0xFF122638, 0xFF40C4FF, 0xFFF48FB1, 0xFFB388FF, lightMode = true
        )),
        ThemeLibraryEntry(93, 87, "CLOUD PUP", "8-BIT SKY KINGDOM", makePalette(
            0xFFCDE9FF, 0xFFE6F4FF, 0xFFB3DCFF, 0xFF42A5F5, 0xFFFFFFFF, 0xFF162942, 0xFF80D8FF, 0xFFFF80AB, 0xFFFFD54F, lightMode = true
        )),
        ThemeLibraryEntry(94, 88, "CLOUD PUP", "CYBER-CLOUD HOLO", makePalette(
            0xFFF0F4FA, 0xFFFAFCFF, 0xFFE1EBF7, 0xFF7986CB, 0xFFFFFFFF, 0xFF182033, 0xFF80D8FF, 0xFFEA80FC, 0xFFFF80AB, lightMode = true
        )),
        ThemeLibraryEntry(95, 89, "CLOUD PUP", "COTTON-CANDY SKY", makePalette(
            0xFFF5EEFA, 0xFFFFF7FC, 0xFFFADCEB, 0xFF90CAF9, 0xFF1A2233, 0xFF1E1C2E, 0xFF80D8FF, 0xFFFF80AB, 0xFFFFD54F, lightMode = true
        )),
        ThemeLibraryEntry(96, 90, "CLOUD PUP", "PORCELAIN PEARL", makePalette(
            0xFFF4F6F8, 0xFFFFFFFF, 0xFFE1ECF4, 0xFFB0897D, 0xFFFFFFFF, 0xFF1E2933, 0xFF81D4FA, 0xFFE6B8A2, 0xFFFF8A80, lightMode = true
        )),
        ThemeLibraryEntry(97, 91, "CLOUD PUP", "NEON FROST DECK", makePalette(
            0xFF070C17, 0xFF10192E, 0xFF1B2B4D, 0xFF1565C0, 0xFFF8BBD0, 0xFF040812, 0xFF40C4FF, 0xFFFF80AB, 0xFFEA80FC
        )),
        ThemeLibraryEntry(98, 92, "CLOUD PUP", "COZY KNIT RIBBON", makePalette(
            0xFFEAF3FA, 0xFFF7FBFF, 0xFFD6E8F5, 0xFF79A8D9, 0xFFFFFFFF, 0xFF1A2838, 0xFF64B5F6, 0xFFF48FB1, 0xFFFFCC80, lightMode = true
        )),

        // === CITYSCAPES (93-102) ===
        ThemeLibraryEntry(99, 93, "CITYSCAPES", "NEO-TOKYO RAIN", makePalette(
            0xFF0A0D18, 0xFF141A2E, 0xFF212B4A, 0xFF6A1B9A, 0xFF80F4FF, 0xFF05070E, 0xFF00E5FF, 0xFFFF2E97, 0xFFFFEA00
        )),
        ThemeLibraryEntry(100, 94, "CITYSCAPES", "GOLDEN PENTHOUSE", makePalette(
            0xFF17110C, 0xFF291E16, 0xFF423124, 0xFF8F5E2A, 0xFFFFF0D4, 0xFF0D0906, 0xFFFFB74D, 0xFFE59866, 0xFFFF6E40
        )),
        ThemeLibraryEntry(101, 95, "CITYSCAPES", "SOLARPUNK GARDENS", makePalette(
            0xFFE6F4F0, 0xFFF4FBF8, 0xFFCDE8DF, 0xFF2E7D67, 0xFFFFFFFF, 0xFF102620, 0xFF26C6DA, 0xFFFFCA28, 0xFF66BB6A, lightMode = true
        )),
        ThemeLibraryEntry(102, 96, "CITYSCAPES", "MIDNIGHT NOIR", makePalette(
            0xFF0E1012, 0xFF1C2024, 0xFF2F353B, 0xFF6E141D, 0xFFE6EBF0, 0xFF07080A, 0xFFFF3B4E, 0xFFFFB74D, 0xFFFFFFFF
        )),
        ThemeLibraryEntry(103, 97, "CITYSCAPES", "ORBITAL ELEVATOR", makePalette(
            0xFF070D1C, 0xFF101C38, 0xFF1C2F5C, 0xFF1E4E8C, 0xFFE0F4FF, 0xFF030712, 0xFF64D8FF, 0xFFB388FF, 0xFF40C4FF
        )),
        ThemeLibraryEntry(104, 98, "CITYSCAPES", "VAPORWAVE MIAMI", makePalette(
            0xFF130B21, 0xFF22143B, 0xFF36225C, 0xFFC2185B, 0xFF80F8FF, 0xFF0B0614, 0xFF00F5D4, 0xFFFF4081, 0xFFFFD54F
        )),
        ThemeLibraryEntry(105, 99, "CITYSCAPES", "LO-FI ROOFTOP", makePalette(
            0xFF161326, 0xFF241E3B, 0xFF382F57, 0xFF6B4E71, 0xFFFFE0B2, 0xFF0D0B17, 0xFFFFB74D, 0xFFF48FB1, 0xFFFF7043
        )),
        ThemeLibraryEntry(106, 100, "CITYSCAPES", "FOGGY HARBOUR", makePalette(
            0xFF0D1418, 0xFF18242B, 0xFF273942, 0xFF265C6E, 0xFFE0F7FA, 0xFF070C0F, 0xFF4DD0E1, 0xFFFF9E40, 0xFFFF5252
        )),
        ThemeLibraryEntry(107, 101, "CITYSCAPES", "DESERT MEGACITY", makePalette(
            0xFF0B111A, 0xFF15202E, 0xFF243447, 0xFF8C6B2A, 0xFFFFF3CC, 0xFF060A10, 0xFF26C6DA, 0xFFFFD54F, 0xFFFF8F00
        )),
        ThemeLibraryEntry(108, 102, "CITYSCAPES", "ALPINE CITADEL", makePalette(
            0xFF091421, 0xFF13263B, 0xFF213F5E, 0xFF1B5E78, 0xFFE0F7FA, 0xFF050B14, 0xFF64FFDA, 0xFF40C4FF, 0xFF80D8FF
        )),

        // === JUNGLE RUINS (103-112) ===
        ThemeLibraryEntry(109, 103, "JUNGLE RUINS", "MAYA PYRAMID", makePalette(
            0xFF0E1C16, 0xFF193026, 0xFF294A3B, 0xFF2E6B52, 0xFFFFE082, 0xFF08120E, 0xFF26E0C2, 0xFFFFCA28, 0xFFFF7043
        )),
        ThemeLibraryEntry(110, 104, "JUNGLE RUINS", "ANGKOR SANCTUARY", makePalette(
            0xFF17130E, 0xFF292219, 0xFF403527, 0xFF6E5434, 0xFFFFE8C2, 0xFF0D0A07, 0xFFFFB74D, 0xFF9CCC65, 0xFFFF7043
        )),
        ThemeLibraryEntry(111, 105, "JUNGLE RUINS", "BIOLUMINESCENT", makePalette(
            0xFF07121A, 0xFF0F2230, 0xFF19364A, 0xFF0E5C70, 0xFFB2FEFA, 0xFF030A10, 0xFF00E5FF, 0xFF00E676, 0xFF64FFDA
        )),
        ThemeLibraryEntry(112, 106, "JUNGLE RUINS", "EL DORADO VAULT", makePalette(
            0xFF12120E, 0xFF212019, 0xFF363326, 0xFF8C6B1A, 0xFFFFF59D, 0xFF0A0A07, 0xFFFFCA28, 0xFF00E676, 0xFFFF6D00
        )),
        ThemeLibraryEntry(113, 107, "JUNGLE RUINS", "WATERFALL SHRINE", makePalette(
            0xFF0F1B1D, 0xFF1B2E30, 0xFF2B474A, 0xFF2E6E6B, 0xFFE0F7FA, 0xFF081012, 0xFF4DD0E1, 0xFF80CBC4, 0xFF69F0AE
        )),
        ThemeLibraryEntry(114, 108, "JUNGLE RUINS", "CYBER-AZTEC", makePalette(
            0xFF091214, 0xFF122126, 0xFF1E363D, 0xFF7D5C18, 0xFF80F8FF, 0xFF040A0C, 0xFF00E5FF, 0xFFFFCA28, 0xFFFF6D00
        )),
        ThemeLibraryEntry(115, 109, "JUNGLE RUINS", "TWILIGHT TEMPLE", makePalette(
            0xFF111621, 0xFF1D2636, 0xFF2E3C52, 0xFF2E5C4E, 0xFFFFE082, 0xFF090D14, 0xFF4ADE80, 0xFFFFCA28, 0xFFFF8A65
        )),
        ThemeLibraryEntry(116, 110, "JUNGLE RUINS", "SUNKEN CENOTE", makePalette(
            0xFF0A1D24, 0xFF13323D, 0xFF1F4E5E, 0xFF1B7A8C, 0xFFE0F7FA, 0xFF051117, 0xFF40E0D0, 0xFF80D8FF, 0xFF69F0AE
        )),
        ThemeLibraryEntry(117, 111, "JUNGLE RUINS", "VOLCANIC RUINS", makePalette(
            0xFF140D0A, 0xFF241610, 0xFF3B241A, 0xFF8F2D14, 0xFFFFCC80, 0xFF0A0605, 0xFFFF6D00, 0xFFFFAB00, 0xFFFF1744
        )),
        ThemeLibraryEntry(118, 112, "JUNGLE RUINS", "EXPLORER 1934", makePalette(
            0xFF1C150E, 0xFF2E2317, 0xFF473725, 0xFF7D5D2E, 0xFFFFF0D4, 0xFF120D08, 0xFFFFCA28, 0xFFD4A373, 0xFFE53935
        )),

        // === STARSHIP TECH (113-122) ===
        ThemeLibraryEntry(119, 113, "STARSHIP TECH", "BRIDGE TACTICAL", makePalette(
            0xFF000000, 0xFF141118, 0xFF292130, 0xFFFF9933, 0xFF000000, 0xFF000000, 0xFFFF9933, 0xFF9999FF, 0xFFCC99CC
        )),
        ThemeLibraryEntry(120, 114, "STARSHIP TECH", "WARP CORE ENG", makePalette(
            0xFF040912, 0xFF0C1726, 0xFF162942, 0xFF1565C0, 0xFFFFD54F, 0xFF02050A, 0xFF40C4FF, 0xFFFFAB40, 0xFF00E5FF
        )),
        ThemeLibraryEntry(121, 115, "STARSHIP TECH", "HOLODECK GRID", makePalette(
            0xFF080703, 0xFF141108, 0xFF26200E, 0xFF7D6214, 0xFFFFF59D, 0xFF040301, 0xFFFFD54F, 0xFF80D8FF, 0xFFFFAB00
        )),
        ThemeLibraryEntry(122, 116, "STARSHIP TECH", "READY ROOM PADD", makePalette(
            0xFF0A0B0F, 0xFF171921, 0xFF292D3B, 0xFFB39DDB, 0xFF12121A, 0xFF050608, 0xFFFFAB91, 0xFF81D4FA, 0xFFCE93D8
        )),
        ThemeLibraryEntry(123, 117, "STARSHIP TECH", "RED ALERT BRIDGE", makePalette(
            0xFF0D0303, 0xFF1F0707, 0xFF380D0D, 0xFFB71C1C, 0xFFFFFFFF, 0xFF080101, 0xFFFF3D00, 0xFFFFAB00, 0xFFFF1744
        )),
        ThemeLibraryEntry(124, 118, "STARSHIP TECH", "SICKBAY BIOBED", makePalette(
            0xFF040C10, 0xFF0B1C24, 0xFF15313D, 0xFF00838F, 0xFFE0F7FA, 0xFF02070A, 0xFF4DD0E1, 0xFF80CBC4, 0xFF64FFDA
        )),
        ThemeLibraryEntry(125, 119, "STARSHIP TECH", "STARLIGHT LOUNGE", makePalette(
            0xFF0D1021, 0xFF181E3B, 0xFF273059, 0xFF4A426E, 0xFFFFE0B2, 0xFF070914, 0xFFFFCC80, 0xFFB388FF, 0xFF80D8FF
        )),
        ThemeLibraryEntry(126, 120, "STARSHIP TECH", "CYBERNETIC CUBE", makePalette(
            0xFF050A06, 0xFF0E1A11, 0xFF192E1E, 0xFF1B5E20, 0xFFA7FF83, 0xFF020503, 0xFF00FF66, 0xFF69F0AE, 0xFF76FF03
        )),
        ThemeLibraryEntry(127, 121, "STARSHIP TECH", "EMERALD WARBIRD", makePalette(
            0xFF0A1412, 0xFF142622, 0xFF223D37, 0xFF2E6B5B, 0xFFC8FFE8, 0xFF050B0A, 0xFF69F0AE, 0xFF80CBC4, 0xFF00E676
        )),
        ThemeLibraryEntry(128, 122, "STARSHIP TECH", "CRIMSON WARSHIP", makePalette(
            0xFF120A0A, 0xFF241414, 0xFF3B2020, 0xFF8E1919, 0xFFFFCCBC, 0xFF0A0505, 0xFFFF5722, 0xFFFFAB00, 0xFFFF1744
        ))
    )

    fun byCategory(category: String): List<ThemeLibraryEntry> =
        entries.filter { it.category == category }

    fun findById(id: Int): ThemeLibraryEntry? =
        entries.firstOrNull { it.id == id }
}
