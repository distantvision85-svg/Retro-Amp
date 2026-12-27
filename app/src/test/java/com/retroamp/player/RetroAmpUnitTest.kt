package com.retroamp.player

import com.retroamp.player.data.AlbumArtLoader
import com.retroamp.player.data.Track
import com.retroamp.player.service.AudioEqController
import com.retroamp.player.ui.ShaderLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RetroAmpUnitTest {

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
}
