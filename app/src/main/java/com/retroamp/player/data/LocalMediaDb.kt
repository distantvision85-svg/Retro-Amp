package com.retroamp.player.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LocalMediaDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE tracks (
                sha256 TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                duration_ms INTEGER NOT NULL,
                file_path TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                is_video INTEGER NOT NULL,
                bitrate_kbps INTEGER NOT NULL,
                sample_rate_khz INTEGER NOT NULL,
                added_at INTEGER NOT NULL,
                is_stream INTEGER NOT NULL DEFAULT 0,
                stream_url TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE tracks ADD COLUMN is_stream INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN stream_url TEXT NOT NULL DEFAULT ''")
        }
    }

    fun existsByHash(sha256: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT 1 FROM tracks WHERE sha256 = ? LIMIT 1",
            arrayOf(sha256)
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    fun insertTrack(track: Track): Boolean {
        val values = ContentValues().apply {
            put("sha256", track.sha256)
            put("title", track.title)
            put("artist", track.artist)
            put("duration_ms", track.durationMs)
            put("file_path", track.filePath)
            put("mime_type", track.mimeType)
            put("is_video", if (track.isVideo) 1 else 0)
            put("bitrate_kbps", track.bitrateKbps)
            put("sample_rate_khz", track.sampleRateKhz)
            put("added_at", track.addedAt)
            put("is_stream", if (track.isStream) 1 else 0)
            put("stream_url", track.streamUrl)
        }
        return writableDatabase.insertWithOnConflict(
            "tracks",
            null,
            values,
            SQLiteDatabase.CONFLICT_IGNORE
        ) != -1L
    }

    fun getAllTracks(): List<Track> {
        val result = mutableListOf<Track>()
        readableDatabase.rawQuery(
            "SELECT sha256, title, artist, duration_ms, file_path, mime_type, is_video, bitrate_kbps, sample_rate_khz, added_at, is_stream, stream_url FROM tracks ORDER BY added_at ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    Track(
                        sha256 = cursor.getString(0),
                        title = cursor.getString(1),
                        artist = cursor.getString(2),
                        durationMs = cursor.getLong(3),
                        filePath = cursor.getString(4),
                        mimeType = cursor.getString(5),
                        isVideo = cursor.getInt(6) == 1,
                        bitrateKbps = cursor.getInt(7),
                        sampleRateKhz = cursor.getInt(8),
                        addedAt = cursor.getLong(9),
                        isStream = cursor.getInt(10) == 1,
                        streamUrl = cursor.getString(11) ?: ""
                    )
                )
            }
        }
        return result
    }

    fun deleteTrackByHash(sha256: String): Boolean {
        return writableDatabase.delete("tracks", "sha256 = ?", arrayOf(sha256)) > 0
    }

    companion object {
        private const val DB_NAME = "retro_amp.db"
        private const val DB_VERSION = 2
    }
}
