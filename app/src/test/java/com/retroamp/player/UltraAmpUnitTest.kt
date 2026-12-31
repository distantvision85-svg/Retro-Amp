package com.retroamp.player

import com.retroamp.player.data.AlbumArtLoader
import com.retroamp.player.data.Track
import com.retroamp.player.data.AppUpdateChecker
import com.retroamp.player.data.ChatMessage
import com.retroamp.player.data.CustomPaintThemeConfig
import com.retroamp.player.data.CustomPaintThemeStore
import com.retroamp.player.data.DeckBlueprintSpec
import com.retroamp.player.data.DeckElementSlot
import com.retroamp.player.data.RemotePlayerPackSpec
import com.retroamp.player.data.SpritePlayMode
import com.retroamp.player.data.SpriteStateTag
import com.retroamp.player.ui.DeckThemeUiState
import com.retroamp.player.ui.PlaybackUiState
import org.json.JSONObject
import java.net.URL
import com.retroamp.player.data.ChessColor
import com.retroamp.player.data.ChessStatus
import com.retroamp.player.data.UltraChessEngine
import com.retroamp.player.data.LrcLyricsLoader
import com.retroamp.player.data.VisCustomConfig
import com.retroamp.player.service.AudioEqController
import com.retroamp.player.ui.ShaderLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UltraAmpUnitTest {

    @Test
    fun trackDisplayLabelFormatsArtistAndTitle() {
        val withArtist = Track(
            sha256 = "abc",
            title = "Nightcall",
            artist = "Kavinsky",
            durationMs = 258_000L,
            filePath = "/music/nightcall.mp3",
            mimeType = "audio/mpeg",
            isVideo = false,
            bitrateKbps = 320,
            sampleRateKhz = 44,
            addedAt = 1L
        )
        assertEquals("Kavinsky - Nightcall", withArtist.displayLabel)

        val unknownArtist = withArtist.copy(artist = "Unknown Artist")
        assertEquals("Nightcall", unknownArtist.displayLabel)

        val blankArtist = withArtist.copy(artist = "   ")
        assertEquals("Nightcall", blankArtist.displayLabel)
    }

    @Test
    fun albumArtInSampleSizeDownsamplesSafely() {
        assertEquals(1, AlbumArtLoader.computeInSampleSize(0, 0, 256))
        assertEquals(1, AlbumArtLoader.computeInSampleSize(512, 512, 256))
        assertEquals(2, AlbumArtLoader.computeInSampleSize(1024, 768, 256))
        assertEquals(4, AlbumArtLoader.computeInSampleSize(2048, 2048, 256))
        assertEquals(8, AlbumArtLoader.computeInSampleSize(2400, 2400, 256))
    }

    @Test
    fun albumArtLocalCandidateFiltersRemoteStreams() {
        assertTrue(AlbumArtLoader.isLocalArtCandidate("content://media/external/audio/media/42"))
        assertTrue(AlbumArtLoader.isLocalArtCandidate("file:///storage/emulated/0/Music/a.mp3"))
        assertTrue(AlbumArtLoader.isLocalArtCandidate("/storage/emulated/0/Music/a.mp3"))
        assertFalse(AlbumArtLoader.isLocalArtCandidate("https://stream.example.com/radio"))
        assertFalse(AlbumArtLoader.isLocalArtCandidate("http://icecast.example.com/live"))
        assertFalse(AlbumArtLoader.isLocalArtCandidate(""))
        assertFalse(AlbumArtLoader.isLocalArtCandidate(null))
    }

    @Test
    fun eqPresetsMatchBandCountAndStayInNormalizedBounds() {
        assertEquals(10, AudioEqController.BAND_COUNT)
        assertEquals(AudioEqController.BAND_COUNT, AudioEqController.bandLabels.size)
        assertTrue(AudioEqController.presets.isNotEmpty())
        for ((name, levels) in AudioEqController.presets) {
            assertEquals("Preset $name band count", AudioEqController.BAND_COUNT, levels.size)
            for (v in levels) {
                assertTrue("Preset $name value out of [-1, 1]: $v", v in -1.0f..1.0f)
            }
        }
    }

    @Test
    fun shaderAssetFilesExistAndAreNonEmpty() {
        val shaderNames = listOf(
            ShaderLoader.VERTEX_SHADER,
            ShaderLoader.FEEDBACK_FRAGMENT_SHADER,
            ShaderLoader.COMPOSITE_FRAGMENT_SHADER,
            ShaderLoader.PARTICLE_VERTEX_SHADER,
            ShaderLoader.PARTICLE_FRAGMENT_SHADER
        )
        val candidates = listOf(
            File("src/main/assets/shaders"),
            File("app/src/main/assets/shaders")
        )
        val dir = candidates.firstOrNull { it.isDirectory }
        assertNotNull("Shader assets directory not found in expected paths", dir)
        for (name in shaderNames) {
            val f = File(dir!!, name)
            assertTrue("Missing shader asset: ${f.path}", f.isFile && f.length() > 0L)
        }
    }

    @Test
    fun visCustomConfigSupportsIndependentProfilesAndFiveThemeScapesEach() {
        assertEquals(27, VisCustomConfig.themeScapesByPreset.size)
        for (i in 0 until 24) {
            val scapes = VisCustomConfig.themeScapesFor(i)
            assertEquals("Preset $i should have 5 tailored theme-scapes", 5, scapes.size)
            assertEquals("Preset $i theme-scapes should be distinct", 5, scapes.toSet().size)
        }

        val initial = VisCustomConfig()
        val updated = initial
            .updateProfile(15) {
                it.copy(
                    themeScape = 2,
                    brightnessScale = 1.25f,
                    effectSize = 1.35f,
                    effectDirection = 1,
                    symmetryMode = 4
                )
            }
            .updateProfile(12) {
                it.copy(
                    themeScape = 4,
                    brightnessScale = 0.80f,
                    effectSize = 0.55f,
                    effectDirection = 5
                )
            }

        assertEquals(2, updated.profileFor(15).themeScape)
        assertEquals(1.35f, updated.profileFor(15).effectSize, 0.001f)
        assertEquals(4, updated.profileFor(12).themeScape)
        assertEquals(0.55f, updated.profileFor(12).effectSize, 0.001f)
        assertEquals(0, updated.profileFor(0).themeScape)
        assertEquals(1.0f, updated.profileFor(0).effectSize, 0.001f)
        assertEquals(2, updated.customizedPresetCount())

        val reset15 = updated.resetProfile(15)
        assertEquals(0, reset15.profileFor(15).themeScape)
        assertEquals(4, reset15.profileFor(12).themeScape)

        val copied = updated.copyProfileToAll(15, 24)
        assertEquals(2, copied.profileFor(0).themeScape)
        assertEquals(1.35f, copied.profileFor(23).effectSize, 0.001f)

        assertEquals(27, VisCustomConfig.themeScapeSwatchesByPreset.size)
        for (i in 0 until 24) {
            assertEquals(5, VisCustomConfig.themeScapeSwatchesFor(i).size)
        }
        val neonCfg = updated
            .copy(performanceMode = 1)
            .updateProfile(14) {
                it.copy(
                    neonIntensity = 1.15f,
                    neonEdgeMode = 2,
                    neonFlicker = 0.35f,
                    saturationScale = 1.40f,
                    animatedFrameMode = 3,
                    speedMultiplier = 1.25f
                )
            }
        assertEquals(1, neonCfg.performanceMode)
        assertEquals(1.15f, neonCfg.profileFor(14).neonIntensity, 0.001f)
        assertEquals(2, neonCfg.profileFor(14).neonEdgeMode)
        assertEquals(3, neonCfg.profileFor(14).animatedFrameMode)
        assertTrue(neonCfg.profileFor(15).gpuLoadLevel(15) in 0..2)
    }

    @Test
    fun appUpdateCheckerComparesSemanticVersionsAccurately() {
        assertTrue(AppUpdateChecker.isNewerVersion("v2.5.0", "2.4.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("2.5.1", "2.5.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("3.0.0", "2.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.5.0", "2.5.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("v2.4.9", "2.5.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("", "2.5.0"))
    }

    @Test
    fun visCustomConfigShareCodeRoundTripsCleanly() {
        val cfg = VisCustomConfig().updateProfile(15) {
            it.copy(
                themeScape = 3,
                brightnessScale = 1.35f,
                neonIntensity = 1.10f,
                animatedFrameMode = 4,
                effectDirection = 2
            )
        }
        val code = cfg.toShareCode(15)
        assertTrue(code.startsWith(VisCustomConfig.SHARE_CODE_PREFIX))

        val imported = VisCustomConfig().importShareCode(code, targetPresetIndex = 5)
        assertNotNull(imported)
        val (nextCfg, appliedPreset) = imported!!
        assertEquals(5, appliedPreset)
        assertEquals(3, nextCfg.profileFor(5).themeScape)
        assertEquals(1.35f, nextCfg.profileFor(5).brightnessScale, 0.001f)
        assertEquals(1.10f, nextCfg.profileFor(5).neonIntensity, 0.001f)
        assertEquals(4, nextCfg.profileFor(5).animatedFrameMode)
        assertEquals(2, nextCfg.profileFor(5).effectDirection)

        assertNull(VisCustomConfig().importShareCode("INVALID_CODE"))
    }

    @Test
    fun lrcLyricsParserHandlesTimestampsAndActiveLookup() {
        val raw = """
            [ar:Kavinsky]
            [00:05.50]First verse line
            [00:12.00][01:02.25]Repeated chorus
            [00:20.000]Second verse line
        """.trimIndent()
        val lines = LrcLyricsLoader.parseLrc(raw)
        assertEquals(4, lines.size)
        assertEquals(5_500L, lines[0].timeMs)
        assertEquals("First verse line", lines[0].text)
        assertEquals(12_000L, lines[1].timeMs)
        assertEquals("Repeated chorus", lines[1].text)
        assertEquals(20_000L, lines[2].timeMs)
        assertEquals(62_250L, lines[3].timeMs)

        assertNull(LrcLyricsLoader.activeLineAt(lines, 1_000L))
        assertEquals("First verse line", LrcLyricsLoader.activeLineAt(lines, 8_000L)?.text)
        assertEquals("Repeated chorus", LrcLyricsLoader.activeLineAt(lines, 15_000L)?.text)
        assertEquals("Repeated chorus", LrcLyricsLoader.activeLineAt(lines, 70_000L)?.text)
    }

    @Test
    fun audioEqControllerLimiterTelemetryActivatesOnHit() {
        val now = System.currentTimeMillis()
        AudioEqController.recordLimiterHit(now)
        assertTrue(AudioEqController.isLimiterActive(windowMs = 1000L))
        AudioEqController.recordLimiterHit(now - 5_000L)
        assertFalse(AudioEqController.isLimiterActive(windowMs = 350L))
    }

    @Test
    fun ultraChessEngineValidatesInitialMovesCheckmateBotAndRoomSync() {
        val init = UltraChessEngine.initialState()
        assertEquals(20, UltraChessEngine.allLegalMoves(init).size)
        assertEquals(ChessStatus.IN_PROGRESS, UltraChessEngine.gameStatus(init))

        // Scholar's Mate: 1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7#
        var st = UltraChessEngine.applyUciMove(init, "e2e4")!!
        st = UltraChessEngine.applyUciMove(st, "e7e5")!!
        st = UltraChessEngine.applyUciMove(st, "d1h5")!!
        st = UltraChessEngine.applyUciMove(st, "b8c6")!!
        st = UltraChessEngine.applyUciMove(st, "f1c4")!!
        st = UltraChessEngine.applyUciMove(st, "g8f6")!!
        st = UltraChessEngine.applyUciMove(st, "h5f7")!!
        assertEquals(ChessStatus.CHECKMATE, UltraChessEngine.gameStatus(st))
        assertEquals(ChessColor.BLACK, st.turn)

        // Ultra-Bot AI picks a legal reply after 1. e4
        val afterE4 = UltraChessEngine.applyUciMove(init, "e2e4")!!
        val botMove = UltraChessEngine.chooseBestMove(afterE4, depth = 2)
        assertNotNull(botMove)
        assertNotNull(UltraChessEngine.applyLegalMove(afterE4, botMove!!.from, botMove.to))

        // Live chat room replay reconstructs state & players
        val chatMsgs = listOf(
            ChatMessage(1L, "#lounge", "u1", "Alice", "[CHESS] NEW", "", "", 1000L),
            ChatMessage(2L, "#lounge", "u1", "Alice", "[CHESS] MOVE e2e4", "", "", 2000L),
            ChatMessage(3L, "#lounge", "u2", "Bob", "[CHESS] MOVE e7e5", "", "", 3000L)
        )
        val snap = UltraChessEngine.replayFromChatMessages(chatMsgs)
        assertTrue(snap.hasActiveRoomGame)
        assertEquals("Alice", snap.whiteHandle)
        assertEquals("Bob", snap.blackHandle)
        assertEquals(ChessColor.WHITE, snap.state.turn)
        assertEquals(2, snap.state.moveHistory.size)
    }

    @Test
    fun deckBlueprintAndRemotePackJsonRoundTripCleanly() {
        val bp = DeckBlueprintSpec(
            surfaceFinish = "BRUSHED_METAL",
            cornerRadiusDp = 16f,
            topAccent = "RACK_EARS",
            ledStripCount = 8,
            ledStyle = "BARS"
        )
        val bpDecoded = DeckBlueprintSpec.fromJson(bp.toJson())
        assertNotNull(bpDecoded)
        assertEquals("BRUSHED_METAL", bpDecoded!!.surfaceFinish)
        assertEquals("RACK_EARS", bpDecoded.topAccent)
        assertEquals(8, bpDecoded.ledStripCount)
        assertEquals(bp.sections.size, bpDecoded.sections.size)

        val packJson = JSONObject("""
            {
              "slug": "studio-test-deck",
              "name": "Studio Test Deck",
              "archetype": "BLUEPRINT_V1",
              "version": 2,
              "assets": { "chassis": "https://example.com/chassis.webp", "bad": "http://insecure.example/x.webp" }
            }
        """.trimIndent()).put("blueprint", bp.toJson())
        val parsed = RemotePlayerPackSpec.fromJson(packJson)
        assertNotNull(parsed)
        assertEquals("studio-test-deck", parsed!!.slug)
        assertEquals(1, parsed.assets.size)
        assertTrue(parsed.assets.containsKey("chassis"))
        assertNotNull(parsed.blueprint)

        // Invalid slug is rejected
        val invalid = RemotePlayerPackSpec.fromJson(JSONObject("""{"slug": "../bad"}"""))
        assertEquals(null, invalid)
    }

    @Test
    fun customPaintThemeConfigAndSpriteEnumsRoundTripCleanly() {
        val cfg = CustomPaintThemeConfig(
            enabled = true,
            showPaintOverlay = false,
            paintOverlayAlpha = 0.65f,
            neonGreenHex = 0xFFFF00AAL
        )
        val decoded = CustomPaintThemeConfig.fromJson(cfg.toJson())
        assertTrue(decoded.enabled)
        assertFalse(decoded.showPaintOverlay)
        assertEquals(0.65f, decoded.paintOverlayAlpha, 0.001f)
        assertEquals(0xFFFF00AAL, decoded.neonGreenHex)

        assertEquals(SpriteStateTag.BEAT, SpriteStateTag.fromRaw("beat"))
        assertEquals(SpriteStateTag.AUTO, SpriteStateTag.fromRaw("unknown"))
        assertEquals(SpritePlayMode.PING_PONG, SpritePlayMode.fromRaw("ping_pong"))
        assertEquals(DeckElementSlot.PLAY_BTN, DeckElementSlot.fromId("play_btn"))
    }

    @Test
    fun blueprintV2FieldsAndStructuredUiStateWorkCleanly() {
        val bpV2 = DeckBlueprintSpec(
            surfaceFinish = "GLOSSY_ACRYLIC",
            textureOverlay = "CARBON_WEAVE",
            glowIntensity = 0.82f,
            accentAssetKey = "mascot"
        )
        val decoded = DeckBlueprintSpec.fromJson(bpV2.toJson())!!
        assertEquals("CARBON_WEAVE", decoded.textureOverlay)
        assertEquals(0.82f, decoded.glowIntensity, 0.001f)
        assertEquals("mascot", decoded.accentAssetKey)

        // V1 JSON without V2 keys falls back cleanly
        val v1Decoded = DeckBlueprintSpec.fromJson(JSONObject("""{"surfaceFinish": "MATTE"}"""))!!
        assertEquals("NONE", v1Decoded.textureOverlay)
        assertEquals(0.65f, v1Decoded.glowIntensity, 0.001f)
        assertEquals("", v1Decoded.accentAssetKey)

        val pb = PlaybackUiState(positionMs = 30_000L, durationMs = 120_000L)
        assertEquals(0.25f, pb.progressFraction, 0.001f)
        assertTrue(DeckThemeUiState().isClassicDeck)
        assertEquals("CLASSIC", DeckThemeUiState().activeDeckKindLabel)
        assertEquals("BUILT-IN CONCEPT", DeckThemeUiState(playerStyleId = 2).activeDeckKindLabel)
    }

    @Test
    fun trustedUpdateUrlEnforcesHttpsAndGithubHosts() {
        assertTrue(AppUpdateChecker.isTrustedUpdateUrl(URL("https://github.com/distantvision85-svg/Ultra-Amp/releases/download/v2.22.0/Ultra-Amp.apk")))
        assertTrue(AppUpdateChecker.isTrustedUpdateUrl(URL("https://objects.githubusercontent.com/github-production-release-asset/foo.apk")))
        assertFalse(AppUpdateChecker.isTrustedUpdateUrl(URL("http://github.com/distantvision85-svg/Ultra-Amp/releases/download/v2.22.0/Ultra-Amp.apk")))
        assertFalse(AppUpdateChecker.isTrustedUpdateUrl(URL("https://evil.example.com/Ultra-Amp.apk")))
        assertFalse(AppUpdateChecker.isTrustedUpdateUrl(URL("https://github.com.evil.com/Ultra-Amp.apk")))
    }

    @Test
    fun paintStudioDerivedAccentsFloodFillAndSlotsWorkCleanly() {
        // Light active row background -> dark readable text; dark active row -> white text
        val lightRow = CustomPaintThemeConfig(playlistActiveBgHex = 0xFFFFFF00L).withDerivedAccents()
        assertEquals(0xFF111318L, lightRow.playlistActiveTextHex)
        val darkRow = CustomPaintThemeConfig(playlistActiveBgHex = 0xFF101830L).withDerivedAccents()
        assertEquals(0xFFFFFFFFL, darkRow.playlistActiveTextHex)

        // Slot 0 retains legacy filenames; slots 1..3 use indexed filenames
        assertEquals("theme_config.json", CustomPaintThemeStore.configFileName(0))
        assertEquals("painted_skin.png", CustomPaintThemeStore.paintFileName(0))
        assertEquals("theme_config_slot2.json", CustomPaintThemeStore.configFileName(2))
        assertEquals("painted_skin_slot2.png", CustomPaintThemeStore.paintFileName(2))

        // Scanline flood fill stays strictly inside a 5x5 walled border
        val w = 5
        val h = 5
        val wall = 0xFF000000.toInt()
        val empty = 0x00000000
        val fill = 0xFFFF006E.toInt()
        val pixels = IntArray(w * h) { empty }
        for (x in 0 until w) {
            pixels[0 * w + x] = wall
            pixels[4 * w + x] = wall
        }
        for (y in 0 until h) {
            pixels[y * w + 0] = wall
            pixels[y * w + 4] = wall
        }
        assertTrue(CustomPaintThemeStore.floodFillPixels(pixels, w, h, 2, 2, fill))
        assertEquals(fill, pixels[1 * w + 1])
        assertEquals(fill, pixels[2 * w + 2])
        assertEquals(fill, pixels[3 * w + 3])
        assertEquals(wall, pixels[0 * w + 0])
        assertEquals(wall, pixels[4 * w + 4])
    }

    @Test
    fun highCraftBlueprintFieldsRoundTripCleanly() {
        val bp = DeckBlueprintSpec(
            surfaceFinish = "BRUSHED_METAL",
            chassisStyle = "CHROME_OUTRUN",
            subtitle = "HI-FI MODE • 320 KBPS • STEREO",
            topAccent = "CHROME_MARQUEE",
            visStyle = "SYNTHWAVE_GRID",
            screenStyle = "OCTAGON_CRT",
            buttonMaterial = "INDUSTRIAL_RIVET",
            playBadge = "MOON",
            seekThumb = "CLOUD",
            volThumb = "STAR",
            volumeStyle = "ROTARY_KNOB",
            eqThumb = "NEON_CAP",
            textureOverlay = "STARFIELD"
        )
        val decoded = DeckBlueprintSpec.fromJson(bp.toJson())!!
        assertEquals("CHROME_OUTRUN", decoded.chassisStyle)
        assertEquals("HI-FI MODE • 320 KBPS • STEREO", decoded.subtitle)
        assertEquals("SYNTHWAVE_GRID", decoded.visStyle)
        assertEquals("ROTARY_KNOB", decoded.volumeStyle)
        assertEquals("STARFIELD", decoded.textureOverlay)

        // Legacy JSON without new fields defaults cleanly
        val legacy = DeckBlueprintSpec.fromJson(JSONObject("""{"surfaceFinish": "MATTE"}"""))!!
        assertEquals("STANDARD", legacy.chassisStyle)
        assertEquals("", legacy.subtitle)
        assertEquals("SLIDER", legacy.volumeStyle)
    }

    @Test
    fun keroppiPondDeckAndWcagContrastGuard() {
        val bp = DeckBlueprintSpec(
            surfaceFinish = "GLOSSY_ACRYLIC",
            chassisStyle = "KEROPPI_POND",
            subtitle = "DONUT POND // HI-FI DECK"
        )
        val decoded = DeckBlueprintSpec.fromJson(bp.toJson())!!
        assertEquals("KEROPPI_POND", decoded.chassisStyle)

        val spec = com.retroamp.player.ui.PlayerDeckCatalog.findById(7)
        assertEquals(com.retroamp.player.ui.FullSkinMode.KEROPPI_POND, spec.mode)
        assertEquals("keroppi-pond-studio", spec.remotePackSlug)

        // Ensure WCAG AA contrast guard adjusts low-contrast bright lime on pale mint
        val lightBg = androidx.compose.ui.graphics.Color(0xFFEEFBE8)
        val brightLime = androidx.compose.ui.graphics.Color(0xFF86EFAC)
        val safeFg = com.retroamp.player.ui.UltraAmpColors.ensureContrast(brightLime, lightBg, 4.5f)
        assertTrue(com.retroamp.player.ui.UltraAmpColors.contrastRatio(safeFg, lightBg) >= 4.5f)
    }

    @Test
    fun warpCoreEngineeringDeckAndWcagContrastGuard() {
        val bp = DeckBlueprintSpec(
            surfaceFinish = "BRUSHED_METAL",
            chassisStyle = "WARP_CORE_ENGINEERING",
            subtitle = "MAIN ENGINEERING // DECK 15 // USS RESONANCE"
        )
        val decoded = DeckBlueprintSpec.fromJson(bp.toJson())!!
        assertEquals("WARP_CORE_ENGINEERING", decoded.chassisStyle)

        val spec = com.retroamp.player.ui.PlayerDeckCatalog.findById(8)
        assertEquals(com.retroamp.player.ui.FullSkinMode.WARP_CORE_ENGINEERING, spec.mode)
        assertEquals("warp-core-engineering", spec.remotePackSlug)

        // Verify Warp Cyan on Obsidian Hull exceeds WCAG AAA (>= 7.0:1)
        val hullDark = androidx.compose.ui.graphics.Color(0xFF08101B)
        val warpCyan = androidx.compose.ui.graphics.Color(0xFF4AD2FF)
        assertTrue(com.retroamp.player.ui.UltraAmpColors.contrastRatio(warpCyan, hullDark) >= 7.0f)
    }

    @Test
    fun blueprintV4SchemaAndZeroDeadControlsContract() {
        val spec = com.retroamp.player.data.BlueprintV4Spec(
            chassisStyle = "WARP_CORE_ENGINEERING",
            lighting = com.retroamp.player.data.BlueprintV4LightingRig(
                material = "OBSIDIAN_STEEL",
                bezelProfile = "LCARS_ELBOW",
                keyLightDeg = 315f,
                specularStrength = 0.85f
            )
        )
        val roundTripped = com.retroamp.player.data.BlueprintV4Spec.fromJson(spec.toJson())!!
        assertEquals(4, roundTripped.schemaVersion)
        assertEquals("WARP_CORE_ENGINEERING", roundTripped.chassisStyle)
        assertEquals("OBSIDIAN_STEEL", roundTripped.lighting.material)
        assertTrue(com.retroamp.player.data.BlueprintV4Contract.validate(roundTripped).isEmpty())

        // Dead control action & invalid drawer target must be rejected by contract validator
        val badSpec = spec.copy(
            root = com.retroamp.player.data.BlueprintV4LayoutNode(
                type = "TRANSPORT_DECK",
                controls = listOf(
                    com.retroamp.player.data.BlueprintV4ControlBinding("bad1", "DEAD", "", "FAKE_NOOP"),
                    com.retroamp.player.data.BlueprintV4ControlBinding("bad2", "GHOST", "", "OPEN_DRAWER:MISSING")
                )
            )
        )
        val errors = com.retroamp.player.data.BlueprintV4Contract.validate(badSpec)
        assertTrue(errors.any { it.contains("FAKE_NOOP") })
        assertTrue(errors.any { it.contains("OPEN_DRAWER:MISSING") })
        assertTrue(errors.any { it.contains("Missing required core transport action") })
    }

    @Test
    fun blueprintV41PrimitivesAndUxInvariants() {
        val v41 = com.retroamp.player.data.BlueprintV4Spec(
            chassisStyle = "DECLARATIVE_V4",
            lighting = com.retroamp.player.data.BlueprintV4LightingRig(
                material = "WALNUT_BRASS",
                bezelProfile = "RIVETED_INDUSTRIAL",
                recessDepth = 0.9f
            ),
            root = com.retroamp.player.data.BlueprintV4LayoutNode(
                type = "COLUMN",
                id = "hifi_root",
                children = listOf(
                    com.retroamp.player.data.BlueprintV4LayoutNode(
                        type = "SPLIT_STAGE",
                        id = "hifi_stage",
                        variant = "CRT_WAVE",
                        weight = 1f,
                        children = listOf(
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "ROTARY_KNOB", id = "gain_knob", title = "GAIN", weight = 0.8f),
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "VISUALIZER_WELL", id = "crt_well", variant = "OSCILLOSCOPE", cutoutAssetKey = "mascot", beatReactive = true, weight = 1.4f),
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "ANALOG_VU", id = "vu_pair", weight = 0.8f)
                        )
                    ),
                    com.retroamp.player.data.BlueprintV4LayoutNode(
                        type = "TRANSPORT_DECK",
                        id = "core_btns",
                        controls = listOf(
                            com.retroamp.player.data.BlueprintV4ControlBinding("p1", "PREV", "", "PREV"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("p2", "PLAY", "", "PLAY_PAUSE", "HERO"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("p3", "NEXT", "", "NEXT"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("p4", "EQ", "", "TOGGLE_DRAWER:AUDIO_COIL"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("p5", "Q", "", "TOGGLE_DRAWER:QUEUE")
                        )
                    )
                )
            )
        )
        val decoded = com.retroamp.player.data.BlueprintV4Spec.fromJson(v41.toJson())!!
        assertTrue(com.retroamp.player.data.BlueprintV4Contract.validate(decoded).isEmpty())

        // Touch-target density cap (> 6 controls) + duplicate control ID + orphan drawer must be rejected
        val crowded = v41.copy(
            drawers = v41.drawers + ("ORPHAN" to com.retroamp.player.data.BlueprintV4LayoutNode(type = "QUEUE_DRAWER", id = "orphan_q")),
            root = com.retroamp.player.data.BlueprintV4LayoutNode(
                type = "TRANSPORT_DECK",
                id = "crowded_row",
                controls = (1..7).map { i ->
                    com.retroamp.player.data.BlueprintV4ControlBinding("dup", "B$i", "", "PLAY_PAUSE")
                }
            )
        )
        val crowdedErrors = com.retroamp.player.data.BlueprintV4Contract.validate(crowded)
        assertTrue(crowdedErrors.any { it.contains("exceeds max 6 controls") })
        assertTrue(crowdedErrors.any { it.contains("Duplicate control id") })
        assertTrue(crowdedErrors.any { it.contains("Orphan unreferenced drawer 'ORPHAN'") })
    }
    @Test
    fun rebuiltFirstTwoDecksPassBlueprintV41Contract() {
        val deck1Keroppi = com.retroamp.player.data.BlueprintV4Spec(
            chassisStyle = "DECLARATIVE_V4",
            lighting = com.retroamp.player.data.BlueprintV4LightingRig(
                material = "PORCELAIN_GLOSS",
                bezelProfile = "ROUNDED_PORCELAIN",
                keyLightDeg = 315f,
                specularStrength = 0.86f,
                recessDepth = 0.78f,
                ambientBloom = 0.82f
            ),
            root = com.retroamp.player.data.BlueprintV4LayoutNode(
                type = "COLUMN",
                id = "keroppi_pond_root",
                children = listOf(
                    com.retroamp.player.data.BlueprintV4LayoutNode(type = "BULKHEAD_HEADER", id = "keroppi_hdr", title = "ULTRA-AMP", telemetryKeys = listOf("BITRATE")),
                    com.retroamp.player.data.BlueprintV4LayoutNode(
                        type = "SPLIT_STAGE",
                        id = "keroppi_split_stage",
                        variant = "RADIAL_RING",
                        weight = 1f,
                        children = listOf(
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "ROTARY_KNOB", id = "keroppi_vol_knob", title = "POND VOL", weight = 0.85f),
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "VISUALIZER_WELL", id = "keroppi_center_vis", variant = "RADIAL_RING", beatReactive = true, weight = 1.45f),
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "ANALOG_VU", id = "keroppi_analog_vu", variant = "STACKED", weight = 0.85f)
                        )
                    ),
                    com.retroamp.player.data.BlueprintV4LayoutNode(
                        type = "TRANSPORT_DECK",
                        id = "keroppi_primary_transport",
                        controls = listOf(
                            com.retroamp.player.data.BlueprintV4ControlBinding("kp_prev", "PREV", "01-PREV", "PREV"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("kp_play", "PLAY / PAUSE", "02-PLAY", "PLAY_PAUSE", "HERO"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("kp_next", "NEXT", "03-NEXT", "NEXT"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("kp_eq", "POND EQ", "5-BAND", "TOGGLE_DRAWER:POND_EQ"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("kp_q", "QUEUE", "TRACKS", "TOGGLE_DRAWER:POND_QUEUE")
                        )
                    )
                )
            ),
            drawers = linkedMapOf(
                "POND_EQ" to com.retroamp.player.data.BlueprintV4LayoutNode(type = "AUDIO_COIL_MATRIX", id = "keroppi_eq_drawer", title = "POND 5-BAND EQUALIZER"),
                "POND_QUEUE" to com.retroamp.player.data.BlueprintV4LayoutNode(type = "QUEUE_DRAWER", id = "keroppi_queue_drawer", title = "POND QUEUE")
            )
        )
        val deck2Warp = com.retroamp.player.data.BlueprintV4Spec(
            chassisStyle = "DECLARATIVE_V4",
            lighting = com.retroamp.player.data.BlueprintV4LightingRig(
                material = "OBSIDIAN_STEEL",
                bezelProfile = "LCARS_ELBOW",
                keyLightDeg = 315f,
                specularStrength = 0.85f,
                recessDepth = 0.88f,
                ambientBloom = 0.90f
            ),
            root = com.retroamp.player.data.BlueprintV4LayoutNode(
                type = "COLUMN",
                id = "uss_resonance_root",
                children = listOf(
                    com.retroamp.player.data.BlueprintV4LayoutNode(type = "BULKHEAD_HEADER", id = "uss_resonance_hdr", title = "ULTRA-AMP", telemetryKeys = listOf("BITRATE")),
                    com.retroamp.player.data.BlueprintV4LayoutNode(
                        type = "SPLIT_STAGE",
                        id = "warp_3wing_stage",
                        variant = "WARP_PLASMA",
                        weight = 1f,
                        children = listOf(
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "VISUALIZER_WELL", id = "warp_left_leds", variant = "MIRROR_LED_10", weight = 0.92f),
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "VISUALIZER_WELL", id = "warp_center_core", variant = "WARP_PLASMA", beatReactive = true, weight = 1.35f),
                            com.retroamp.player.data.BlueprintV4LayoutNode(type = "VISUALIZER_WELL", id = "warp_right_leds", variant = "MIRROR_LED_10", weight = 0.92f)
                        )
                    ),
                    com.retroamp.player.data.BlueprintV4LayoutNode(
                        type = "TRANSPORT_DECK",
                        id = "warp_primary_transport",
                        controls = listOf(
                            com.retroamp.player.data.BlueprintV4ControlBinding("prev", "PREV", "01-PREV", "PREV"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("play", "PLAY / PAUSE", "02-PLAY", "PLAY_PAUSE", "HERO"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("next", "NEXT", "03-NEXT", "NEXT"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("audio_coil", "AUDIO COIL", "MATRIX", "TOGGLE_DRAWER:AUDIO_COIL"),
                            com.retroamp.player.data.BlueprintV4ControlBinding("queue", "QUEUE", "SUB-SPACE", "TOGGLE_DRAWER:QUEUE")
                        )
                    )
                )
            )
        )
        val kDecoded = com.retroamp.player.data.BlueprintV4Spec.fromJson(deck1Keroppi.toJson())!!
        val wDecoded = com.retroamp.player.data.BlueprintV4Spec.fromJson(deck2Warp.toJson())!!
        assertEquals("DECLARATIVE_V4", kDecoded.chassisStyle)
        assertEquals("DECLARATIVE_V4", wDecoded.chassisStyle)
        assertTrue(com.retroamp.player.data.BlueprintV4Contract.validate(kDecoded).isEmpty())
        assertTrue(com.retroamp.player.data.BlueprintV4Contract.validate(wDecoded).isEmpty())
    }

    @Test
    fun blueprintV5MotionRigAndSignalBusRoundTripAndEnforceBudgets() {
        val rig = com.retroamp.player.data.BlueprintV5MotionRig(
            smoothingAttack = 0.5f,
            smoothingDecay = 0.15f,
            beatThreshold = 0.55f,
            emitters = listOf(
                com.retroamp.player.data.BlueprintV5ParticleEmitterSpec(
                    id = "beat_sparks",
                    preset = "SPARKS",
                    maxParticles = 28,
                    burstSignal = "BEAT_IMPULSE"
                )
            ),
            shaders = listOf(
                com.retroamp.player.data.BlueprintV5ShaderStageSpec(
                    id = "warp_bg",
                    preset = "WARP_PLASMA_GL",
                    reactivitySignal = "BASS"
                )
            ),
            actors = listOf(
                com.retroamp.player.data.BlueprintV5ActorRigSpec(
                    id = "mascot_1",
                    assetKey = "mascot_idle",
                    playMode = "STATE_DRIVEN"
                )
            )
        )
        val binding = com.retroamp.player.data.BlueprintV5KineticBinding(
            property = "SCALE",
            signal = "SUB_BASS",
            curve = "SPRING_BOUNCY",
            minValue = 1.0f,
            maxValue = 1.08f
        )
        val decodedRig = com.retroamp.player.data.BlueprintV5MotionRig.fromJson(rig.toJson())!!
        assertEquals(1, decodedRig.emitters.size)
        assertEquals("WARP_PLASMA_GL", decodedRig.shaders.first().preset)
        assertTrue(com.retroamp.player.data.BlueprintV5MotionContract.validate(decodedRig, listOf(binding)).isEmpty())

        // Signal bus step test
        val hotFft = FloatArray(32) { i -> if (i < 4) 0.9f else 0.3f }
        val snap = com.retroamp.player.data.DeckSignalSnapshot.stepFromAudio(
            previous = com.retroamp.player.data.DeckSignalSnapshot(),
            fft = hotFft,
            isPlaying = true,
            trackProgress = 0.4f,
            tapTriggered = true,
            ambientPhase = 0.25f,
            rig = decodedRig
        )
        assertTrue(snap.subBass > 0.3f)
        assertEquals(1.0f, snap.beatImpulse, 0.001f)
        assertEquals(1.0f, snap.tapImpulse, 0.001f)
        val scaled = binding.evaluate(snap)
        assertTrue(scaled > 1.0f && scaled <= 1.1f)

        // Budget violation test (>3 emitters, >96 total particles, >2 shaders)
        val overBudgetRig = rig.copy(
            emitters = (1..4).map { idx ->
                com.retroamp.player.data.BlueprintV5ParticleEmitterSpec(
                    id = "e$idx",
                    preset = "SPARKS",
                    maxParticles = 32
                )
            },
            shaders = (1..3).map { idx ->
                com.retroamp.player.data.BlueprintV5ShaderStageSpec(
                    id = "s$idx",
                    preset = "NEON_GRID_GL"
                )
            }
        )
        val errors = com.retroamp.player.data.BlueprintV5MotionContract.validate(overBudgetRig)
        assertTrue(errors.any { it.contains("Emitter count") })
        assertTrue(errors.any { it.contains("Total particles") })
        assertTrue(errors.any { it.contains("Shader stage count") })
    }

    @Test
    fun blueprintV5ParticleFieldSpawnsBurstsCapsAndDrainsWhenIdle() {
        val spec = com.retroamp.player.data.BlueprintV5ParticleEmitterSpec(
            id = "test_sparks",
            preset = "SPARKS",
            maxParticles = 16,
            spawnRate = 10f,
            gravity = -0.2f,
            burstSignal = "BEAT_IMPULSE",
            burstCount = 12
        )
        val field = com.retroamp.player.data.V5ParticleField(spec)
        val beatSnap = com.retroamp.player.data.DeckSignalSnapshot(
            rms = 0.8f,
            bass = 0.9f,
            beatImpulse = 1.0f,
            isPlaying = true
        )
        field.step(0.05f, beatSnap)
        assertTrue(field.particles.size in 12..16)

        // Repeated bursts must never exceed maxParticles
        repeat(20) { field.step(0.05f, beatSnap) }
        assertTrue(field.particles.size <= 16)

        // Idle drain: paused with zero impulses should drain all particles cleanly
        val idleSnap = com.retroamp.player.data.DeckSignalSnapshot(isPlaying = false)
        repeat(40) { field.step(0.05f, idleSnap) }
        assertTrue(field.particles.isEmpty())
    }

    @Test
    fun blueprintV5ActorStateAndBundledDeckLoaderValidateCleanly() {
        val actor = com.retroamp.player.data.BlueprintV5ActorRigSpec(
            id = "mascot_1",
            assetKey = "mascot_idle",
            playMode = "STATE_DRIVEN"
        )
        assertEquals("PAUSED", com.retroamp.player.data.resolveV5ActorState(actor, com.retroamp.player.data.DeckSignalSnapshot(isPlaying = false)))
        assertEquals("TAP", com.retroamp.player.data.resolveV5ActorState(actor, com.retroamp.player.data.DeckSignalSnapshot(isPlaying = true, tapImpulse = 0.8f)))
        assertEquals("BEAT", com.retroamp.player.data.resolveV5ActorState(actor, com.retroamp.player.data.DeckSignalSnapshot(isPlaying = true, beatImpulse = 0.9f)))
        assertEquals("BLINK", com.retroamp.player.data.resolveV5ActorState(actor, com.retroamp.player.data.DeckSignalSnapshot(isPlaying = true), blinkCycle = 0.96f))

        // Retired SKIN_1TO1 must be rejected by BundledDeckLoader
        val legacyJson = """{"slug":"old","name":"Old","archetype":"SKIN_1TO1"}"""
        assertNull(com.retroamp.player.data.BundledDeckLoader.parseDeckJson(legacyJson))

        // Valid BLUEPRINT_V5 JSON with SHADER_STAGE, PARTICLE_EMITTER, ACTOR_RIG must parse & validate
        val validV5Json = """
        {
          "slug": "test-bundled-v5",
          "name": "Test Bundled V5",
          "archetype": "BLUEPRINT_V5",
          "schemaVersion": "5.0",
          "blueprintV4": {
            "schemaVersion": 5,
            "motionRig": {
              "shaders": [{"id": "bg_gl", "preset": "POND_RIPPLE_GL", "reactivitySignal": "BASS"}],
              "emitters": [{"id": "ff_1", "preset": "FIREFLIES", "maxParticles": 20}],
              "actors": [{"id": "frog_1", "assetKey": "keroppi_idle", "playMode": "STATE_DRIVEN"}]
            },
            "root": {
              "type": "COLUMN",
              "id": "r1",
              "children": [
                {
                  "type": "OVERLAY",
                  "id": "stage",
                  "children": [
                    {"type": "SHADER_STAGE", "id": "sh1", "shaderId": "bg_gl"},
                    {"type": "PARTICLE_EMITTER", "id": "em1", "emitterId": "ff_1"},
                    {"type": "ACTOR_RIG", "id": "ac1", "actorId": "frog_1"}
                  ]
                },
                {
                  "type": "TRANSPORT_DECK",
                  "id": "tr1",
                  "controls": [
                    {"id": "c1", "label": "PREV", "action": "PREV"},
                    {"id": "c2", "label": "PLAY", "action": "PLAY_PAUSE"},
                    {"id": "c3", "label": "NEXT", "action": "NEXT"},
                    {"id": "c4", "label": "EQ", "action": "TOGGLE_DRAWER:EQ_DRAWER"}
                  ]
                }
              ]
            },
            "drawers": {
              "EQ_DRAWER": {"type": "AUDIO_COIL_MATRIX", "id": "eq_d", "title": "5-BAND EQ"}
            }
          }
        }
        """.trimIndent()
        val parsed = com.retroamp.player.data.BundledDeckLoader.parseDeckJson(validV5Json)
        assertNotNull(parsed)
        assertEquals("test-bundled-v5", parsed!!.slug)
        assertEquals("POND_RIPPLE_GL", parsed.blueprintV4!!.motionRig!!.shaders.first().preset)
    }

    @Test
    fun bundledNeonPulseV5DeckAssetPassesContractEndToEnd() {
        val candidates = listOf(
            File("src/main/assets/decks/neon-pulse-v5/deck.json"),
            File("app/src/main/assets/decks/neon-pulse-v5/deck.json")
        )
        val deckFile = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected bundled neon-pulse-v5/deck.json asset", deckFile)
        val parsed = com.retroamp.player.data.BundledDeckLoader.parseDeckJson(deckFile!!.readText())
        assertNotNull("Bundled neon-pulse-v5 deck must pass BlueprintV4/V5 contract", parsed)
        assertEquals("neon-pulse-v5", parsed!!.slug)
        assertEquals("BLUEPRINT_V5", parsed.archetype)
        assertNotNull(parsed.blueprintV4?.motionRig)
        assertTrue(parsed.blueprintV4!!.motionRig!!.shaders.isNotEmpty())
        assertTrue(parsed.blueprintV4!!.motionRig!!.emitters.isNotEmpty())
        assertTrue(parsed.blueprintV4!!.motionRig!!.actors.isNotEmpty())
        assertTrue(com.retroamp.player.data.BlueprintV4Contract.isValidAction("OPEN_PRO_EQ", emptySet()))
        assertFalse(deckFile.readText().contains("ULTRA-AMP V5 ANIMATED DECK"))
    }

    @Test
    fun blueprintV5SchemaJsonMatchesKotlinContractsExactly() {
        val candidates = listOf(
            File("../schemas/blueprint_v5.schema.json"),
            File("schemas/blueprint_v5.schema.json")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected schemas/blueprint_v5.schema.json", schemaFile)
        val contract = JSONObject(schemaFile!!.readText()).getJSONObject("x-ultraamp-contract")

        fun jsonSet(key: String): Set<String> {
            val arr = contract.getJSONArray(key)
            val out = mutableSetOf<String>()
            for (i in 0 until arr.length()) out.add(arr.getString(i).trim().uppercase())
            return out
        }

        assertEquals(jsonSet("containerTypes"), com.retroamp.player.data.BlueprintV4Contract.VALID_CONTAINERS)
        assertEquals(jsonSet("leafTypes"), com.retroamp.player.data.BlueprintV4Contract.VALID_LEAVES)
        assertEquals(jsonSet("validActions"), com.retroamp.player.data.BlueprintV4Contract.VALID_BASE_ACTIONS)
        assertEquals(jsonSet("materials"), com.retroamp.player.data.BlueprintV4Contract.VALID_MATERIALS)
        assertEquals(jsonSet("bezelProfiles"), com.retroamp.player.data.BlueprintV4Contract.VALID_BEZELS)
        assertEquals(jsonSet("visualizerVariants"), com.retroamp.player.data.BlueprintV4Contract.VALID_VISUALIZER_VARIANTS)
        assertEquals(jsonSet("telemetryKeys"), com.retroamp.player.data.BlueprintV4Contract.VALID_TELEMETRY_KEYS)

        assertEquals(jsonSet("signalSources"), com.retroamp.player.data.BlueprintV5MotionContract.VALID_SIGNALS)
        assertEquals(jsonSet("motionCurves"), com.retroamp.player.data.BlueprintV5MotionContract.VALID_CURVES)
        assertEquals(jsonSet("kineticProperties"), com.retroamp.player.data.BlueprintV5MotionContract.VALID_PROPERTIES)
        assertEquals(jsonSet("particlePresets"), com.retroamp.player.data.BlueprintV5MotionContract.VALID_PARTICLE_PRESETS)
        assertEquals(jsonSet("shaderPresets"), com.retroamp.player.data.BlueprintV5MotionContract.VALID_SHADER_PRESETS)
        assertEquals(jsonSet("actorPlayModes"), com.retroamp.player.data.BlueprintV5MotionContract.VALID_ACTOR_MODES)
        assertEquals(jsonSet("actorStateTags"), com.retroamp.player.data.BlueprintV5MotionContract.VALID_ACTOR_STATES)
    }

    @Test
    fun anchoredStageAssetControlsAndSpriteSheetActorValidateCleanly() {
        val rect = com.retroamp.player.data.BlueprintV4AnchorRect(0.1f, 0.2f, 0.4f, 0.3f)
        assertTrue(rect.isValid())
        val rectDecoded = com.retroamp.player.data.BlueprintV4AnchorRect.fromJson(rect.toJson())
        assertNotNull(rectDecoded)
        assertEquals(0.1f, rectDecoded!!.x, 0.001f)
        assertFalse(com.retroamp.player.data.BlueprintV4AnchorRect(0.8f, 0.2f, 0.4f, 0.3f).isValid())

        val ctrl = com.retroamp.player.data.BlueprintV4ControlBinding(
            id = "play_hd",
            label = "PLAY",
            action = "PLAY_PAUSE",
            idleAssetKey = "btn_play_idle",
            activeAssetKey = "btn_play_active"
        )
        val ctrlDecoded = com.retroamp.player.data.BlueprintV4ControlBinding.fromJson(ctrl.toJson())
        assertEquals("btn_play_idle", ctrlDecoded.idleAssetKey)
        assertEquals("btn_play_active", ctrlDecoded.activeAssetKey)

        val actor = com.retroamp.player.data.BlueprintV5ActorRigSpec(
            id = "hero_sheet",
            assetKey = "hero_idle",
            playMode = "PING_PONG",
            spriteColumns = 4,
            spriteRows = 1,
            frameCount = 4,
            fps = 8f,
            stateAssets = mapOf("BEAT" to "hero_beat", "TAP" to "hero_tap")
        )
        val actorDecoded = com.retroamp.player.data.BlueprintV5ActorRigSpec.fromJson(actor.toJson())!!
        assertEquals(4, actorDecoded.spriteColumns)
        assertEquals(4, actorDecoded.frameCount)
        assertEquals("hero_beat", com.retroamp.player.data.resolveV5ActorAssetKey(actorDecoded, "BEAT"))
        assertEquals("hero_idle", com.retroamp.player.data.resolveV5ActorAssetKey(actorDecoded, "IDLE"))

        val playingSnap = com.retroamp.player.data.DeckSignalSnapshot(isPlaying = true, beatImpulse = 1f, bass = 1f, ambientPhase = 0.5f)
        val pausedSnap = com.retroamp.player.data.DeckSignalSnapshot(isPlaying = false, ambientPhase = 0.5f)
        assertEquals(0, com.retroamp.player.data.resolveV5SpriteFrameIndex(actorDecoded, pausedSnap))
        assertEquals(2, com.retroamp.player.data.resolveV5SpriteFrameIndex(actorDecoded, playingSnap, ambientPhase = 0.5f))
        val beatActor = actorDecoded.copy(playMode = "BEAT_REACTIVE")
        assertEquals(3, com.retroamp.player.data.resolveV5SpriteFrameIndex(beatActor, playingSnap))

        // ANCHORED_STAGE with valid bounds passes contract; out-of-bounds rect fails contract
        val anchoredNode = com.retroamp.player.data.BlueprintV4LayoutNode(
            type = "ANCHORED_STAGE",
            id = "hd_stage",
            aspectRatio = 1.25f,
            baseAssetKey = "chassis_hd",
            children = listOf(
                com.retroamp.player.data.BlueprintV4LayoutNode(
                    type = "ROTARY_KNOB",
                    id = "hd_knob",
                    baseAssetKey = "knob_base",
                    capAssetKey = "knob_cap",
                    anchorRect = rect
                )
            )
        )
        val nodeDecoded = com.retroamp.player.data.BlueprintV4LayoutNode.fromJson(anchoredNode.toJson())
        assertEquals("chassis_hd", nodeDecoded.baseAssetKey)
        assertEquals(1.25f, nodeDecoded.aspectRatio, 0.001f)
        assertEquals("knob_cap", nodeDecoded.children.first().capAssetKey)
        assertEquals(0.4f, nodeDecoded.children.first().anchorRect!!.w, 0.001f)

        val badSpec = com.retroamp.player.data.BlueprintV4Spec(
            schemaVersion = 5,
            root = com.retroamp.player.data.BlueprintV4LayoutNode(
                type = "COLUMN",
                id = "r_bad",
                children = listOf(
                    com.retroamp.player.data.BlueprintV4LayoutNode(
                        type = "ANCHORED_STAGE",
                        id = "bad_stage",
                        aspectRatio = 0.2f,
                        children = listOf(
                            com.retroamp.player.data.BlueprintV4LayoutNode(
                                type = "ROTARY_KNOB",
                                id = "bad_knob",
                                anchorRect = com.retroamp.player.data.BlueprintV4AnchorRect(0.9f, 0.1f, 0.3f, 0.2f)
                            )
                        )
                    )
                )
            )
        )
        val errs = com.retroamp.player.data.BlueprintV4Contract.validate(badSpec)
        assertTrue(errs.any { it.contains("aspectRatio") })
        assertTrue(errs.any { it.contains("anchorRect") })
    }

    @Test
    fun pixelPlatformerStageEngineHandlesCoinsFlowersDancerAndParticlesCleanly() {
        val engine = com.retroamp.player.data.PixelPlatformerStageEngine()
        val settings = com.retroamp.player.data.PixelPlatformerSettings()

        // All 3 coin blocks are level and evenly spaced, and dispense infinite overlapping coins
        assertEquals(3, engine.coinBlocks.size)
        assertEquals(engine.coinBlocks[0].topYFrac, engine.coinBlocks[1].topYFrac, 0.0001f)
        assertEquals(engine.coinBlocks[1].topYFrac, engine.coinBlocks[2].topYFrac, 0.0001f)
        repeat(6) { idx ->
            assertEquals(com.retroamp.player.data.PixelStageEvent.COIN_CHIME, engine.tapCoinBlock(idx % 3))
        }
        assertEquals(6, engine.activeCoinCount())
        assertTrue(engine.coinBlocks[0].offsetYPx(10f) <= 0f)

        // Tube tap emerges flower -> chomps -> startled tap -> retracts back to hidden
        assertEquals(com.retroamp.player.data.PixelStageEvent.TUBE_POP, engine.tapTube(isRight = false))
        assertEquals(com.retroamp.player.data.PixelFlowerState.EMERGING, engine.leftTube.state)
        repeat(15) { engine.step(0.03f, isPlaying = true, liveBassEnergy = 0.7f, settings = settings) }
        assertEquals(com.retroamp.player.data.PixelFlowerState.CHOMPING, engine.leftTube.state)
        assertEquals(com.retroamp.player.data.PixelStageEvent.FLOWER_CHOMP, engine.tapTube(isRight = false))
        assertEquals(com.retroamp.player.data.PixelFlowerState.STARTLED, engine.leftTube.state)
        repeat(25) { engine.step(0.03f, isPlaying = true, liveBassEnergy = 0.4f, settings = settings) }
        assertEquals(com.retroamp.player.data.PixelFlowerState.HIDDEN, engine.leftTube.state)

        // Dancer tap flourish & scrub-run states
        assertEquals(com.retroamp.player.data.PixelStageEvent.DANCER_JUMP, engine.tapDancer())
        assertEquals(com.retroamp.player.data.PixelDancerState.FLOURISH, engine.dancerState)
        repeat(20) { engine.step(0.03f, isPlaying = true, liveBassEnergy = 0.5f, settings = settings) }
        assertEquals(com.retroamp.player.data.PixelDancerState.DANCING, engine.dancerState)
        engine.notifyScrubbing(0.1f)
        assertEquals(com.retroamp.player.data.PixelDancerState.SCRUB_RUN, engine.dancerState)

        // Particle pool stays strictly <= 48 under rapid taps
        repeat(30) { engine.tapCoinBlock(1) }
        assertTrue(engine.activeParticleCount() <= com.retroamp.player.data.PixelPlatformerStageEngine.MAX_PARTICLES)

        // Tap-tempo BPM calculation
        engine.registerTapTempo(1000L)
        val bpm = engine.registerTapTempo(1500L)
        assertEquals(120f, bpm, 1f)
    }

    @Test
    fun pixelPlatformerPhase2FiltersEqPresetsAndThemeCycleWorkCleanly() {
        val t1 = Track("h1", "Arcade Groove", "Chip", 222000L, "/a.mp3", "audio/mpeg", false, 320, 44, 1L, isStream = false, isFavorite = true)
        val t2 = Track("h2", "Pixel Dash", "Chip", 178000L, "/b.mp3", "audio/mpeg", false, 320, 44, 2L, isStream = false, isFavorite = false)
        val t3 = Track("h3", "Arcade Radio", "Stream", 0L, "https://stream.test", "audio/mpeg", false, 128, 44, 3L, isStream = true, isFavorite = true)
        val indexed = listOf(0 to t1, 1 to t2, 2 to t3)

        assertEquals(3, com.retroamp.player.data.PixelPlatformerPanelLogic.filterTracks(indexed, com.retroamp.player.data.PixelLibraryFilter.ALL).size)
        assertEquals(2, com.retroamp.player.data.PixelPlatformerPanelLogic.filterTracks(indexed, com.retroamp.player.data.PixelLibraryFilter.FAVORITES).size)
        assertEquals(2, com.retroamp.player.data.PixelPlatformerPanelLogic.filterTracks(indexed, com.retroamp.player.data.PixelLibraryFilter.LOCAL).size)

        // EQ preset matching
        assertEquals(
            com.retroamp.player.data.PixelEqPreset.CHIP,
            com.retroamp.player.data.PixelPlatformerPanelLogic.detectMatchingEqPreset(com.retroamp.player.data.PixelEqPreset.CHIP.bands)
        )
        assertEquals(
            com.retroamp.player.data.PixelEqPreset.FLAT,
            com.retroamp.player.data.PixelPlatformerPanelLogic.detectMatchingEqPreset(listOf(0.01f, -0.02f, 0f, 0.02f, 0f))
        )

        // Visualizer mode cycling
        assertEquals(com.retroamp.player.data.PixelVisMode.WAVE, com.retroamp.player.data.PixelVisMode.BARS.next())
        assertEquals(com.retroamp.player.data.PixelVisMode.TUBES, com.retroamp.player.data.PixelVisMode.WAVE.next())
        assertEquals(com.retroamp.player.data.PixelVisMode.BARS, com.retroamp.player.data.PixelVisMode.TUBES.next())

        // Bidirectional theme carousel wrap
        val ids = listOf(0, 7, 8, 9, 10)
        assertEquals(0, com.retroamp.player.data.PixelPlatformerPanelLogic.cycleStyleId(10, ids, +1))
        assertEquals(9, com.retroamp.player.data.PixelPlatformerPanelLogic.cycleStyleId(10, ids, -1))
        assertEquals(10, com.retroamp.player.data.PixelPlatformerPanelLogic.cycleStyleId(0, ids, -1))
    }

    @Test
    fun pixelPlatformerPhase3SeekClampingAndHudTimeoutWorkCleanly() {
        assertEquals(0L, com.retroamp.player.data.PixelPlatformerPanelLogic.seekRelativeMs(4000L, 180000L, -10000L))
        assertEquals(74000L, com.retroamp.player.data.PixelPlatformerPanelLogic.seekRelativeMs(84000L, 180000L, -10000L))
        assertEquals(180000L, com.retroamp.player.data.PixelPlatformerPanelLogic.seekRelativeMs(175000L, 180000L, 10000L))
        assertEquals(94000L, com.retroamp.player.data.PixelPlatformerPanelLogic.seekRelativeMs(84000L, 180000L, 10000L))

        assertFalse(com.retroamp.player.data.PixelPlatformerPanelLogic.shouldAutoHideHud(isPlaying = false, idleSeconds = 10f))
        assertFalse(com.retroamp.player.data.PixelPlatformerPanelLogic.shouldAutoHideHud(isPlaying = true, idleSeconds = 2.0f))
        assertTrue(com.retroamp.player.data.PixelPlatformerPanelLogic.shouldAutoHideHud(isPlaying = true, idleSeconds = 3.5f))
    }

    @Test
    fun liveSkinFxTickerAppliesAcrossAllDecksWhenEnabled() {
        assertTrue(com.retroamp.player.ui.UltraAmpColors.shouldRunLiveSkinTicker(
            skinId = com.retroamp.player.ui.UltraAmpColors.SKIN_LIVE,
            playerStyleId = 0,
            hasRemotePack = false
        ))
        assertTrue(com.retroamp.player.ui.UltraAmpColors.shouldRunLiveSkinTicker(
            skinId = com.retroamp.player.ui.UltraAmpColors.SKIN_LIVE,
            playerStyleId = com.retroamp.player.ui.FullSkinMode.PIXEL_PLATFORMER_16BIT.styleId,
            hasRemotePack = false
        ))
        assertTrue(com.retroamp.player.ui.UltraAmpColors.shouldRunLiveSkinTicker(
            skinId = com.retroamp.player.ui.UltraAmpColors.SKIN_LIVE,
            playerStyleId = 0,
            hasRemotePack = true
        ))
        assertFalse(com.retroamp.player.ui.UltraAmpColors.shouldRunLiveSkinTicker(
            skinId = 0,
            playerStyleId = 0,
            hasRemotePack = false
        ))
    }

    @Test
    fun unifiedVisualizerIncludesSixteenBitAndWarpCorePresetsAcrossAllDecks() {
        assertEquals(27, com.retroamp.player.ui.VIS_PRESET_NAMES.size)
        assertEquals("16-BIT BARS", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_16BIT_BARS])
        assertEquals("16-BIT WAVE", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_16BIT_WAVE])
        assertEquals("16-BIT PIPES", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_16BIT_PIPES])
        assertEquals("WARP PLASMA", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_WARP_PLASMA])
        assertEquals("WARP SPECTRUM", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_WARP_SPECTRUM])
        assertEquals("WARP HARMONICS", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_WARP_HARMONICS])

        assertNull(com.retroamp.player.ui.pixelVisModeForPreset(0))
        assertNull(com.retroamp.player.ui.pixelVisModeForPreset(17))
        assertEquals(com.retroamp.player.data.PixelVisMode.BARS, com.retroamp.player.ui.pixelVisModeForPreset(18))
        assertEquals(com.retroamp.player.data.PixelVisMode.WAVE, com.retroamp.player.ui.pixelVisModeForPreset(19))
        assertEquals(com.retroamp.player.data.PixelVisMode.TUBES, com.retroamp.player.ui.pixelVisModeForPreset(20))
        assertNull(com.retroamp.player.ui.pixelVisModeForPreset(21))

        assertNull(com.retroamp.player.ui.warpVisModeForPreset(20))
        assertEquals(com.retroamp.player.ui.WarpVisMode.PLASMA, com.retroamp.player.ui.warpVisModeForPreset(21))
        assertEquals(com.retroamp.player.ui.WarpVisMode.SPECTRUM, com.retroamp.player.ui.warpVisModeForPreset(22))
        assertEquals(com.retroamp.player.ui.WarpVisMode.HARMONICS, com.retroamp.player.ui.warpVisModeForPreset(23))
        assertEquals("POND RIPPLES", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_POND_RIPPLES])
        assertEquals("LILY BARS", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_LILY_BARS])
        assertEquals("FIREFLY DRIFT", com.retroamp.player.ui.VIS_PRESET_NAMES[com.retroamp.player.ui.VIS_PRESET_FIREFLY_DRIFT])
        assertEquals(com.retroamp.player.ui.PondVisMode.RIPPLES, com.retroamp.player.ui.pondVisModeForPreset(24))
        assertEquals(com.retroamp.player.ui.PondVisMode.LILY_BARS, com.retroamp.player.ui.pondVisModeForPreset(25))
        assertEquals(com.retroamp.player.ui.PondVisMode.FIREFLIES, com.retroamp.player.ui.pondVisModeForPreset(26))

        // Enforce 1:1 parity between VIS_PRESET_NAMES and VisCustomConfig Theme-Scapes/Swatches
        assertEquals(
            com.retroamp.player.ui.VIS_PRESET_NAMES.size,
            com.retroamp.player.data.VisCustomConfig.themeScapesByPreset.size
        )
        assertEquals(
            com.retroamp.player.ui.VIS_PRESET_NAMES.size,
            com.retroamp.player.data.VisCustomConfig.themeScapeSwatchesByPreset.size
        )
    }

    @Test
    fun warpCoreAssetPackFilesAndFontExist() {
        val baseDir = java.io.File("src/main/assets/skins/warp_core_engineering").takeIf { it.exists() }
            ?: java.io.File("app/src/main/assets/skins/warp_core_engineering")
        val requiredAssets = listOf(
            "hull_backdrop.webp",
            "reactor_chamber_bg.webp",
            "reactor_core_column.webp",
            "panel_console_plate.webp",
            "btn_key_cyan.webp",
            "btn_key_gold.webp"
        )
        for (name in requiredAssets) {
            val f = java.io.File(baseDir, name)
            assertTrue("Missing Warp Core HD asset: $name", f.exists() && f.length() > 1000L)
        }
        val fontFile = java.io.File("src/main/res/font/warp_core_bold.ttf").takeIf { it.exists() }
            ?: java.io.File("app/src/main/res/font/warp_core_bold.ttf")
        assertTrue("Missing Warp Core sci-fi font", fontFile.exists() && fontFile.length() > 10_000L)
    }

    @Test
    fun pondGardenAssetPackOutfitsAndFontExist() {
        assertEquals(4, com.retroamp.player.ui.POND_OUTFIT_NAMES.size)
        val baseDir = java.io.File("src/main/assets/skins/pond_garden").takeIf { it.exists() }
            ?: java.io.File("app/src/main/assets/skins/pond_garden")
        val requiredAssets = listOf(
            "pond_shell_bg.webp",
            "pond_panel_parchment.webp",
            "pond_stage_scene.webp",
            "pond_underwater_bed.webp",
            "btn_wood_rect.webp",
            "btn_play_rect.webp",
            "wood_header_plate.webp",
            "btn_play_leaf.webp",
            "btn_wood_round.webp",
            "frog_classic.webp",
            "frog_rainy.webp",
            "frog_dj.webp",
            "frog_kimono.webp",
            "mini_frog.webp",
            "mini_frog_daisy.webp",
            "frog_swinging.webp",
            "lily_pad_float.webp",
            "pond_willow_frame.webp",
            "pond_moss_log.webp"
        )
        for (name in requiredAssets) {
            val f = java.io.File(baseDir, name)
            assertTrue("Missing Pond Garden HD asset: $name", f.exists() && f.length() > 1000L)
        }
        val fontFile = java.io.File("src/main/res/font/pond_garden_bold.ttf").takeIf { it.exists() }
            ?: java.io.File("app/src/main/res/font/pond_garden_bold.ttf")
        assertTrue("Missing Pond Garden font", fontFile.exists() && fontFile.length() > 10_000L)
    }
}
