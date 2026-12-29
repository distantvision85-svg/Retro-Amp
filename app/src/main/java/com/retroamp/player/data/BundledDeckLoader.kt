package com.retroamp.player.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONObject

/**
 * Loads and contract-validates bundled BLUEPRINT_V4 / BLUEPRINT_V5 player decks
 * packaged inside `app/src/main/assets/decks/<slug>/deck.json`.
 */
object BundledDeckLoader {
    private const val ASSETS_DECKS_DIR = "decks"

    /**
     * Pure-Kotlin parser and shift-left validator for a bundled `deck.json` payload.
     * Rejects retired `SKIN_1TO1` specs and any blueprint failing [BlueprintV4Contract].
     */
    fun parseDeckJson(rawJson: String): RemotePlayerPackSpec? {
        return try {
            val obj = JSONObject(rawJson)
            val spec = RemotePlayerPackSpec.fromJson(obj) ?: return null
            if (spec.archetype.equals("SKIN_1TO1", ignoreCase = true)) return null
            val bp = spec.blueprintV4 ?: return null
            val errors = BlueprintV4Contract.validate(bp)
            if (errors.isNotEmpty()) return null
            spec
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Discovers all valid bundled decks under `assets/decks/<slug>/deck.json`.
     */
    fun listBundledDecks(context: Context): List<RemotePlayerPackSpec> {
        val slugs = try {
            context.assets.list(ASSETS_DECKS_DIR)?.sorted().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val result = mutableListOf<RemotePlayerPackSpec>()
        for (slug in slugs) {
            loadBundledDeck(context, slug)?.let { result.add(it) }
        }
        return result
    }

    /**
     * Loads a single validated bundled deck by slug from `assets/decks/<slug>/deck.json`.
     */
    fun loadBundledDeck(context: Context, slug: String): RemotePlayerPackSpec? {
        return try {
            val path = "$ASSETS_DECKS_DIR/$slug/deck.json"
            val text = context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseDeckJson(text)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Decodes optional transparent WebP/PNG cutout or actor assets inside
     * `assets/decks/<slug>/assets/` keyed by lowercase filename without extension.
     */
    fun loadBundledCutoutAssets(context: Context, slug: String): Map<String, ImageBitmap> {
        val assetSubDir = "$ASSETS_DECKS_DIR/$slug/assets"
        val files = try {
            context.assets.list(assetSubDir).orEmpty()
        } catch (_: Exception) {
            return emptyMap()
        }
        val out = linkedMapOf<String, ImageBitmap>()
        for (name in files) {
            val lower = name.lowercase()
            if (!lower.endsWith(".webp") && !lower.endsWith(".png")) continue
            val key = lower.substringBeforeLast('.')
            try {
                context.assets.open("$assetSubDir/$name").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()?.let { bmp ->
                        out[key] = bmp
                    }
                }
            } catch (_: Exception) {
                // Skip unreadable asset cleanly
            }
        }
        return out
    }
}
