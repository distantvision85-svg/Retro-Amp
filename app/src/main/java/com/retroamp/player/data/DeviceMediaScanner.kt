package com.retroamp.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

data class DeviceMediaFile(
    val id: String,
    val uri: Uri,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val isVideo: Boolean,
    val mimeType: String,
    val sizeBytes: Long
)

object DeviceMediaScanner {

    fun scanDeviceMedia(context: Context): List<DeviceMediaFile> {
        val results = mutableListOf<DeviceMediaFile>()
        val resolver = context.contentResolver

        // 1. Audio files on internal/shared storage
        try {
            val audioProjection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.SIZE
            )
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                audioProjection,
                "${MediaStore.Audio.Media.DURATION} >= ?",
                arrayOf("5000"),
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Audio #$id"
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val dur = cursor.getLong(durCol).coerceAtLeast(0L)
                    val mime = cursor.getString(mimeCol) ?: "audio/*"
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    results.add(
                        DeviceMediaFile(
                            id = "audio:$id",
                            uri = uri,
                            title = title,
                            artist = artist,
                            durationMs = dur,
                            isVideo = false,
                            mimeType = mime,
                            sizeBytes = size
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Permission not granted or MediaStore unavailable
        }

        // 2. Video files on internal/shared storage
        try {
            val videoProjection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.ARTIST,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.SIZE
            )
            resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                videoProjection,
                "${MediaStore.Video.Media.DURATION} >= ?",
                arrayOf("5000"),
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Video #$id"
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Local Video" else rawArtist
                    val dur = cursor.getLong(durCol).coerceAtLeast(0L)
                    val mime = cursor.getString(mimeCol) ?: "video/mp4"
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    results.add(
                        DeviceMediaFile(
                            id = "video:$id",
                            uri = uri,
                            title = title,
                            artist = artist,
                            durationMs = dur,
                            isVideo = true,
                            mimeType = mime,
                            sizeBytes = size
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Permission not granted or MediaStore unavailable
        }

        return results
    }
}
