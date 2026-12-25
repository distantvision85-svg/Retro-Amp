package com.retroamp.player.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long
)

class LocalMediaDb(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
        db.enableWriteAheadLogging()
    }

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
                stream_url TEXT NOT NULL DEFAULT '',
                sort_order INTEGER NOT NULL DEFAULT 0,
                album TEXT NOT NULL DEFAULT '',
                is_favorite INTEGER NOT NULL DEFAULT 0,
                is_external_uri INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        createPlaylistTables(db)
        createIndexes(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE tracks ADD COLUMN is_stream INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN stream_url TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE tracks ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE tracks SET sort_order = added_at WHERE sort_order = 0")
            createPlaylistTables(db)
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE tracks ADD COLUMN album TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE tracks ADD COLUMN is_favorite INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tracks ADD COLUMN is_external_uri INTEGER NOT NULL DEFAULT 0")
            createIndexes(db)
        }
    }

    private fun createPlaylistTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playlists (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS playlist_tracks (
                playlist_id INTEGER NOT NULL,
                track_sha256 TEXT NOT NULL,
                position INTEGER NOT NULL,
                PRIMARY KEY (playlist_id, track_sha256),
                FOREIGN KEY (playlist_id) REFERENCES playlists(id) ON DELETE CASCADE,
                FOREIGN KEY (track_sha256) REFERENCES tracks(sha256) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tracks_sort ON tracks(sort_order, added_at)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_pt_track ON playlist_tracks(track_sha256)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_pt_playlist_pos ON playlist_tracks(playlist_id, position)")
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
        val db = writableDatabase
        db.beginTransaction()
        try {
            val nextOrder = getNextGlobalSortOrder(db)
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
                put("sort_order", nextOrder)
                put("album", track.album)
                put("is_favorite", if (track.isFavorite) 1 else 0)
                put("is_external_uri", if (track.isExternalUri) 1 else 0)
            }
            val inserted = db.insertWithOnConflict(
                "tracks",
                null,
                values,
                SQLiteDatabase.CONFLICT_IGNORE
            ) != -1L
            db.setTransactionSuccessful()
            return inserted
        } finally {
            db.endTransaction()
        }
    }

    private fun getNextGlobalSortOrder(db: SQLiteDatabase = readableDatabase): Long {
        db.rawQuery("SELECT COALESCE(MAX(sort_order), 0) + 1 FROM tracks", null).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else 1L
        }
    }

    fun getAllTracks(): List<Track> {
        val result = mutableListOf<Track>()
        readableDatabase.rawQuery(
            """
            SELECT sha256, title, artist, duration_ms, file_path, mime_type, is_video,
                   bitrate_kbps, sample_rate_khz, added_at, is_stream, stream_url,
                   album, is_favorite, is_external_uri
            FROM tracks
            ORDER BY sort_order ASC, added_at ASC
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readTrackRow(cursor))
            }
        }
        return result
    }

    fun getTracksForPlaylist(playlistId: Long?): List<Track> {
        if (playlistId == null) return getAllTracks()
        val result = mutableListOf<Track>()
        readableDatabase.rawQuery(
            """
            SELECT t.sha256, t.title, t.artist, t.duration_ms, t.file_path, t.mime_type,
                   t.is_video, t.bitrate_kbps, t.sample_rate_khz, t.added_at, t.is_stream,
                   t.stream_url, t.album, t.is_favorite, t.is_external_uri
            FROM playlist_tracks pt
            INNER JOIN tracks t ON t.sha256 = pt.track_sha256
            WHERE pt.playlist_id = ?
            ORDER BY pt.position ASC, t.added_at ASC
            """.trimIndent(),
            arrayOf(playlistId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readTrackRow(cursor))
            }
        }
        return result
    }

    fun toggleFavorite(sha256: String): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL(
                "UPDATE tracks SET is_favorite = CASE WHEN is_favorite = 0 THEN 1 ELSE 0 END WHERE sha256 = ?",
                arrayOf(sha256)
            )
            var nowFav = false
            db.rawQuery(
                "SELECT is_favorite FROM tracks WHERE sha256 = ? LIMIT 1",
                arrayOf(sha256)
            ).use { c ->
                if (c.moveToFirst()) nowFav = c.getInt(0) == 1
            }
            db.setTransactionSuccessful()
            return nowFav
        } finally {
            db.endTransaction()
        }
    }

    private fun readTrackRow(cursor: android.database.Cursor): Track {
        return Track(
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
            streamUrl = cursor.getString(11) ?: "",
            album = cursor.getString(12) ?: "",
            isFavorite = cursor.getInt(13) == 1,
            isExternalUri = cursor.getInt(14) == 1
        )
    }

    fun deleteTrackByHash(sha256: String): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("playlist_tracks", "track_sha256 = ?", arrayOf(sha256))
            val deleted = db.delete("tracks", "sha256 = ?", arrayOf(sha256)) > 0
            db.setTransactionSuccessful()
            return deleted
        } finally {
            db.endTransaction()
        }
    }

    fun getPlaylists(): List<Playlist> {
        val list = mutableListOf<Playlist>()
        readableDatabase.rawQuery(
            "SELECT id, name, created_at FROM playlists ORDER BY created_at ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(Playlist(c.getLong(0), c.getString(1), c.getLong(2)))
            }
        }
        return list
    }

    fun createPlaylist(name: String): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        val values = ContentValues().apply {
            put("name", clean)
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertWithOnConflict(
            "playlists",
            null,
            values,
            SQLiteDatabase.CONFLICT_IGNORE
        )
    }

    fun deletePlaylist(playlistId: Long): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("playlist_tracks", "playlist_id = ?", arrayOf(playlistId.toString()))
            val deleted = db.delete("playlists", "id = ?", arrayOf(playlistId.toString())) > 0
            db.setTransactionSuccessful()
            return deleted
        } finally {
            db.endTransaction()
        }
    }

    fun addTracksToPlaylist(playlistId: Long, sha256List: List<String>) {
        if (sha256List.isEmpty()) return
        val db = writableDatabase
        var nextPos = 1
        db.rawQuery(
            "SELECT COALESCE(MAX(position), 0) + 1 FROM playlist_tracks WHERE playlist_id = ?",
            arrayOf(playlistId.toString())
        ).use { c ->
            if (c.moveToFirst()) nextPos = c.getInt(0)
        }
        db.beginTransaction()
        try {
            for (sha in sha256List) {
                val values = ContentValues().apply {
                    put("playlist_id", playlistId)
                    put("track_sha256", sha)
                    put("position", nextPos++)
                }
                db.insertWithOnConflict("playlist_tracks", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, sha256: String): Boolean {
        return writableDatabase.delete(
            "playlist_tracks",
            "playlist_id = ? AND track_sha256 = ?",
            arrayOf(playlistId.toString(), sha256)
        ) > 0
    }

    fun moveTrack(playlistId: Long?, fromIndex: Int, toIndex: Int): Boolean {
        val current = getTracksForPlaylist(playlistId).toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
            return false
        }
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)

        val db = writableDatabase
        db.beginTransaction()
        try {
            if (playlistId == null) {
                for (idx in current.indices) {
                    val cv = ContentValues().apply { put("sort_order", (idx + 1).toLong()) }
                    db.update("tracks", cv, "sha256 = ?", arrayOf(current[idx].sha256))
                }
            } else {
                // Normalize full playlist positions so prior deletions never cause position collisions
                for (idx in current.indices) {
                    val cv = ContentValues().apply { put("position", idx + 1) }
                    db.update(
                        "playlist_tracks",
                        cv,
                        "playlist_id = ? AND track_sha256 = ?",
                        arrayOf(playlistId.toString(), current[idx].sha256)
                    )
                }
            }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    companion object {
        private const val DB_NAME = "retro_amp.db"
        private const val DB_VERSION = 4
    }
}
