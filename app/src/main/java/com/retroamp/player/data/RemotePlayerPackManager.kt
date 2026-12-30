package com.retroamp.player.data

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.retroamp.player.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class SkinRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("x", x.toDouble())
        put("y", y.toDouble())
        put("w", w.toDouble())
        put("h", h.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?, fallback: SkinRect): SkinRect {
            if (obj == null) return fallback
            return SkinRect(
                x = obj.optDouble("x", fallback.x.toDouble()).toFloat().coerceIn(0f, 1f),
                y = obj.optDouble("y", fallback.y.toDouble()).toFloat().coerceIn(0f, 1f),
                w = obj.optDouble("w", fallback.w.toDouble()).toFloat().coerceIn(0.02f, 1f),
                h = obj.optDouble("h", fallback.h.toDouble()).toFloat().coerceIn(0.02f, 1f)
            )
        }

        fun optFromJson(obj: JSONObject?): SkinRect? {
            if (obj == null) return null
            return SkinRect(
                x = obj.optDouble("x", 0.0).toFloat().coerceIn(0f, 1f),
                y = obj.optDouble("y", 0.0).toFloat().coerceIn(0f, 1f),
                w = obj.optDouble("w", 0.12).toFloat().coerceIn(0.02f, 1f),
                h = obj.optDouble("h", 0.08).toFloat().coerceIn(0.02f, 1f)
            )
        }
    }
}

