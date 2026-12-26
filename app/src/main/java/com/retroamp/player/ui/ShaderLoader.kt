package com.retroamp.player.ui

import android.content.Context
import android.util.Log
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads GLSL ES 2.0 shader sources from `app/src/main/assets/shaders/`
 * with an in-memory cache so shader compilation does not repeat disk I/O
 * across EGL context recreations.
 */
object ShaderLoader {
    private const val TAG = "ShaderLoader"
    private const val SHADER_DIR = "shaders"

    const val VERTEX_SHADER = "vertex.glsl"
    const val FEEDBACK_FRAGMENT_SHADER = "feedback_fragment.glsl"
    const val COMPOSITE_FRAGMENT_SHADER = "composite_fragment.glsl"
    const val PARTICLE_VERTEX_SHADER = "particle_vertex.glsl"
    const val PARTICLE_FRAGMENT_SHADER = "particle_fragment.glsl"

    private val cache = ConcurrentHashMap<String, String>()

    /**
     * Reads the named shader file from `assets/shaders/<fileName>`.
     * Returns an empty string and logs an error if the asset cannot be read.
     */
    fun load(context: Context, fileName: String): String {
        cache[fileName]?.let { return it }
        val assetPath = "$SHADER_DIR/$fileName"
        return try {
            val source = context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
            cache[fileName] = source
            source
        } catch (e: IOException) {
            Log.e(TAG, "Failed to load shader asset '$assetPath'", e)
            ""
        }
    }

    /** Clears cached shader text (useful for tests or memory pressure). */
    fun clearCache() {
        cache.clear()
    }
}
