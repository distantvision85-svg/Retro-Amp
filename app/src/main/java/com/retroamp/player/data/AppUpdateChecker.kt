package com.retroamp.player.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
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

data class ReadyUpdateApk(
    val versionName: String,
    val tagName: String,
    val apkFile: File
)

/**
 * Lightweight, zero-dependency GitHub Releases background auto-updater for Ultra-Amp.
 * Automatically checks GitHub Releases, silently pre-downloads newer signed APKs into
 * cacheDir/updates/ (using atomic .part -> .apk rename), and surfaces one-tap installation
 * via an in-app banner, Preferences panel, and Android notification.
 */
object AppUpdateChecker {

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/distantvision85-svg/Ultra-Amp/releases/latest"
    private const val UPDATE_CHANNEL_ID = "retro_amp_updates_channel"
    private const val UPDATE_NOTIF_ID = 2042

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

    fun cachedApkFileFor(context: Context, versionName: String): File {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeVer = versionName.removePrefix("v").removePrefix("V")
            .replace(Regex("[^0-9A-Za-z._-]"), "_")
        return File(updatesDir, "Ultra-Amp-$safeVer.apk")
    }

    /**
     * Returns an already-downloaded APK from cacheDir/updates/ if its version is newer
     * than [currentVersion], or null if none is staged.
     */
    fun findReadyCachedUpdate(
        context: Context,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): ReadyUpdateApk? {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.isDirectory) return null
        val files = updatesDir.listFiles() ?: return null
        var best: ReadyUpdateApk? = null
        for (f in files) {
            if (!f.isFile || !f.name.endsWith(".apk", ignoreCase = true) || f.length() < 500_000L) {
                continue
            }
            val ver = f.name.removePrefix("Ultra-Amp-").removePrefix("Retro-Amp-").removeSuffix(".apk").removeSuffix(".APK")
            if (isNewerVersion(ver, currentVersion)) {
                if (best == null || isNewerVersion(ver, best.versionName)) {
                    best = ReadyUpdateApk(versionName = ver, tagName = "v$ver", apkFile = f)
                }
            }
        }
        return best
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
                setRequestProperty("User-Agent", "Ultra-Amp/$currentVersion")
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
     * Downloads the release APK into cacheDir/updates/ atomically (.part -> .apk) without
     * launching the installer yet, so background updates never interrupt playback.
     */
    fun downloadApkSilently(
        context: Context,
        info: ReleaseUpdateInfo,
        onProgress: (Int) -> Unit = {}
    ): Result<ReadyUpdateApk> {
        return runCatching {
            val targetFile = cachedApkFileFor(context, info.versionName)
            // Reuse already-downloaded complete APK if size matches
            if (targetFile.isFile && targetFile.length() >= 500_000L &&
                (info.apkSizeBytes <= 0L || targetFile.length() == info.apkSizeBytes)
            ) {
                onProgress(100)
                return@runCatching ReadyUpdateApk(info.versionName, info.tagName, targetFile)
            }

            val updatesDir = targetFile.parentFile ?: context.cacheDir
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && old != targetFile) {
                    old.delete()
                }
            }
            val partFile = File(updatesDir, "${targetFile.name}.part")
            if (partFile.exists()) partFile.delete()

            val parsedUrl = URL(info.downloadUrl)
            require(isTrustedUpdateUrl(parsedUrl)) {
                "Blocked untrusted APK download URL"
            }
            val conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Ultra-Amp/${BuildConfig.VERSION_NAME}")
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
                    FileOutputStream(partFile).use { output ->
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
                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                onProgress(100)
            } finally {
                conn.disconnect()
                if (partFile.exists()) partFile.delete()
            }
            ReadyUpdateApk(info.versionName, info.tagName, targetFile)
        }
    }

    /**
     * Checks GitHub for a newer release and silently pre-downloads it in the background.
     */
    fun checkAndPrepareBackgroundUpdate(
        context: Context,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): Result<ReadyUpdateApk?> {
        return runCatching {
            val latest = checkLatestRelease(currentVersion).getOrThrow() ?: return@runCatching null
            downloadApkSilently(context, latest).getOrThrow()
        }
    }

    internal fun isTrustedUpdateUrl(url: URL): Boolean {
        if (!url.protocol.equals("https", ignoreCase = true)) return false
        val host = url.host.lowercase()
        return host == "github.com" ||
            host.endsWith(".github.com") ||
            host == "githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> {
        return runCatching {
            if (!apkFile.isFile) error("Update APK not found")
            context.startActivity(buildInstallIntent(context, apkFile))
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
            val ready = downloadApkSilently(context, info, onProgress).getOrThrow()
            launchApkInstaller(context, ready.apkFile).getOrThrow()
        }
    }

    /**
     * Posts a tap-to-install notification when a background update finishes downloading.
     */
    fun postUpdateReadyNotification(context: Context, ready: ReadyUpdateApk) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            nm.getNotificationChannel(UPDATE_CHANNEL_ID) == null
        ) {
            val ch = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "Ultra-Amp App Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies when a new Ultra-Amp update is downloaded and ready to install"
            }
            nm.createNotificationChannel(ch)
        }
        val installIntent = buildInstallIntent(context, ready.apkFile)
        val pi = PendingIntent.getActivity(
            context,
            UPDATE_NOTIF_ID,
            installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Ultra-Amp ${ready.tagName} ready")
            .setContentText("Downloaded in background — tap to install update.")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(UPDATE_NOTIF_ID, notif) }
    }
}