data class RemoteSkinLayout(
    val lcd: SkinRect,
    val vis: SkinRect,
    val seek: SkinRect? = null,
    val transport: SkinRect,
    val eq: SkinRect? = null,
    val queue: SkinRect? = null,
    val volume: SkinRect? = null,
    val mascot: SkinRect? = null,
    val mascotStyle: String = "NONE",
    val vuLeft: SkinRect? = null,
    val vuRight: SkinRect? = null,
    val vuStyle: String = "NONE",
    val fxStyle: String = "SPARKLES",
    val visStyle: String = "WAVEFORM",
    val controlStyle: String = "STANDARD",
    val btnShuffle: SkinRect? = null,
    val btnPrev: SkinRect? = null,
    val btnPlay: SkinRect? = null,
    val btnNext: SkinRect? = null,
    val btnRepeat: SkinRect? = null,
    val btnFav: SkinRect? = null,
    val btnStop: SkinRect? = null,
    val eqBandCount: Int = 5
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("lcd", lcd.toJson())
        put("vis", vis.toJson())
        seek?.let { put("seek", it.toJson()) }
        put("transport", transport.toJson())
        eq?.let { put("eq", it.toJson()) }
        queue?.let { put("queue", it.toJson()) }
        volume?.let { put("volume", it.toJson()) }
        mascot?.let { put("mascot", it.toJson()) }
        put("mascotStyle", mascotStyle)
        vuLeft?.let { put("vuLeft", it.toJson()) }
        vuRight?.let { put("vuRight", it.toJson()) }
        put("vuStyle", vuStyle)
        put("fxStyle", fxStyle)
        put("visStyle", visStyle)
        put("controlStyle", controlStyle)
        btnShuffle?.let { put("btnShuffle", it.toJson()) }
        btnPrev?.let { put("btnPrev", it.toJson()) }
        btnPlay?.let { put("btnPlay", it.toJson()) }
        btnNext?.let { put("btnNext", it.toJson()) }
        btnRepeat?.let { put("btnRepeat", it.toJson()) }
        btnFav?.let { put("btnFav", it.toJson()) }
        btnStop?.let { put("btnStop", it.toJson()) }
        put("eqBandCount", eqBandCount)
    }

    companion object {
        fun defaultLayout() = RemoteSkinLayout(
            lcd = SkinRect(0.16f, 0.13f, 0.68f, 0.07f),
            vis = SkinRect(0.10f, 0.25f, 0.80f, 0.19f),
            seek = SkinRect(0.10f, 0.46f, 0.80f, 0.035f),
            transport = SkinRect(0.08f, 0.53f, 0.84f, 0.095f),
            eq = SkinRect(0.09f, 0.67f, 0.82f, 0.10f),
            queue = SkinRect(0.08f, 0.82f, 0.84f, 0.14f),
            volume = null,
            mascot = null,
            mascotStyle = "NONE",
            vuLeft = null,
            vuRight = null,
            vuStyle = "NONE",
            fxStyle = "SPARKLES",
            visStyle = "WAVEFORM",
            controlStyle = "STANDARD"
        )

        fun fromJson(obj: JSONObject?): RemoteSkinLayout? {
            if (obj == null) return null
            val def = defaultLayout()
            return RemoteSkinLayout(
                lcd = SkinRect.fromJson(obj.optJSONObject("lcd"), def.lcd),
                vis = SkinRect.fromJson(obj.optJSONObject("vis"), def.vis),
                seek = SkinRect.optFromJson(obj.optJSONObject("seek")),
                transport = SkinRect.fromJson(obj.optJSONObject("transport"), def.transport),
                eq = SkinRect.optFromJson(obj.optJSONObject("eq")),
                queue = SkinRect.optFromJson(obj.optJSONObject("queue")),
                volume = SkinRect.optFromJson(obj.optJSONObject("volume")),
                mascot = SkinRect.optFromJson(obj.optJSONObject("mascot")),
                mascotStyle = obj.optString("mascotStyle", "NONE").trim().uppercase().ifBlank { "NONE" },
                vuLeft = SkinRect.optFromJson(obj.optJSONObject("vuLeft")),
                vuRight = SkinRect.optFromJson(obj.optJSONObject("vuRight")),
                vuStyle = obj.optString("vuStyle", "NONE").trim().uppercase().ifBlank { "NONE" },
                fxStyle = obj.optString("fxStyle", "SPARKLES").trim().uppercase().ifBlank { "SPARKLES" },
                visStyle = obj.optString("visStyle", "WAVEFORM").trim().uppercase().ifBlank { "WAVEFORM" },
                controlStyle = obj.optString("controlStyle", "STANDARD").trim().uppercase().ifBlank { "STANDARD" },
                btnShuffle = SkinRect.optFromJson(obj.optJSONObject("btnShuffle")),
                btnPrev = SkinRect.optFromJson(obj.optJSONObject("btnPrev")),
                btnPlay = SkinRect.optFromJson(obj.optJSONObject("btnPlay")),
                btnNext = SkinRect.optFromJson(obj.optJSONObject("btnNext")),
                btnRepeat = SkinRect.optFromJson(obj.optJSONObject("btnRepeat")),
                btnFav = SkinRect.optFromJson(obj.optJSONObject("btnFav")),
                btnStop = SkinRect.optFromJson(obj.optJSONObject("btnStop")),
                eqBandCount = obj.optInt("eqBandCount", 5).coerceIn(3, 10)
            )
        }
    }
}

