package com.retroamp.player.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.DigestInputStream
import java.security.MessageDigest

sealed class ImportResult {
    data class Added(val track: Track) : ImportResult()
    data class Duplicate(val fileName: String) : ImportResult()
    data class Failed(val fileName: String) : ImportResult()
}

object MediaImporter {

    fun importUri(context: Context, db: LocalMediaDb, uri: Uri): ImportResult {
        val resolver = context.contentResolver
        val rawName = queryDisplayName(context, uri) ?: "Track_${System.currentTimeMillis()}"
        val mimeType = resolver.getType(uri) ?: "audio/*"
        val ext = guessExtension(rawName, mimeType)

        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val tempFile = File(mediaDir, "tmp_${System.nanoTime()}.$ext")
        val digest = MessageDigest.getInstance("SHA-256")

        try {
            val stream = resolver.openInputStream(uri) ?: return ImportResult.Failed(rawName)
            stream.use { input ->
                DigestInputStream(input, digest).use { dis ->
                    tempFile.outputStream().use { out ->
                        dis.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
            }

            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (db.existsByHash(sha256)) {
                tempFile.delete()
                return ImportResult.Duplicate(rawName)
            }

            val finalFile = File(mediaDir, "$sha256.$ext")
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val meta = extractMetadata(finalFile, rawName, mimeType)
            val track = Track(
                sha256 = sha256,
                title = meta.title,
                artist = meta.artist,
                durationMs = meta.durationMs,
                filePath = finalFile.absolutePath,
                mimeType = mimeType,
                isVideo = meta.isVideo,
                bitrateKbps = meta.bitrateKbps,
                sampleRateKhz = meta.sampleRateKhz,
                addedAt = System.currentTimeMillis()
            )
            db.insertTrack(track)
            return ImportResult.Added(track)
        } catch (_: Exception) {
            if (tempFile.exists()) tempFile.delete()
            return ImportResult.Failed(rawName)
        }
    }

    fun importFromUrl(context: Context, db: LocalMediaDb, urlString: String, customTitle: String): ImportResult {
        val cleanUrl = urlString.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return ImportResult.Failed("Invalid URL")
        }

        val urlPathName = cleanUrl.substringBefore("?").substringAfterLast("/", "download.mp3")
            .ifBlank { "download.mp3" }
        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        var tempFile: File? = null
        var conn: HttpURLConnection? = null

        return try {
            var currentUrl = cleanUrl
            for (hop in 0 until 5) {
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "Retro-Amp/1.8.0 (Android)")
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location") ?: break
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    continue
                }
                break
            }
            if (conn == null || conn.responseCode !in 200..299) {
                return ImportResult.Failed("HTTP ${conn?.responseCode ?: 0}")
            }

            val mimeType = conn.contentType?.substringBefore(";")?.trim() ?: "audio/mpeg"
            val ext = guessExtension(urlPathName, mimeType)
            tempFile = File(mediaDir, "tmp_url_${System.nanoTime()}.$ext")
            val digest = MessageDigest.getInstance("SHA-256")

            val maxDownloadBytes = 250L * 1024L * 1024L
            val contentLen = conn.contentLengthLong
            if (contentLen > maxDownloadBytes) {
                return ImportResult.Failed("File exceeds 250 MB limit")
            }
            if (mediaDir.usableSpace < 32L * 1024L * 1024L || (contentLen > 0L && mediaDir.usableSpace < contentLen + 16L * 1024L * 1024L)) {
                return ImportResult.Failed("Not enough free storage")
            }

            conn.inputStream.use { input ->
                DigestInputStream(input, digest).use { dis ->
                    tempFile.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var totalRead = 0L
                        while (true) {
                            val n = dis.read(buf)
                            if (n < 0) break
                            totalRead += n
                            if (totalRead > maxDownloadBytes) {
                                throw IllegalStateException("Download exceeds 250 MB limit")
                            }
                            out.write(buf, 0, n)
                        }
                    }
                }
            }

            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (db.existsByHash(sha256)) {
                tempFile.delete()
                return ImportResult.Duplicate(customTitle.ifBlank { urlPathName })
            }

            val finalFile = File(mediaDir, "$sha256.$ext")
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val fallbackName = customTitle.ifBlank { urlPathName }
            val meta = extractMetadata(finalFile, fallbackName, mimeType)
            val track = Track(
                sha256 = sha256,
                title = customTitle.ifBlank { meta.title },
                artist = meta.artist,
                durationMs = meta.durationMs,
                filePath = finalFile.absolutePath,
                mimeType = mimeType,
                isVideo = meta.isVideo,
                bitrateKbps = meta.bitrateKbps,
                sampleRateKhz = meta.sampleRateKhz,
                addedAt = System.currentTimeMillis()
            )
            db.insertTrack(track)
            ImportResult.Added(track)
        } catch (_: Exception) {
            if (tempFile?.exists() == true) tempFile.delete()
            ImportResult.Failed(customTitle.ifBlank { urlPathName })
        } finally {
            conn?.disconnect()
        }
    }

    fun addRadioStream(db: LocalMediaDb, urlString: String, stationName: String): ImportResult {
        val cleanUrl = urlString.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return ImportResult.Failed("Invalid stream URL")
        }
        val hashBytes = MessageDigest.getInstance("SHA-256").digest("stream:$cleanUrl".toByteArray())
        val sha256 = hashBytes.joinToString("") { "%02x".format(it) }
        val label = stationName.trim().ifBlank { cleanUrl.substringAfter("://").substringBefore("/") }

        if (db.existsByHash(sha256)) {
            return ImportResult.Duplicate(label)
        }

        val track = Track(
            sha256 = sha256,
            title = label,
            artist = "INTERNET RADIO",
            durationMs = 0L,
            filePath = "",
            mimeType = "audio/mpeg",
            isVideo = false,
            bitrateKbps = 128,
            sampleRateKhz = 44,
            addedAt = System.currentTimeMillis(),
            isStream = true,
            streamUrl = cleanUrl
        )
        db.insertTrack(track)
        return ImportResult.Added(track)
    }

    fun deleteTrack(db: LocalMediaDb, track: Track): Boolean {
        if (!track.isStream && track.filePath.isNotBlank()) {
            val file = File(track.filePath)
            if (file.exists()) {
                file.delete()
            }
        }
        return db.deleteTrackByHash(track.sha256)
    }

    private data class ExtractedMeta(
        val title: String,
        val artist: String,
        val durationMs: Long,
        val isVideo: Boolean,
        val bitrateKbps: Int,
        val sampleRateKhz: Int
    )

    private fun extractMetadata(file: File, fallbackName: String, mimeType: String): ExtractedMeta {
        val cleanName = fallbackName.substringBeforeLast(".")
        var title = cleanName
        var artist = "Unknown Artist"
        var durationMs = 0L
        var isVideo = mimeType.startsWith("video/")
        var bitrateKbps = 128
        var sampleRateKhz = 44

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { durationMs = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()?.let { if (it > 0) bitrateKbps = it / 1000 }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                ?.toIntOrNull()?.let { if (it > 0) sampleRateKhz = it / 1000 }
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            if (hasVideo == "yes") isVideo = true
        } catch (_: Exception) {
            // Use fallback values
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        return ExtractedMeta(title, artist, durationMs, isVideo, bitrateKbps, sampleRateKhz)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun guessExtension(fileName: String, mimeType: String): String {
        val fromName = fileName.substringAfterLast('.', "").lowercase()
        if (fromName.length in 2..5 && fromName.all { it.isLetterOrDigit() }) {
            return fromName
        }
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "mp3"
    }
}
