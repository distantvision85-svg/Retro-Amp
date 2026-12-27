package com.retroamp.player.data

import java.io.File

data class LrcLine(
    val timeMs: Long,
    val text: String
)

/**
 * Lightweight synchronized `.LRC` lyrics parser and local sidecar loader.
 * Supports standard `[mm:ss.xx]`, `[mm:ss.xxx]`, and `[mm:ss]` tags, including
 * multi-timestamp chorus lines (e.g. `[00:15.20][01:22.40]Chorus line`).
 */
object LrcLyricsLoader {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private const val MAX_LRC_BYTES = 512L * 1024L

    fun parseLrc(rawText: String): List<LrcLine> {
        if (rawText.isBlank()) return emptyList()
        val result = ArrayList<LrcLine>(64)
        for (rawLine in rawText.lineSequence()) {
            val matches = TIMESTAMP_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val lyricText = TIMESTAMP_REGEX.replace(rawLine, "").trim()
            if (lyricText.isEmpty()) continue
            for (m in matches) {
                val mins = m.groupValues[1].toLongOrNull() ?: continue
                val secs = m.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = m.groupValues[3]
                val ms = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = mins * 60_000L + secs * 1_000L + ms
                result.add(LrcLine(timeMs = totalMs, text = lyricText))
            }
        }
        result.sortBy { it.timeMs }
        return result
    }

    /**
     * Returns the active lyric line for [positionMs] using binary search, or null
     * if playback is before the first timestamped line.
     */
    fun activeLineAt(lines: List<LrcLine>, positionMs: Long): LrcLine? {
        if (lines.isEmpty()) return null
        var lo = 0
        var hi = lines.lastIndex
        var best = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return if (best >= 0) lines[best] else null
    }

    /**
     * Loads a sidecar `.lrc` file sharing the same directory and base filename
     * as a local audio file (e.g. `/music/song.mp3` -> `/music/song.lrc`).
     */
    fun loadSidecarLrc(filePath: String?): List<LrcLine> {
        if (filePath.isNullOrBlank()) return emptyList()
        if (filePath.startsWith("http://", ignoreCase = true) ||
            filePath.startsWith("https://", ignoreCase = true) ||
            filePath.startsWith("content://", ignoreCase = true)
        ) {
            return emptyList()
        }
        val cleanPath = filePath.removePrefix("file://")
        val audioFile = File(cleanPath)
        val parent = audioFile.parentFile ?: return emptyList()
        val baseName = audioFile.nameWithoutExtension
        if (baseName.isBlank()) return emptyList()

        val candidates = listOf(
            File(parent, "$baseName.lrc"),
            File(parent, "$baseName.LRC")
        )
        val lrcFile = candidates.firstOrNull { it.isFile && it.canRead() && it.length() in 1..MAX_LRC_BYTES }
            ?: return emptyList()

        return runCatching {
            parseLrc(lrcFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }
}
