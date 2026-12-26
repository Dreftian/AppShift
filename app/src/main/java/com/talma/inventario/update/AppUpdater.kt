package com.talma.inventario.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class ReleaseInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val expectedSha256: String? = null,
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo, val currentVersion: String) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

class AppUpdater(private val context: Context) {

    val currentVersion: String
        get() = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: DEFAULT_VERSION
        }.getOrDefault(DEFAULT_VERSION)

    suspend fun checkForUpdates(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val connection = runCatching {
            (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "AppShift/$currentVersion")
            }
        }.getOrElse { ex ->
            return@withContext UpdateCheckResult.Error(ex.message ?: "Network error")
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("HTTP $code")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            val cleanVersion = tag.removePrefix("v").removePrefix("V").trim()
            if (cleanVersion.isBlank()) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion)
            }
            val notes = json.optString("body", "").trim()
            val htmlUrl = json.optString("html_url", RELEASES_WEB_URL)

            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L
            var apkSha256: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                        apkName = name
                        apkSize = asset.optLong("size", 0L)
                        apkSha256 = parseSha256Digest(asset.optString("digest", ""))
                        break
                    }
                }
            }

            val release = ReleaseInfo(
                versionName = cleanVersion,
                tagName = tag,
                releaseNotes = notes,
                htmlUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
                expectedSha256 = apkSha256,
            )

            if (isNewerVersion(cleanVersion, currentVersion)) {
                UpdateCheckResult.UpdateAvailable(release, currentVersion)
            } else {
                UpdateCheckResult.UpToDate(currentVersion)
            }
        } catch (ex: Exception) {
            UpdateCheckResult.Error(ex.message ?: "Error parsing release")
        } finally {
            connection.disconnect()
        }
    }

    suspend fun downloadApk(
        release: ReleaseInfo,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val downloadUrl = release.apkDownloadUrl
            ?: throw IllegalStateException("No APK asset attached to release ${release.tagName}")

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }
        val safeName = (release.apkFileName ?: "AppShift-${release.tagName}.apk")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, safeName)

        val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "AppShift/$currentVersion")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download failed: HTTP $code")
            }
            val total = connection.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloaded = 0L
            val buffer = ByteArray(16 * 1024)
            connection.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            // Verify SHA-256 digest when provided by GitHub Releases API
            val expected = release.expectedSha256
            if (!expected.isNullOrBlank()) {
                val actual = computeFileSha256(targetFile)
                if (!actual.equals(expected, ignoreCase = true)) {
                    runCatching { targetFile.delete() }
                    throw SecurityException("SHA-256 mismatch")
                }
            }

            onProgress(1f)
            targetFile
        } finally {
            connection.disconnect()
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun createUnknownSourcesSettingsIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun createInstallIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createOpenReleasesIntent(url: String = RELEASES_WEB_URL): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    companion object {
        const val REPO_OWNER = "Dreftian"
        const val REPO_NAME = "AppShift"
        const val REPO_WEB_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"
        const val RELEASES_WEB_URL = "$REPO_WEB_URL/releases"
        const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val SILENT_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
        private const val DEFAULT_VERSION = "1.0.0"

        fun shouldRunSilentCheck(lastCheckMillis: Long, nowMillis: Long): Boolean =
            lastCheckMillis <= 0L || (nowMillis - lastCheckMillis) >= SILENT_CHECK_INTERVAL_MS

        fun parseSha256Digest(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.trim().removePrefix("sha256:").removePrefix("SHA256:").trim().lowercase()
            return cleaned.takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
        }

        fun computeFileSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        fun isNewerVersion(remote: String, local: String): Boolean {
            val r = parseSemVer(remote)
            val l = parseSemVer(local)
            val maxLen = maxOf(r.size, l.size)
            for (i in 0 until maxLen) {
                val rv = r.getOrElse(i) { 0 }
                val lv = l.getOrElse(i) { 0 }
                if (rv != lv) return rv > lv
            }
            return false
        }

        private fun parseSemVer(version: String): List<Int> =
            version.removePrefix("v").removePrefix("V")
                .substringBefore("-")
                .substringBefore("+")
                .split(".")
                .map { it.trim().toIntOrNull() ?: 0 }
    }
}
