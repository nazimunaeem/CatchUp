package com.example.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val releasePageUrl: String,
    val isPrerelease: Boolean,
    val publishedAt: String,
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: UpdateReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

data class DownloadSuccess(
    val apkFile: File,
    val sha256: String,
    val sizeBytes: Long,
)

object AppUpdater {

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 5
    private const val MAX_APK_BYTES = 150L * 1024L * 1024L // 150 MB safety cap
    private const val UPDATES_SUBDIR = "updates"

    private val ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com",
    )

    private val REPO_PATTERN = Regex("^[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}$")

    fun normalizeRepo(input: String): String? {
        val trimmed = input.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
            .removeSuffix(".git")
        val parts = trimmed.split('/')
        if (parts.size < 2) return null
        val candidate = "${parts[0]}/${parts[1]}"
        return candidate.takeIf { REPO_PATTERN.matches(it) }
    }

    fun defaultRepo(): String = normalizeRepo(BuildConfig.DEFAULT_UPDATE_REPO).orEmpty()

    fun isAllowedHttpsUrl(urlString: String): Boolean {
        val url = runCatching { URL(urlString) }.getOrNull() ?: return false
        if (!url.protocol.equals("https", ignoreCase = true)) return false
        val host = url.host.lowercase()
        return host in ALLOWED_HOSTS
    }

    suspend fun checkForUpdate(
        repoInput: String,
        currentVersion: String = BuildConfig.VERSION_NAME,
        includePrereleases: Boolean = false,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repo = normalizeRepo(repoInput)
            ?: return@withContext UpdateCheckResult.Error(
                "Enter a valid GitHub repository (owner/repo) to check for updates.",
            )

        try {
            val endpoint = if (includePrereleases) {
                "https://api.github.com/repos/$repo/releases?per_page=10"
            } else {
                "https://api.github.com/repos/$repo/releases/latest"
            }
            val body = httpGetString(endpoint)
            val release = if (includePrereleases) {
                parseReleaseFromArrayJson(body, includePrereleases = true)
            } else {
                parseReleaseJson(JSONObject(body))
            }

            if (release == null) {
                return@withContext UpdateCheckResult.UpToDate(
                    currentVersion = currentVersion,
                    latestTag = null,
                )
            }

            val cmp = UpdateVersionComparator.compare(release.versionName, currentVersion)
            if (cmp > 0) {
                UpdateCheckResult.UpdateAvailable(release)
            } else {
                UpdateCheckResult.UpToDate(
                    currentVersion = currentVersion,
                    latestTag = release.tagName,
                )
            }
        } catch (e: HttpStatusException) {
            val msg = when (e.code) {
                404 -> "No published release found yet for $repo."
                403, 429 -> "GitHub rate limit reached. Try again later."
                else -> "Update server returned HTTP ${e.code}."
            }
            UpdateCheckResult.Error(msg)
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Could not check for updates right now.")
        }
    }

    internal fun parseReleaseFromArrayJson(
        jsonArrayString: String,
        includePrereleases: Boolean,
    ): UpdateReleaseInfo? {
        val array = JSONArray(jsonArrayString)
        var best: UpdateReleaseInfo? = null
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            if (!includePrereleases && obj.optBoolean("prerelease", false)) continue
            val parsed = parseReleaseJson(obj) ?: continue
            if (best == null || UpdateVersionComparator.compare(parsed.versionName, best.versionName) > 0) {
                best = parsed
            }
        }
        return best
    }

    internal fun parseReleaseJson(obj: JSONObject): UpdateReleaseInfo? {
        val tagName = obj.optString("tag_name").trim()
        if (tagName.isEmpty()) return null
        val parsedVersion = UpdateVersionComparator.normalizeVersion(tagName) ?: return null

        val assets = obj.optJSONArray("assets") ?: JSONArray()
        var chosenApkName: String? = null
        var chosenApkUrl: String? = null
        var chosenApkSize = 0L

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name").trim()
            val url = asset.optString("browser_download_url").trim()
            val size = asset.optLong("size", 0L)
            if (name.endsWith(".apk", ignoreCase = true) && isAllowedHttpsUrl(url)) {
                chosenApkName = name
                chosenApkUrl = url
                chosenApkSize = size
                break
            }
        }

        if (chosenApkName == null || chosenApkUrl == null) return null

        val htmlUrl = obj.optString("html_url").trim()
            .takeIf { isAllowedHttpsUrl(it) }
            .orEmpty()

        return UpdateReleaseInfo(
            tagName = tagName,
            versionName = parsedVersion,
            title = obj.optString("name").trim().ifEmpty { "CatchUp $tagName" },
            notes = obj.optString("body").trim().take(2_500),
            apkName = chosenApkName,
            apkUrl = chosenApkUrl,
            apkSizeBytes = chosenApkSize,
            releasePageUrl = htmlUrl,
            isPrerelease = obj.optBoolean("prerelease", false),
            publishedAt = obj.optString("published_at").trim().take(10),
        )
    }

    suspend fun downloadApk(
        context: Context,
        release: UpdateReleaseInfo,
        onProgress: (Float) -> Unit,
    ): Result<DownloadSuccess> = withContext(Dispatchers.IO) {
        if (!isAllowedHttpsUrl(release.apkUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Blocked untrusted download URL."))
        }
        if (release.apkSizeBytes > MAX_APK_BYTES) {
            return@withContext Result.failure(IllegalArgumentException("Update file exceeds safe size limit."))
        }

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        // Remove previous cached APKs to keep storage clean
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

        val safeFileName = sanitizeFileName(release.apkName)
        val targetFile = File(updatesDir, safeFileName)
        val canonicalDir = updatesDir.canonicalPath + File.separator
        if (!targetFile.canonicalPath.startsWith(canonicalDir)) {
            return@withContext Result.failure(SecurityException("Invalid APK filename."))
        }

        val tempFile = File(updatesDir, "$safeFileName.part")
        if (!tempFile.canonicalPath.startsWith(canonicalDir)) {
            return@withContext Result.failure(SecurityException("Invalid temp file path."))
        }

        var conn: HttpURLConnection? = null
        try {
            conn = openValidatedConnection(release.apkUrl, accept = "application/octet-stream")
            val status = conn.responseCode
            if (status !in 200..299) {
                throw HttpStatusException(status)
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            if (totalBytes > MAX_APK_BYTES) {
                throw IllegalArgumentException("Update file exceeds safe size limit.")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastReportedPct = -1

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        downloaded += read
                        if (downloaded > MAX_APK_BYTES) {
                            throw IllegalArgumentException("Download aborted: file too large.")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                        if (totalBytes > 0L) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(pct / 100f)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded < 10_000L) {
                throw IllegalStateException("Downloaded file is incomplete.")
            }

            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            // Confirm the downloaded APK actually belongs to this app package before installing
            val archivePkg = readArchivePackageName(context, targetFile)
            if (archivePkg != null && archivePkg != context.packageName) {
                targetFile.delete()
                return@withContext Result.failure(
                    SecurityException("Update package mismatch ($archivePkg). Install cancelled."),
                )
            }

            val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
            onProgress(1f)
            Result.success(
                DownloadSuccess(
                    apkFile = targetFile,
                    sha256 = shaHex,
                    sizeBytes = downloaded,
                ),
            )
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            runCatching { targetFile.delete() }
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun cleanupOldDownloads(context: Context) {
        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR)
        if (!updatesDir.exists()) return
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        updatesDir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR)
        val canonicalDir = updatesDir.canonicalPath + File.separator
        if (!apkFile.exists() || !apkFile.canonicalPath.startsWith(canonicalDir)) return false

        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun readArchivePackageName(context: Context, apkFile: File): String? {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
            info?.packageName
        }.getOrNull()
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(80)
        return if (cleaned.endsWith(".apk", ignoreCase = true) && cleaned.length > 4) {
            cleaned
        } else {
            "catchup-update.apk"
        }
    }

    private fun httpGetString(urlString: String): String {
        val conn = openValidatedConnection(urlString, accept = "application/vnd.github+json")
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw HttpStatusException(code)
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openValidatedConnection(initialUrl: String, accept: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            if (!isAllowedHttpsUrl(currentUrl)) {
                throw SecurityException("Blocked redirect to untrusted host.")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "CatchUp-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location").orEmpty()
                conn.disconnect()
                if (location.isBlank() || !isAllowedHttpsUrl(location)) {
                    throw SecurityException("Blocked invalid redirect target.")
                }
                currentUrl = location
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while contacting update server.")
    }

    private class HttpStatusException(val code: Int) : Exception("HTTP $code")
}