data class RemotePackPalette(
    val shellTop: Long,
    val shellMid: Long,
    val shellBottom: Long,
    val borderAccent: Long,
    val primaryAccent: Long,
    val secondaryAccent: Long,
    val screenBg: Long,
    val textPrimary: Long,
    val textSecondary: Long,
    val lightMode: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("shellTop", formatHex(shellTop))
        put("shellMid", formatHex(shellMid))
        put("shellBottom", formatHex(shellBottom))
        put("borderAccent", formatHex(borderAccent))
        put("primaryAccent", formatHex(primaryAccent))
        put("secondaryAccent", formatHex(secondaryAccent))
        put("screenBg", formatHex(screenBg))
        put("textPrimary", formatHex(textPrimary))
        put("textSecondary", formatHex(textSecondary))
        put("lightMode", lightMode)
    }

    companion object {
        private fun formatHex(argb: Long): String = "#%08X".format(argb and 0xFFFFFFFFL)

        fun parseHex(raw: String?, fallback: Long): Long {
            val cleaned = raw?.trim()?.removePrefix("#") ?: return fallback
            return when (cleaned.length) {
                6 -> (0xFF000000L or (cleaned.toLongOrNull(16) ?: return fallback))
                8 -> cleaned.toLongOrNull(16) ?: fallback
                else -> fallback
            }
        }

        fun fromJson(obj: JSONObject?): RemotePackPalette {
            if (obj == null) return defaultDark()
            val shellBg = obj.optString("shellBg")
            val panelBg = obj.optString("panelBg")
            return RemotePackPalette(
                shellTop = parseHex(obj.optString("shellTop").ifBlank { shellBg }, 0xFF1A1426L),
                shellMid = parseHex(obj.optString("shellMid").ifBlank { panelBg.ifBlank { shellBg } }, 0xFF120E1CL),
                shellBottom = parseHex(obj.optString("shellBottom").ifBlank { shellBg }, 0xFF0B0812L),
                borderAccent = parseHex(obj.optString("borderAccent").ifBlank { obj.optString("accent2") }, 0xFF8C52FFL),
                primaryAccent = parseHex(obj.optString("primaryAccent").ifBlank { obj.optString("accent") }, 0xFFFF3DA5L),
                secondaryAccent = parseHex(obj.optString("secondaryAccent").ifBlank { obj.optString("accent2") }, 0xFF00E5FFL),
                screenBg = parseHex(obj.optString("screenBg"), 0xFF090710L),
                textPrimary = parseHex(obj.optString("textPrimary"), 0xFFFFFFFFL),
                textSecondary = parseHex(obj.optString("textSecondary").ifBlank { obj.optString("textMuted") }, 0xFFB8A6D9L),
                lightMode = obj.optBoolean("lightMode", false)
            )
        }

        fun defaultDark() = RemotePackPalette(
            shellTop = 0xFF1A1426L,
            shellMid = 0xFF120E1CL,
            shellBottom = 0xFF0B0812L,
            borderAccent = 0xFF8C52FFL,
            primaryAccent = 0xFFFF3DA5L,
            secondaryAccent = 0xFF00E5FFL,
            screenBg = 0xFF090710L,
            textPrimary = 0xFFFFFFFFL,
            textSecondary = 0xFFB8A6D9L,
            lightMode = false
        )
    }
}

data class RemotePlayerPackSpec(
    val slug: String,
    val name: String,
    val shortLabel: String,
    val category: String,
    val version: Int,
    val author: String,
    val description: String,
    val archetype: String,
    val palette: RemotePackPalette,
    val assets: Map<String, String>,
    val layout: RemoteSkinLayout? = null,
    val blueprint: DeckBlueprintSpec? = null,
    val blueprintV4: BlueprintV4Spec? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("slug", slug)
        put("name", name)
        put("shortLabel", shortLabel)
        put("category", category)
        put("version", version)
        put("author", author)
        put("description", description)
        put("archetype", archetype)
        put("palette", palette.toJson())
        val assetsObj = JSONObject()
        assets.forEach { (k, v) -> assetsObj.put(k, v) }
        put("assets", assetsObj)
        layout?.let { put("layout", it.toJson()) }
        blueprint?.let { put("blueprint", it.toJson()) }
        blueprintV4?.let { put("blueprintV4", it.toJson()) }
    }

    companion object {
        private val VALID_SLUG = Regex("^[a-z0-9][a-z0-9_-]{1,48}$")

        fun fromJson(obj: JSONObject): RemotePlayerPackSpec? {
            val slug = obj.optString("slug").trim().lowercase()
            if (!VALID_SLUG.matches(slug)) return null
            val name = obj.optString("name").trim().ifBlank { slug }
            val shortLabel = obj.optString("shortLabel").trim().ifBlank { name.take(10).uppercase() }
            val category = obj.optString("category").trim().ifBlank { "REMOTE" }
            val version = obj.optInt("version", 1).coerceAtLeast(1)
            val author = obj.optString("author").trim().ifBlank { "Ultra-Amp" }
            val description = obj.optString("description").trim()
            val archetype = obj.optString("archetype").trim().uppercase().ifBlank { "NEON_HUD" }
            val palette = RemotePackPalette.fromJson(obj.optJSONObject("palette"))
            val assetsMap = linkedMapOf<String, String>()
            val assetsObj = obj.optJSONObject("assets")
            if (assetsObj != null) {
                val keys = assetsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next().trim().lowercase()
                    val url = assetsObj.optString(key).trim()
                    if (key.isNotEmpty() && url.startsWith("https://")) {
                        assetsMap[key] = url
                    }
                }
            }
            val layout = RemoteSkinLayout.fromJson(obj.optJSONObject("layout"))
            val blueprint = DeckBlueprintSpec.fromJson(obj.optJSONObject("blueprint"))
            val blueprintV4 = BlueprintV4Spec.fromJson(obj.optJSONObject("blueprintV4"))
            return RemotePlayerPackSpec(
                slug = slug,
                name = name,
                shortLabel = shortLabel,
                category = category,
                version = version,
                author = author,
                description = description,
                archetype = archetype,
                palette = palette,
                assets = assetsMap,
                layout = layout,
                blueprint = blueprint,
                blueprintV4 = blueprintV4
            )
        }
    }
}

