package com.retroamp.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayDeque
import java.util.UUID
import kotlin.math.max
import kotlin.math.sqrt

enum class SpriteStateTag(val label: String) {
    AUTO("AUTO"),
    IDLE("IDLE"),
    BEAT("BEAT"),
    HAPPY("HAPPY"),
    BLINK("BLINK"),
    PAUSED("PAUSED"),
    TAP("TAP");

    companion object {
        fun fromRaw(raw: String?): SpriteStateTag =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class SpritePlayMode(val label: String) {
    LOOP("LOOP"),
    PING_PONG("PING-PONG"),
    BEAT_REACTIVE("BEAT"),
    STATE_DRIVEN("STATE");

    companion object {
        fun fromRaw(raw: String?): SpritePlayMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LOOP
    }
}

enum class DeckElementSlot(
    val id: String,
    val label: String,
    val isButton: Boolean,
    val defaultGlyph: String
) {
    MASCOT("mascot", "MASCOT", false, "✨"),
    PLAY_BTN("play_btn", "PLAY", true, "▶"),
    PREV_BTN("prev_btn", "PREV", true, "⏮"),
    NEXT_BTN("next_btn", "NEXT", true, "⏭"),
    SHUFFLE_BTN("shuffle_btn", "SHUFFLE", true, "🔀"),
    REPEAT_BTN("repeat_btn", "REPEAT", true, "🔁"),
    FAV_BTN("fav_btn", "FAV", true, "♥"),
    STOP_BTN("stop_btn", "STOP", true, "⏹"),
    LOGO_BADGE("logo_badge", "LOGO", false, "★");

    companion object {
        fun fromId(id: String?): DeckElementSlot =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MASCOT
    }
}

enum class ButtonStylePreset(val label: String) {
    ORIGINAL("ORIGINAL"),
    GLOSSY_PILL("GLOSSY"),
    NEON_RING("NEON"),
    KAWAII_BOW("KAWAII"),
    PIXEL_RETRO("8-BIT"),
    CHROME_GEM("CHROME"),
    HEART_BADGE("HEART"),
    CUSTOM_IMAGE("CUSTOM");

    companion object {
        fun fromRaw(raw: String?): ButtonStylePreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ORIGINAL
    }
}

data class CustomSpriteFrame(
    val id: String,
    val filePath: String,
    val stateTag: SpriteStateTag = SpriteStateTag.AUTO,
    val durationMs: Int = 180,
    val enabled: Boolean = true
)

data class CustomSpriteProfile(
    val deckSlug: String,
    val title: String = "Custom Sprite",
    val elementSlot: String = "mascot",
    val frames: List<CustomSpriteFrame> = emptyList(),
    val playMode: SpritePlayMode = SpritePlayMode.LOOP,
    val scale: Float = 1.0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val bassBounce: Boolean = true,
    val idleBreath: Boolean = true,
    val beatTilt: Boolean = true,
    val tapJump: Boolean = true,
    val sparkleHalo: Boolean = true,
    val bgRemoveEnabled: Boolean = false,
    val bgTolerance: Float = 0.18f,
    val bgFeather: Float = 0.08f,
    val fps: Int = 8,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class CustomElementOverride(
    val slotId: String,
    val buttonStyle: ButtonStylePreset = ButtonStylePreset.ORIGINAL,
    val state1Path: String? = null,
    val state2Path: String? = null,
    val bgRemoveEnabled: Boolean = false,
    val bgTolerance: Float = 0.18f,
    val bgFeather: Float = 0.08f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val pressScale: Float = 0.90f,
    val pressGlow: Boolean = true,
    val customRect: SkinRect? = null
)

data class CustomDeckLayoutConfig(
    val deckSlug: String,
    val elements: Map<String, CustomElementOverride> = emptyMap(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Strictly local, on-device store for user-uploaded custom player sprites, button state images,
 * and per-deck element layouts. Files live exclusively in app-private storage (filesDir/custom_sprites).
 */
object CustomSpriteStore {
    private const val ROOT_DIR_NAME = "custom_sprites"
    private const val OVERRIDES_FILE = "deck_overrides.json"
    private const val ELEMENTS_FILE = "deck_elements.json"
    private const val CATALOG_FILE = "user_player_catalog.json"

    private fun rootDir(context: Context): File =
        File(context.filesDir, ROOT_DIR_NAME).apply { mkdirs() }

    private fun deckDir(context: Context, deckSlug: String): File {
        val safe = deckSlug.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "default" }
        return File(rootDir(context), safe).apply { mkdirs() }
    }

    private fun overridesFile(context: Context): File = File(rootDir(context), OVERRIDES_FILE)
    private fun elementsFile(context: Context): File = File(rootDir(context), ELEMENTS_FILE)
    private fun catalogFile(context: Context): File = File(rootDir(context), CATALOG_FILE)

    private fun overrideKey(deckSlug: String, elementSlot: String): String = "$deckSlug::$elementSlot"

    private fun readJsonFile(file: File): JSONObject {
        if (!file.exists()) return JSONObject()
        return runCatching { JSONObject(file.readText()) }.getOrElse { JSONObject() }
    }

    private fun writeJsonFile(file: File, root: JSONObject) {
        runCatching { file.writeText(root.toString(2)) }
    }

    fun defaultElementRect(layout: RemoteSkinLayout, slot: DeckElementSlot): SkinRect {
        when (slot) {
            DeckElementSlot.SHUFFLE_BTN -> layout.btnShuffle?.let { return it }
            DeckElementSlot.PREV_BTN -> layout.btnPrev?.let { return it }
            DeckElementSlot.PLAY_BTN -> layout.btnPlay?.let { return it }
            DeckElementSlot.NEXT_BTN -> layout.btnNext?.let { return it }
            DeckElementSlot.REPEAT_BTN -> layout.btnRepeat?.let { return it }
            DeckElementSlot.FAV_BTN -> layout.btnFav?.let { return it }
            DeckElementSlot.STOP_BTN -> layout.btnStop?.let { return it }
            else -> {}
        }
        val t = layout.transport
        if (layout.controlStyle == "GAMEBOY") {
            return when (slot) {
                DeckElementSlot.MASCOT -> layout.mascot ?: SkinRect(0.68f, 0.14f, 0.22f, 0.12f)
                DeckElementSlot.PREV_BTN -> SkinRect(t.x, t.y, t.w * 0.18f, t.h)
                DeckElementSlot.NEXT_BTN -> SkinRect(t.x + t.w * 0.18f, t.y, t.w * 0.18f, t.h)
                DeckElementSlot.SHUFFLE_BTN -> SkinRect(t.x + t.w * 0.36f, t.y, t.w * 0.14f, t.h)
                DeckElementSlot.REPEAT_BTN -> SkinRect(t.x + t.w * 0.50f, t.y, t.w * 0.14f, t.h)
                DeckElementSlot.PLAY_BTN -> SkinRect(t.x + t.w * 0.64f, t.y, t.w * 0.20f, t.h)
                DeckElementSlot.FAV_BTN -> SkinRect(0.80f, 0.42f, 0.09f, 0.05f)
                DeckElementSlot.STOP_BTN -> SkinRect(t.x + t.w * 0.84f, t.y, t.w * 0.16f, t.h)
                DeckElementSlot.LOGO_BADGE -> SkinRect(0.20f, 0.03f, 0.60f, 0.08f)
            }
        }
        return when (slot) {
            DeckElementSlot.MASCOT -> layout.mascot ?: SkinRect(0.74f, 0.22f, 0.20f, 0.13f)
            DeckElementSlot.SHUFFLE_BTN -> SkinRect(t.x, t.y, t.w * 0.18f, t.h)
            DeckElementSlot.PREV_BTN -> SkinRect(t.x + t.w * 0.18f, t.y, t.w * 0.19f, t.h)
            DeckElementSlot.PLAY_BTN -> SkinRect(t.x + t.w * 0.37f, t.y, t.w * 0.26f, t.h)
            DeckElementSlot.NEXT_BTN -> SkinRect(t.x + t.w * 0.63f, t.y, t.w * 0.19f, t.h)
            DeckElementSlot.REPEAT_BTN -> SkinRect(t.x + t.w * 0.82f, t.y, t.w * 0.18f, t.h)
            DeckElementSlot.FAV_BTN -> SkinRect(0.80f, 0.42f, 0.09f, 0.05f)
            DeckElementSlot.STOP_BTN -> SkinRect(t.x + t.w * 0.82f, t.y, t.w * 0.16f, t.h)
            DeckElementSlot.LOGO_BADGE -> SkinRect(0.22f, 0.03f, 0.56f, 0.085f)
        }
    }

    private fun updateCatalogIndex(context: Context, profile: CustomSpriteProfile, remove: Boolean = false) {
        val f = catalogFile(context)
        val root = readJsonFile(f)
        val items = root.optJSONArray("entries") ?: JSONArray()
        val key = overrideKey(profile.deckSlug, profile.elementSlot)
        val filtered = JSONArray()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            if (obj.optString("key") != key) filtered.put(obj)
        }
        if (!remove) {
            filtered.put(
                JSONObject().apply {
                    put("key", key)
                    put("deckSlug", profile.deckSlug)
                    put("elementSlot", profile.elementSlot)
                    put("title", profile.title)
                    put("frameCount", profile.frames.size)
                    put("playMode", profile.playMode.name)
                    put("updatedAtMs", profile.updatedAtMs)
                }
            )
        }
        root.put("schemaVersion", 2)
        root.put("entries", filtered)
        writeJsonFile(f, root)
    }

    fun loadProfile(context: Context, deckSlug: String, elementSlot: String = "mascot"): CustomSpriteProfile? {
        val root = readJsonFile(overridesFile(context))
        val obj = root.optJSONObject(overrideKey(deckSlug, elementSlot)) ?: return null
        return profileFromJson(obj)
    }

    fun saveProfile(context: Context, profile: CustomSpriteProfile) {
        val updated = profile.copy(updatedAtMs = System.currentTimeMillis())
        val root = readJsonFile(overridesFile(context))
        root.put(overrideKey(updated.deckSlug, updated.elementSlot), profileToJson(updated))
        writeJsonFile(overridesFile(context), root)
        updateCatalogIndex(context, updated, remove = false)
    }

    fun deleteProfile(context: Context, deckSlug: String, elementSlot: String = "mascot") {
        val root = readJsonFile(overridesFile(context))
        val key = overrideKey(deckSlug, elementSlot)
        val existing = root.optJSONObject(key)?.let { profileFromJson(it) }
        root.remove(key)
        writeJsonFile(overridesFile(context), root)
        if (existing != null) {
            updateCatalogIndex(context, existing, remove = true)
            existing.frames.forEach { frame -> safeDeleteLocalFile(context, frame.filePath) }
        }
    }

    fun loadDeckConfig(context: Context, deckSlug: String): CustomDeckLayoutConfig {
        val root = readJsonFile(elementsFile(context))
        val obj = root.optJSONObject(deckSlug) ?: return CustomDeckLayoutConfig(deckSlug = deckSlug)
        return deckConfigFromJson(deckSlug, obj)
    }

    fun saveDeckConfig(context: Context, config: CustomDeckLayoutConfig) {
        val updated = config.copy(updatedAtMs = System.currentTimeMillis())
        val root = readJsonFile(elementsFile(context))
        root.put(updated.deckSlug, deckConfigToJson(updated))
        writeJsonFile(elementsFile(context), root)
    }

    fun deleteDeckConfig(context: Context, deckSlug: String) {
        val root = readJsonFile(elementsFile(context))
        val existing = root.optJSONObject(deckSlug)?.let { deckConfigFromJson(deckSlug, it) }
        root.remove(deckSlug)
        writeJsonFile(elementsFile(context), root)
        existing?.elements?.values?.forEach { elem ->
            elem.state1Path?.let { safeDeleteLocalFile(context, it) }
            elem.state2Path?.let { safeDeleteLocalFile(context, it) }
        }
    }

    private fun safeDeleteLocalFile(context: Context, path: String) {
        runCatching {
            val f = File(path)
            if (f.exists() && f.canonicalPath.startsWith(rootDir(context).canonicalPath)) {
                f.delete()
            }
        }
    }

    suspend fun importSingleImageFromUri(
        context: Context,
        deckSlug: String,
        prefix: String,
        uri: Uri,
        maxSide: Int = 512
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxSide * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val scaled = if (max(rawBmp.width, rawBmp.height) > maxSide) {
                val ratio = maxSide.toFloat() / max(rawBmp.width, rawBmp.height).toFloat()
                val tw = (rawBmp.width * ratio).toInt().coerceAtLeast(1)
                val th = (rawBmp.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rawBmp, tw, th, true).also {
                    if (it !== rawBmp) rawBmp.recycle()
                }
            } else {
                rawBmp
            }

            val id = UUID.randomUUID().toString().take(8)
            val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val outFile = File(deckDir(context, deckSlug), "${safePrefix}_${System.currentTimeMillis()}_$id.png")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            scaled.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun importFrameFromUri(
        context: Context,
        deckSlug: String,
        uri: Uri,
        defaultStateTag: SpriteStateTag = SpriteStateTag.AUTO,
        defaultDurationMs: Int = 180
    ): CustomSpriteFrame? {
        val path = importSingleImageFromUri(context, deckSlug, "frame", uri, maxSide = 640) ?: return null
        return CustomSpriteFrame(
            id = UUID.randomUUID().toString().take(8),
            filePath = path,
            stateTag = defaultStateTag,
            durationMs = defaultDurationMs,
            enabled = true
        )
    }

    suspend fun decodeProcessedFrame(
        filePath: String,
        bgRemoveEnabled: Boolean,
        bgTolerance: Float,
        bgFeather: Float,
        maxDim: Int = 512
    ): Bitmap? = withContext(Dispatchers.Default) {
        val file = File(filePath)
        if (!file.exists()) return@withContext null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = bgRemoveEnabled
        }
        val src = BitmapFactory.decodeFile(filePath, opts) ?: return@withContext null
        val bmp = if (max(src.width, src.height) > maxDim) {
            val r = maxDim.toFloat() / max(src.width, src.height).toFloat()
            val nw = (src.width * r).toInt().coerceAtLeast(1)
            val nh = (src.height * r).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(src, nw, nh, true).also {
                if (it !== src) src.recycle()
            }
        } else {
            src
        }

        if (!bgRemoveEnabled) return@withContext bmp
        applyBorderFloodCutout(bmp, bgTolerance.coerceIn(0.04f, 0.58f), bgFeather.coerceIn(0f, 0.28f))
    }

    private fun applyBorderFloodCutout(source: Bitmap, tolerance: Float, feather: Float): Bitmap {
        val w = source.width
        val h = source.height
        val mutable = if (source.isMutable) source else source.copy(Bitmap.Config.ARGB_8888, true).also {
            source.recycle()
        }
        val pixels = IntArray(w * h)
        mutable.getPixels(pixels, 0, w, 0, 0, w, h)

        val cornerIndices = intArrayOf(0, w - 1, (h - 1) * w, h * w - 1)
        val transparentCorners = cornerIndices.count { AndroidColor.alpha(pixels[it]) < 40 }
        if (transparentCorners >= 3) return mutable

        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        for (idx in cornerIndices) {
            val c = pixels[idx]
            sumR += AndroidColor.red(c)
            sumG += AndroidColor.green(c)
            sumB += AndroidColor.blue(c)
        }
        val bgR = sumR / 4f
        val bgG = sumG / 4f
        val bgB = sumB / 4f

        val maxDist = 441.67f
        val hardThreshold = tolerance * maxDist
        val softThreshold = (tolerance + feather) * maxDist

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>(w * 2 + h * 2)

        fun tryPush(x: Int, y: Int) {
            val idx = y * w + x
            if (!visited[idx]) {
                visited[idx] = true
                queue.add(idx)
            }
        }

        for (x in 0 until w) {
            tryPush(x, 0)
            tryPush(x, h - 1)
        }
        for (y in 0 until h) {
            tryPush(0, y)
            tryPush(w - 1, y)
        }

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val c = pixels[idx]
            val a = AndroidColor.alpha(c)
            if (a == 0) continue

            val dr = AndroidColor.red(c) - bgR
            val dg = AndroidColor.green(c) - bgG
            val db = AndroidColor.blue(c) - bgB
            val dist = sqrt(dr * dr + dg * dg + db * db)

            if (dist <= hardThreshold) {
                pixels[idx] = c and 0x00FFFFFF
                val x = idx % w
                val y = idx / w
                if (x > 0) tryPush(x - 1, y)
                if (x < w - 1) tryPush(x + 1, y)
                if (y > 0) tryPush(x, y - 1)
                if (y < h - 1) tryPush(x, y + 1)
            } else if (dist <= softThreshold && feather > 0.001f) {
                val t = ((dist - hardThreshold) / (softThreshold - hardThreshold)).coerceIn(0f, 1f)
                val newAlpha = (a * t).toInt().coerceIn(0, 255)
                pixels[idx] = (newAlpha shl 24) or (c and 0x00FFFFFF)
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (mutable !== out) mutable.recycle()
        return out
    }

    private fun profileToJson(p: CustomSpriteProfile): JSONObject {
        val framesArr = JSONArray()
        p.frames.forEach { f ->
            framesArr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("filePath", f.filePath)
                    put("stateTag", f.stateTag.name)
                    put("durationMs", f.durationMs)
                    put("enabled", f.enabled)
                }
            )
        }
        return JSONObject().apply {
            put("deckSlug", p.deckSlug)
            put("title", p.title)
            put("elementSlot", p.elementSlot)
            put("frames", framesArr)
            put("playMode", p.playMode.name)
            put("scale", p.scale.toDouble())
            put("offsetX", p.offsetX.toDouble())
            put("offsetY", p.offsetY.toDouble())
            put("rotationDeg", p.rotationDeg.toDouble())
            put("flipH", p.flipH)
            put("flipV", p.flipV)
            put("bassBounce", p.bassBounce)
            put("idleBreath", p.idleBreath)
            put("beatTilt", p.beatTilt)
            put("tapJump", p.tapJump)
            put("sparkleHalo", p.sparkleHalo)
            put("bgRemoveEnabled", p.bgRemoveEnabled)
            put("bgTolerance", p.bgTolerance.toDouble())
            put("bgFeather", p.bgFeather.toDouble())
            put("fps", p.fps)
            put("updatedAtMs", p.updatedAtMs)
        }
    }

    private fun profileFromJson(obj: JSONObject): CustomSpriteProfile? {
        val deckSlug = obj.optString("deckSlug").takeIf { it.isNotBlank() } ?: return null
        val arr = obj.optJSONArray("frames") ?: JSONArray()
        val frames = mutableListOf<CustomSpriteFrame>()
        for (i in 0 until arr.length()) {
            val fo = arr.optJSONObject(i) ?: continue
            val path = fo.optString("filePath")
            if (path.isBlank() || !File(path).exists()) continue
            frames.add(
                CustomSpriteFrame(
                    id = fo.optString("id", UUID.randomUUID().toString().take(8)),
                    filePath = path,
                    stateTag = SpriteStateTag.fromRaw(fo.optString("stateTag")),
                    durationMs = fo.optInt("durationMs", 180).coerceIn(40, 2000),
                    enabled = fo.optBoolean("enabled", true)
                )
            )
        }
        return CustomSpriteProfile(
            deckSlug = deckSlug,
            title = obj.optString("title", "Custom Sprite"),
            elementSlot = obj.optString("elementSlot", "mascot"),
            frames = frames,
            playMode = SpritePlayMode.fromRaw(obj.optString("playMode")),
            scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.35f, 2.5f),
            offsetX = obj.optDouble("offsetX", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
            offsetY = obj.optDouble("offsetY", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
            rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat().coerceIn(-45f, 45f),
            flipH = obj.optBoolean("flipH", false),
            flipV = obj.optBoolean("flipV", false),
            bassBounce = obj.optBoolean("bassBounce", true),
            idleBreath = obj.optBoolean("idleBreath", true),
            beatTilt = obj.optBoolean("beatTilt", true),
            tapJump = obj.optBoolean("tapJump", true),
            sparkleHalo = obj.optBoolean("sparkleHalo", true),
            bgRemoveEnabled = obj.optBoolean("bgRemoveEnabled", false),
            bgTolerance = obj.optDouble("bgTolerance", 0.18).toFloat().coerceIn(0.04f, 0.58f),
            bgFeather = obj.optDouble("bgFeather", 0.08).toFloat().coerceIn(0f, 0.28f),
            fps = obj.optInt("fps", 8).coerceIn(1, 24),
            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
        )
    }

    private fun deckConfigToJson(cfg: CustomDeckLayoutConfig): JSONObject {
        val elemsObj = JSONObject()
        cfg.elements.forEach { (slotId, elem) ->
            elemsObj.put(
                slotId,
                JSONObject().apply {
                    put("slotId", elem.slotId)
                    put("buttonStyle", elem.buttonStyle.name)
                    if (!elem.state1Path.isNullOrBlank()) put("state1Path", elem.state1Path)
                    if (!elem.state2Path.isNullOrBlank()) put("state2Path", elem.state2Path)
                    put("bgRemoveEnabled", elem.bgRemoveEnabled)
                    put("bgTolerance", elem.bgTolerance.toDouble())
                    put("bgFeather", elem.bgFeather.toDouble())
                    put("scale", elem.scale.toDouble())
                    put("rotationDeg", elem.rotationDeg.toDouble())
                    put("flipH", elem.flipH)
                    put("pressScale", elem.pressScale.toDouble())
                    put("pressGlow", elem.pressGlow)
                    elem.customRect?.let { r ->
                        put(
                            "customRect",
                            JSONObject().apply {
                                put("x", r.x.toDouble())
                                put("y", r.y.toDouble())
                                put("w", r.w.toDouble())
                                put("h", r.h.toDouble())
                            }
                        )
                    }
                }
            )
        }
        return JSONObject().apply {
            put("deckSlug", cfg.deckSlug)
            put("elements", elemsObj)
            put("updatedAtMs", cfg.updatedAtMs)
        }
    }

    private fun deckConfigFromJson(deckSlug: String, obj: JSONObject): CustomDeckLayoutConfig {
        val elemsObj = obj.optJSONObject("elements") ?: JSONObject()
        val map = mutableMapOf<String, CustomElementOverride>()
        val keys = elemsObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val eo = elemsObj.optJSONObject(k) ?: continue
            val s1 = eo.optString("state1Path").takeIf { it.isNotBlank() && File(it).exists() }
            val s2 = eo.optString("state2Path").takeIf { it.isNotBlank() && File(it).exists() }
            val rectObj = eo.optJSONObject("customRect")
            val rect = if (rectObj != null) {
                SkinRect(
                    x = rectObj.optDouble("x", 0.0).toFloat().coerceIn(0f, 0.96f),
                    y = rectObj.optDouble("y", 0.0).toFloat().coerceIn(0f, 0.96f),
                    w = rectObj.optDouble("w", 0.16).toFloat().coerceIn(0.04f, 0.95f),
                    h = rectObj.optDouble("h", 0.08).toFloat().coerceIn(0.03f, 0.95f)
                )
            } else null
            map[k] = CustomElementOverride(
                slotId = eo.optString("slotId", k),
                buttonStyle = ButtonStylePreset.fromRaw(eo.optString("buttonStyle")),
                state1Path = s1,
                state2Path = s2,
                bgRemoveEnabled = eo.optBoolean("bgRemoveEnabled", false),
                bgTolerance = eo.optDouble("bgTolerance", 0.18).toFloat().coerceIn(0.04f, 0.58f),
                bgFeather = eo.optDouble("bgFeather", 0.08).toFloat().coerceIn(0f, 0.28f),
                scale = eo.optDouble("scale", 1.0).toFloat().coerceIn(0.4f, 2.2f),
                rotationDeg = eo.optDouble("rotationDeg", 0.0).toFloat().coerceIn(-45f, 45f),
                flipH = eo.optBoolean("flipH", false),
                pressScale = eo.optDouble("pressScale", 0.90).toFloat().coerceIn(0.70f, 1.18f),
                pressGlow = eo.optBoolean("pressGlow", true),
                customRect = rect
            )
        }
        return CustomDeckLayoutConfig(
            deckSlug = deckSlug,
            elements = map,
            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
        )
    }

    fun resolveActiveFrameIndex(
        enabledFrames: List<CustomSpriteFrame>,
        playMode: SpritePlayMode,
        elapsedMs: Long,
        isPlaying: Boolean,
        bassEnergy: Float,
        happyTicks: Int,
        fps: Int,
        isTouched: Boolean = false
    ): Int {
        if (enabledFrames.isEmpty()) return -1
        if (enabledFrames.size == 1) return 0

        if (isTouched || happyTicks > 0) {
            val tapIdx = enabledFrames.indexOfFirst { it.stateTag == SpriteStateTag.TAP || it.stateTag == SpriteStateTag.HAPPY }
            if (tapIdx >= 0) return tapIdx
        }

        if (playMode == SpritePlayMode.STATE_DRIVEN) {
            if (!isPlaying) {
                val pausedIdx = enabledFrames.indexOfFirst { it.stateTag == SpriteStateTag.PAUSED || it.stateTag == SpriteStateTag.IDLE }
                if (pausedIdx >= 0) return pausedIdx
            }
            if (bassEnergy > 0.42f) {
                val beatIdx = enabledFrames.indexOfFirst { it.stateTag == SpriteStateTag.BEAT || it.stateTag == SpriteStateTag.HAPPY }
                if (beatIdx >= 0) return beatIdx
            }
            val cycleMs = elapsedMs % 4200L
            if (cycleMs in 3950L..4160L) {
                val blinkIdx = enabledFrames.indexOfFirst { it.stateTag == SpriteStateTag.BLINK }
                if (blinkIdx >= 0) return blinkIdx
            }
            val idleIdx = enabledFrames.indexOfFirst { it.stateTag == SpriteStateTag.IDLE }
            if (idleIdx >= 0) return idleIdx
        }

        if (playMode == SpritePlayMode.BEAT_REACTIVE) {
            val speedBoost = if (isPlaying) 1f + bassEnergy * 2.2f else 0.4f
            val stepMs = (1000f / fps.coerceIn(1, 24) / speedBoost).toLong().coerceAtLeast(45L)
            return ((elapsedMs / stepMs) % enabledFrames.size).toInt()
        }

        val totalDuration = enabledFrames.sumOf { it.durationMs.coerceAtLeast(40) }.toLong().coerceAtLeast(40L)
        if (playMode == SpritePlayMode.PING_PONG && enabledFrames.size >= 3) {
            val cycle = totalDuration * 2L
            val pos = elapsedMs % cycle
            val effective = if (pos < totalDuration) pos else (cycle - pos - 1L).coerceAtLeast(0L)
            var acc = 0L
            for (i in enabledFrames.indices) {
                acc += enabledFrames[i].durationMs.coerceAtLeast(40)
                if (effective < acc) return i
            }
            return enabledFrames.lastIndex
        }

        val pos = elapsedMs % totalDuration
        var acc = 0L
        for (i in enabledFrames.indices) {
            acc += enabledFrames[i].durationMs.coerceAtLeast(40)
            if (pos < acc) return i
        }
        return 0
    }
}
