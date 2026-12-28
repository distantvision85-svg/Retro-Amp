package com.retroamp.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Memory-safe embedded album art extractor with bounded LRU caching.
 * Downsamples cover images via `inSampleSize` and always releases
 * `MediaMetadataRetriever` inside a `finally` block.
 */
object AlbumArtLoader {
    private const val TAG = "AlbumArtLoader"
    private const val MAX_CACHE_BYTES = 4 * 1024 * 1024 // 4 MiB bounded cache
    private const val DEFAULT_MAX_SIZE_PX = 256

    private val cache: LruCache<String, Bitmap> by lazy {
        object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
        }
    }

    /**
     * Pure helper to compute a power-of-two `inSampleSize` so decoded bitmaps
     * stay compact on mobile GPUs and memory budgets.
     */
    internal fun computeInSampleSize(srcWidth: Int, srcHeight: Int, reqSizePx: Int): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || reqSizePx <= 0) return 1
        var inSampleSize = 1
        val maxDim = maxOf(srcWidth, srcHeight)
        while ((maxDim / inSampleSize) > reqSizePx * 2) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    /**
     * Returns true when a track URI may contain local embedded cover art.
     * Remote HTTP/HTTPS radio streams are skipped to avoid blocking on network metadata.
     */
    internal fun isLocalArtCandidate(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        val lower = uriString.trim().lowercase()
        return lower.startsWith("content://") ||
            lower.startsWith("file://") ||
            lower.startsWith("/")
    }

    /**
     * Extracts and caches embedded cover art for a local audio URI off the main thread.
     * Returns `null` when unavailable or if decoding fails.
     */
    suspend fun load(
        context: Context,
        uriString: String?,
        maxSizePx: Int = DEFAULT_MAX_SIZE_PX
    ): Bitmap? {
        if (uriString == null || !isLocalArtCandidate(uriString)) return null
        val key = "$uriString@$maxSizePx"
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            val retriever = MediaMetadataRetriever()
            try {
                val uri = Uri.parse(uriString)
                if (uriString.startsWith("/")) {
                    retriever.setDataSource(uriString)
                } else {
                    retriever.setDataSource(context, uri)
                }
                val raw = retriever.embeddedPicture ?: return@withContext null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size, decodeOpts)
                if (bitmap != null) {
                    cache.put(key, bitmap)
                }
                bitmap
            } catch (e: Exception) {
                Log.w(TAG, "Unable to extract embedded art for $uriString: ${e.message}")
                null
            } finally {
                try {
                    retriever.release()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to release MediaMetadataRetriever: ${e.message}")
                }
            }
        }
    }

    /** Clears all cached cover art bitmaps. */
    fun clearCache() {
        cache.evictAll()
    }
}
