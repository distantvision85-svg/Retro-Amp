package com.retroamp.player.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.retroamp.player.BuildConfig
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val versionName: String,
    val tagName: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val apkSizeBytes: Long
)

/**
 * Lightweight, zero-dependency GitHub Releases updater for Retro-Amp.
 * Queries the public GitHub Releases API, compares semantic versions against
 * [BuildConfig.VERSION_NAME], downloads the signed release APK into cacheDir/updates,
 * and hands it off to Android's package installer via FileProvider.
 */
object AppUpdateChecker {

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/distantvision85-svg/Retro-Amp/releases/latest"

    /**
     * Compares semantic version strings such as "v2.5.0" vs "2.4.0".
     * Returns true strictly when [remoteVersion] is newer than [currentVersion].
     */
    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val rParts = parseSemverParts(remoteVersion)
        val cParts = parseSemverParts(currentVersion)
        if (rParts.isEmpty() || cParts.isEmpty()) return false
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    internal fun parseSemverParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split('.').mapNotNull { it.trim().toIntOrNull() }
    }

    /**
     * Checks GitHub Releases for a newer signed APK.
     * Returns Result.success(info) if an update is available, Result.success(null) if up to date.
     */
    fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): Result<ReleaseUpdateInfo?> {
        return runCatching {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Retro-Amp/$currentVersion")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("GitHub API HTTP $code")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").trim()
                val remoteVersion = tagName.removePrefix("v").removePrefix("V")
                if (!isNewerVersion(remoteVersion, currentVersion)) {
                    return@runCatching null
                }
                val assets = json.optJSONArray("assets")
                var apkUrl = ""
                var apkSize = 0L
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkSize = asset.optLong("size", 0L)
                            break
                        }
                    }
                }
                if (apkUrl.isBlank()) {
                    error("No APK asset attached to release $tagName")
                }
                ReleaseUpdateInfo(
                    versionName = remoteVersion,
                    tagName = tagName,
                    downloadUrl = apkUrl,
                    releaseNotes = json.optString("body", "").trim().take(400),
                    apkSizeBytes = apkSize
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Downloads the release APK into cacheDir/updates/ and opens Android's APK installer.
     */
    fun downloadAndInstallApk(
        context: Context,
        info: ReleaseUpdateInfo,
        onProgress: (Int) -> Unit = {}
    ): Result<Unit> {
        return runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean up any stale cached APKs before downloading
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && old.name.endsWith(".apk", ignoreCase = true)) {
                    old.delete()
                }
            }
            val safeVer = info.versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")
            val targetFile = File(updatesDir, "Retro-Amp-$safeVer.apk")

            val conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Retro-Amp/${BuildConfig.VERSION_NAME}")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("Download failed (HTTP $code)")
                }
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: info.apkSizeBytes
                var downloaded = 0L
                var lastPct = -1
                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
                onProgress(100)
            } finally {
                conn.disconnect()
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }
    }
}
