package com.mexxz.enhancer.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.mexxz.enhancer.BuildConfig
import com.mexxz.enhancer.model.AppUpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * GitHub Releases auto-updater matching mexxz-01/YoutubeDownloader-Android.
 */
object AppUpdater {
    private const val RELEASES_LATEST_URL =
        "https://api.github.com/repos/mexxz-01/MexxzEnhancer-Android/releases/latest"

    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val conn = (URL(RELEASES_LATEST_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            useCaches = false
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "MexxzEnhancer-Android/${BuildConfig.VERSION_NAME}")
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) return@withContext null
            val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(raw)
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return@withContext null
            }

            val tag = json.optString("tag_name", "").trim()
            val cleanRemote = tag.removePrefix("v").removePrefix("V").trim()
            val cleanCurrent = BuildConfig.VERSION_NAME
                .substringBefore('-')
                .removePrefix("v")
                .removePrefix("V")
                .trim()

            if (cleanRemote.isEmpty() || compareSemver(cleanRemote, cleanCurrent) <= 0) {
                return@withContext null
            }

            val assets = json.optJSONArray("assets") ?: return@withContext null
            var apkName = ""
            var apkUrl = ""
            var apkSize = 0L

            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkName = name
                    apkUrl = asset.optString("browser_download_url", "")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }

            if (apkUrl.isBlank()) return@withContext null

            AppUpdateInfo(
                latestVersion = cleanRemote,
                tagName = tag,
                releaseNotes = json.optString("body", "").trim(),
                apkName = apkName,
                apkDownloadUrl = apkUrl,
                apkSizeBytes = apkSize
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadUpdateApk(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (progress: Float, downloaded: Long, total: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old -> old.delete() }

        val targetName = update.apkName.ifBlank { "MexxzEnhancer-${update.tagName}-By-Mexxz.apk" }
        val destFile = File(updatesDir, targetName)

        var currentUrl = update.apkDownloadUrl
        var redirects = 0
        var conn: HttpURLConnection
        while (true) {
            conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "MexxzEnhancer-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 300..308 && code != 304) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank() || ++redirects > 6) {
                    error("Too many redirects while downloading APK")
                }
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else {
                break
            }
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("Failed to download update (HTTP $code)")
            }
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: update.apkSizeBytes
            var downloaded = 0L
            val buffer = ByteArray(32 * 1024)

            FileOutputStream(destFile, false).use { out ->
                conn.inputStream.use { input ->
                    var lastTick = System.currentTimeMillis()
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastTick >= 100L) {
                            lastTick = now
                            val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.5f
                            onProgress(frac, downloaded, total)
                        }
                    }
                }
                out.flush()
            }
            onProgress(1f, downloaded, total)
        } finally {
            conn.disconnect()
        }
        destFile
    }

    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun requestInstallPermissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun launchApkInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    internal fun compareSemver(a: String, b: String): Int {
        val pa = a.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
