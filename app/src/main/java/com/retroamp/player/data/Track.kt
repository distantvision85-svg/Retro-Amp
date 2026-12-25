package com.retroamp.player.data

data class Track(
    val sha256: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val filePath: String,
    val mimeType: String,
    val isVideo: Boolean,
    val bitrateKbps: Int,
    val sampleRateKhz: Int,
    val addedAt: Long,
    val isStream: Boolean = false,
    val streamUrl: String = "",
    val album: String = "",
    val isFavorite: Boolean = false,
    val isExternalUri: Boolean = false
) {
    val displayLabel: String
        get() = if (artist.isNotBlank() && artist != "Unknown Artist") {
            "$artist - $title"
        } else {
            title
        }
}
