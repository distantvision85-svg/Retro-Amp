package com.retroamp.player.data

import android.util.Log
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.retroamp.player.BuildConfig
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

    private val USER_AGENT = "Retro-Amp/${BuildConfig.VERSION_NAME} (Android)"

    fun importUri(
        context: Context,
        db: LocalMediaDb,
        uri: Uri,
        copyToLocal: Boolean = RetroAmpPrefs.getCopyLocalFiles(context)
    ): ImportResult {
        val resolver = context.contentResolver
        val rawName = queryDisplayName(context, uri) ?: "Track_${System.currentTimeMillis()}"
        val mimeType = resolver.getType(uri) ?: "audio/*"

        // Direct non-copying mode: persist read permission and reference content:// URI in-place.
        // Temporary third-party FileProvider URIs (e.g. ACTION_VIEW from Gmail/WhatsApp) that reject
        // persistable grants fall back to a local copy so playback survives app restarts.
        if (!copyToLocal && uri.scheme == "content") {
            var canPersist = uri.authority == "media"
            if (!canPersist) {
                canPersist = try {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    true
                } catch (_: SecurityException) {
                    false
                }
            }
            if (canPersist) try {
                val hashBytes = MessageDigest.getInstance("SHA-256")
                    .digest("uri:${uri}".toByteArray(Charsets.UTF_8))
                val sha256 = hashBytes.joinToString("") { "%02x".format(it) }
                if (db.existsByHash(sha256)) {
                    return ImportResult.Duplicate(rawName)
                }
                val meta = extractMetadataFromUri(context, uri, rawName, mimeType)
                val track = Track(
                    sha256 = sha256,
                    title = meta.title,
                    artist = meta.artist,
                    durationMs = meta.durationMs,
                    filePath = uri.toString(),
                    mimeType = mimeType,
                    isVideo = meta.isVideo,
                    bitrateKbps = meta.bitrateKbps,
                    sampleRateKhz = meta.sampleRateKhz,
                    addedAt = System.currentTimeMillis(),
                    album = meta.album,
                    isExternalUri = true
                )
                db.insertTrack(track)
                return ImportResult.Added(track)
            } catch (_: Exception) {
                // Fall back to local copy if URI metadata/read fails
            }
        }

        val ext = guessExtension(rawName, mimeType)
        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val fileSize = queryFileSize(context, uri)
        if (mediaDir.usableSpace < 32L * 1024L * 1024L ||
            (fileSize > 0L && mediaDir.usableSpace < fileSize + 16L * 1024L * 1024L)
        ) {
            return ImportResult.Failed("Not enough free storage for $rawName")
        }

        val tempFile = File(mediaDir, "tmp_${System.nanoTime()}.$ext")
        var finalFile: File? = null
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

            val dest = File(mediaDir, "$sha256.$ext")
            if (dest.exists()) dest.delete()
            if (!tempFile.renameTo(dest)) {
                tempFile.copyTo(dest, overwrite = true)
                tempFile.delete()
            }
            finalFile = dest

            val meta = extractMetadata(dest, rawName, mimeType)
            val track = Track(
                sha256 = sha256,
                title = meta.title,
                artist = meta.artist,
                durationMs = meta.durationMs,
                filePath = dest.absolutePath,
                mimeType = mimeType,
                isVideo = meta.isVideo,
                bitrateKbps = meta.bitrateKbps,
                sampleRateKhz = meta.sampleRateKhz,
                addedAt = System.currentTimeMillis(),
                album = meta.album,
                isExternalUri = false
            )
            db.insertTrack(track)
            return ImportResult.Added(track)
        } catch (_: Exception) {
            if (tempFile.exists()) tempFile.delete()
            if (finalFile?.exists() == true) finalFile.delete()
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
        var finalFile: File? = null
        var conn: HttpURLConnection? = null

        return try {
            var currentUrl = cleanUrl
            for (hop in 0 until 5) {
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                val code = conn.responseCode
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    val loc = conn.getHeaderField("Location") ?: break
                    val nextUrl = URL(URL(currentUrl), loc).toString()
                    if (!nextUrl.startsWith("http://") && !nextUrl.startsWith("https://")) {
                        return ImportResult.Failed("Blocked redirect protocol")
                    }
                    currentUrl = nextUrl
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
            if (mediaDir.usableSpace < 32L * 1024L * 1024L ||
                (contentLen > 0L && mediaDir.usableSpace < contentLen + 16L * 1024L * 1024L)
            ) {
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

            val dest = File(mediaDir, "$sha256.$ext")
            if (dest.exists()) dest.delete()
            if (!tempFile.renameTo(dest)) {
                tempFile.copyTo(dest, overwrite = true)
                tempFile.delete()
            }
            finalFile = dest

            val fallbackName = customTitle.ifBlank { urlPathName }
            val meta = extractMetadata(dest, fallbackName, mimeType)
            val track = Track(
                sha256 = sha256,
                title = customTitle.ifBlank { meta.title },
                artist = meta.artist,
                durationMs = meta.durationMs,
                filePath = dest.absolutePath,
                mimeType = mimeType,
                isVideo = meta.isVideo,
                bitrateKbps = meta.bitrateKbps,
                sampleRateKhz = meta.sampleRateKhz,
                addedAt = System.currentTimeMillis(),
                album = meta.album,
                isExternalUri = false
            )
            db.insertTrack(track)
            ImportResult.Added(track)
        } catch (e: Exception) {
            if (tempFile?.exists() == true) tempFile.delete()
            if (finalFile?.exists() == true) finalFile.delete()
            val detail = e.message?.takeIf { it.contains("250 MB") || it.contains("storage") }
            ImportResult.Failed(detail ?: customTitle.ifBlank { urlPathName })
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
        // Never delete user's original device files when referenced via external URI
        if (!track.isStream && !track.isExternalUri && track.filePath.isNotBlank()) {
            val file = File(track.filePath)
            if (file.exists()) {
                file.delete()
            }
        }
        return db.deleteTrackByHash(track.sha256)
    }

    fun isTrackSourceAvailable(context: Context, track: Track): Boolean {
        if (track.isStream) return true
        if (track.isExternalUri || track.filePath.startsWith("content://")) {
            return try {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(track.filePath), "r")?.use { true } ?: false
            } catch (_: Exception) {
                false
            }
        }
        return File(track.filePath).exists()
    }

    private data class ExtractedMeta(
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
        val isVideo: Boolean,
        val bitrateKbps: Int,
        val sampleRateKhz: Int
    )

    private fun extractMetadataFromUri(context: Context, uri: Uri, fallbackName: String, mimeType: String): ExtractedMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            readMetadataFields(retriever, fallbackName, mimeType)
        } catch (_: Exception) {
            fallbackMeta(fallbackName, mimeType)
        } finally {
            try { retriever.release() } catch (e: Exception) { Log.w("MediaImporter", "Ignored cleanup error: ${e.message}") }
        }
    }

    private fun extractMetadata(file: File, fallbackName: String, mimeType: String): ExtractedMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            readMetadataFields(retriever, fallbackName, mimeType)
        } catch (_: Exception) {
            fallbackMeta(fallbackName, mimeType)
        } finally {
            try { retriever.release() } catch (e: Exception) { Log.w("MediaImporter", "Ignored cleanup error: ${e.message}") }
        }
    }

    private fun fallbackMeta(fallbackName: String, mimeType: String): ExtractedMeta =
        ExtractedMeta(
            title = fallbackName.substringBeforeLast("."),
            artist = "Unknown Artist",
            album = "",
            durationMs = 0L,
            isVideo = mimeType.startsWith("video/"),
            bitrateKbps = 128,
            sampleRateKhz = 44
        )

    private fun readMetadataFields(retriever: MediaMetadataRetriever, fallbackName: String, mimeType: String): ExtractedMeta {
        val cleanName = fallbackName.substringBeforeLast(".")
        var title = cleanName
        var artist = "Unknown Artist"
        var album = ""
        var durationMs = 0L
        var isVideo = mimeType.startsWith("video/")
        var bitrateKbps = 128
        var sampleRateKhz = 44

        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }?.let { title = it }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }?.let { artist = it }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            ?.takeIf { it.isNotBlank() }?.let { album = it }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.let { durationMs = it }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            ?.toIntOrNull()?.let { if (it > 0) bitrateKbps = it / 1000 }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
            ?.toIntOrNull()?.let { if (it > 0) sampleRateKhz = it / 1000 }
        val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
        if (hasVideo == "yes") isVideo = true

        return ExtractedMeta(title, artist, album, durationMs, isVideo, bitrateKbps, sampleRateKhz)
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

    private fun queryFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else -1L
            } ?: -1L
        } catch (_: Exception) {
            -1L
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
