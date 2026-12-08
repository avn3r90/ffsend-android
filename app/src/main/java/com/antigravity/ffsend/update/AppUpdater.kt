package com.antigravity.ffsend.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerializedName("browser_download_url")
    val browserDownloadUrl: String = ""
)

data class GitHubReleaseDto(
    @SerializedName("tag_name")
    val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @SerializedName("html_url")
    val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList()
)

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val apkDownloadUrl: String,
    val releaseHtmlUrl: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult()
}

sealed class InstallLaunchResult {
    object Launched : InstallLaunchResult()
    object NeedsInstallPermission : InstallLaunchResult()
}

object AppUpdater {
    const val GITHUB_REPO = "avn3r90/ffsend-android"
    const val GITHUB_REPO_URL = "https://github.com/avn3r90/ffsend-android"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"

    private val gson = Gson()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "FFSend-Android/$currentVersion")
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 404) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion, null)
            }
            if (!resp.isSuccessful) {
                throw IOException("GitHub API HTTP ${resp.code}")
            }
            val json = resp.body?.string().orEmpty()
            val parsed = parseRelease(json, currentVersion)
            if (parsed != null) {
                UpdateCheckResult.UpdateAvailable(parsed)
            } else {
                val dto = runCatching { gson.fromJson(json, GitHubReleaseDto::class.java) }.getOrNull()
                UpdateCheckResult.UpToDate(currentVersion, dto?.tagName)
            }
        }
    }

    fun parseRelease(json: String, currentVersion: String): AppUpdateInfo? {
        val dto = gson.fromJson(json, GitHubReleaseDto::class.java) ?: return null
        if (dto.draft || dto.prerelease) return null
        val cleanRemote = normalizeVersion(dto.tagName)
        if (cleanRemote.isEmpty() || !isNewerVersion(cleanRemote, currentVersion)) {
            return null
        }
        val apkAsset = dto.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
        } ?: return null

        return AppUpdateInfo(
            versionName = cleanRemote,
            tagName = dto.tagName,
            title = dto.name?.takeIf { it.isNotBlank() } ?: "FFSend ${dto.tagName}",
            releaseNotes = dto.body.orEmpty().trim(),
            apkName = apkAsset.name,
            apkSizeBytes = apkAsset.size,
            apkDownloadUrl = apkAsset.browserDownloadUrl,
            releaseHtmlUrl = dto.htmlUrl
        )
    }

    fun normalizeVersion(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V")
    }

    fun isNewerVersion(remote: String, current: String): Boolean {
        val remoteParts = parseNumericParts(remote)
        val currentParts = parseNumericParts(current)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private fun parseNumericParts(version: String): List<Int> {
        val clean = normalizeVersion(version).substringBefore('-').substringBefore('+')
        return clean.split('.').mapNotNull { it.trim().toIntOrNull() }
    }

    suspend fun downloadApk(
        context: Context,
        update: AppUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean up older cached APKs
        updatesDir.listFiles()?.forEach { old ->
            if (old.name != update.apkName) old.delete()
        }

        val finalFile = File(updatesDir, update.apkName)
        val partFile = File(updatesDir, "${update.apkName}.part")

        val req = Request.Builder()
            .url(update.apkDownloadUrl)
            .header("User-Agent", "FFSend-Android")
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Błąd pobierania APK (HTTP ${resp.code})")
            }
            val body = resp.body ?: throw IOException("Pusta odpowiedź serwera")
            val total = body.contentLength().takeIf { it > 0L } ?: update.apkSizeBytes
            onProgress(0L, total)

            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(65536)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                    output.flush()
                }
            }
        }

        if (finalFile.exists()) finalFile.delete()
        if (!partFile.renameTo(finalFile)) {
            partFile.copyTo(finalFile, overwrite = true)
            partFile.delete()
        }
        finalFile
    }

    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return InstallLaunchResult.NeedsInstallPermission
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return InstallLaunchResult.Launched
    }
}