data class InstalledRemotePack(
    val spec: RemotePlayerPackSpec,
    val localAssets: Map<String, File>
)

/**
 * Downloads, caches, verifies, and loads on-demand HD Remote Player Packs
 * (including 1:1 Skin Backdrop + Interactive Hit-Zone & Live Animation Decks).
 */
object RemotePlayerPackManager {

    const val DEFAULT_MANIFEST_URL =
        "https://raw.githubusercontent.com/distantvision85-svg/Ultra-Amp/main/player-packs/manifest.json"

    private const val PACKS_ROOT_DIR = "player_packs"
    private const val MANIFEST_CACHE_FILE = "manifest_cache.json"
    private const val MAX_ASSET_BYTES = 2L * 1024L * 1024L // 2 MB cap per asset

    private val bitmapCacheKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 12L)
        .toInt()
        .coerceIn(8 * 1024, 32 * 1024)
    private val bitmapCache = object : LruCache<String, ImageBitmap>(bitmapCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
                .toInt()
                .coerceAtLeast(1)
        }
    }

    private fun packsDir(context: Context): File =
        File(context.filesDir, PACKS_ROOT_DIR).apply { mkdirs() }

    private fun packDir(context: Context, slug: String): File =
        File(packsDir(context), slug)

    suspend fun fetchManifest(
        context: Context,
        manifestUrl: String = DEFAULT_MANIFEST_URL
    ): Result<List<RemotePlayerPackSpec>> = withContext(Dispatchers.IO) {
        runCatching {
            val parsedUrl = URL(manifestUrl)
            require(parsedUrl.protocol.equals("https", ignoreCase = true)) {
                "Manifest URL must use HTTPS"
            }
            val conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Ultra-Amp/${BuildConfig.VERSION_NAME}")
            }
            val body = try {
                val code = conn.responseCode
                if (code !in 200..299) error("HTTP $code")
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val packs = parseManifestJson(body)
            runCatching {
                File(packsDir(context), MANIFEST_CACHE_FILE).writeText(body)
            }
            packs
        }
    }

    fun loadCachedManifest(context: Context): List<RemotePlayerPackSpec> {
        val f = File(packsDir(context), MANIFEST_CACHE_FILE)
        if (!f.isFile) return emptyList()
        return runCatching { parseManifestJson(f.readText()) }.getOrDefault(emptyList())
    }

    private fun parseManifestJson(raw: String): List<RemotePlayerPackSpec> {
        val root = JSONObject(raw)
        val arr: JSONArray = root.optJSONArray("packs") ?: return emptyList()
        val out = mutableListOf<RemotePlayerPackSpec>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            RemotePlayerPackSpec.fromJson(item)?.let { out.add(it) }
        }
        return out
    }

    fun listInstalledPacks(context: Context): List<InstalledRemotePack> {
        val root = packsDir(context)
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir -> loadInstalledPackFromDir(dir) }
            .sortedBy { it.spec.name.lowercase() }
    }

    fun loadInstalledPack(context: Context, slug: String): InstalledRemotePack? {
        if (slug.isBlank()) return null
        val dir = packDir(context, slug.trim().lowercase())
        if (!dir.isDirectory) return null
        return loadInstalledPackFromDir(dir)
    }

    private fun loadInstalledPackFromDir(dir: File): InstalledRemotePack? {
        val specFile = File(dir, "spec.json")
        if (!specFile.isFile) return null
        val spec = runCatching {
            RemotePlayerPackSpec.fromJson(JSONObject(specFile.readText()))
        }.getOrNull() ?: return null
        // Auto-purge legacy SKIN_1TO1 / static-image overlay caches so only native BLUEPRINT decks load
        if (spec.archetype != "BLUEPRINT_V1" && spec.archetype != "BLUEPRINT_V2" && spec.archetype != "BLUEPRINT_V4") {
            runCatching { dir.deleteRecursively() }
            return null
        }
        val localAssets = linkedMapOf<String, File>()
        spec.assets.keys.forEach { slot ->
            val assetFile = File(dir, "$slot.webp")
            if (assetFile.isFile && assetFile.length() > 0L) {
                localAssets[slot] = assetFile
            }
        }
        return InstalledRemotePack(spec = spec, localAssets = localAssets)
    }

    suspend fun downloadAndInstallPack(
        context: Context,
        spec: RemotePlayerPackSpec,
        onProgress: (Int) -> Unit = {}
    ): Result<InstalledRemotePack> = withContext(Dispatchers.IO) {
        runCatching {
            val targetDir = packDir(context, spec.slug).apply { mkdirs() }
            // Remove any stale legacy .webp raster files before writing the native BLUEPRINT spec
            targetDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".webp", ignoreCase = true)) {
                    runCatching { f.delete() }
                }
            }
            val entries = spec.assets.entries.toList()
            val localAssets = linkedMapOf<String, File>()
            val total = entries.size.coerceAtLeast(1)

            entries.forEachIndexed { idx, (slot, urlStr) ->
                val safeSlot = slot.replace(Regex("[^a-z0-9_-]"), "")
                if (safeSlot.isNotEmpty()) {
                    val dest = File(targetDir, "$safeSlot.webp")
                    downloadFileAtomic(urlStr, dest)
                    localAssets[safeSlot] = dest
                    bitmapCache.remove(dest.absolutePath)
                }
                onProgress((((idx + 1) * 90) / total).coerceIn(5, 95))
            }

            val specFile = File(targetDir, "spec.json")
            specFile.writeText(spec.toJson().toString(2))
            onProgress(100)
            InstalledRemotePack(spec = spec, localAssets = localAssets)
        }
    }

    private fun downloadFileAtomic(urlStr: String, dest: File) {
        val parsed = URL(urlStr)
        require(parsed.protocol.equals("https", ignoreCase = true)) {
            "Asset URL must use HTTPS"
        }
        val part = File(dest.parentFile ?: dest, "${dest.name}.part")
        if (part.exists()) part.delete()
        val conn = (parsed.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "Ultra-Amp/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("Asset HTTP $code")
            var written = 0L
            conn.inputStream.use { input ->
                FileOutputStream(part).use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        written += n
                        if (written > MAX_ASSET_BYTES) error("Asset exceeds 2 MB safety limit")
                        out.write(buf, 0, n)
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) {
                part.copyTo(dest, overwrite = true)
                part.delete()
            }
        } finally {
            conn.disconnect()
            if (part.exists()) part.delete()
        }
    }

    fun deleteInstalledPack(context: Context, slug: String): Boolean {
        val dir = packDir(context, slug.trim().lowercase())
        if (!dir.exists()) return false
        dir.listFiles()?.forEach { bitmapCache.remove(it.absolutePath) }
        return dir.deleteRecursively()
    }

    suspend fun decodePackBitmap(file: File?): ImageBitmap? = withContext(Dispatchers.IO) {
        if (file == null || !file.isFile) return@withContext null
        val key = file.absolutePath
        bitmapCache.get(key)?.let { return@withContext it }
        val bmp = runCatching { BitmapFactory.decodeFile(key)?.asImageBitmap() }.getOrNull()
        if (bmp != null) {
            bitmapCache.put(key, bmp)
        }
        bmp
    }
}

fun Long.toComposeColor(): Color = Color(this)
