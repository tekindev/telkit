package com.tekindev.telkit.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.tekindev.telkit.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    @SerialName("name") val name: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("assets") val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    @SerialName("name") val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String,
    @SerialName("size") val size: Long = 0L,
)

data class UpdateInfo(
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface InstallResult {
    data object Launched : InstallResult
    data object NeedsPermission : InstallResult
}

object VersionComparator {
    fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = parseParts(remoteVersion)
        val currentParts = parseParts(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split(".").map { part -> part.toIntOrNull() ?: 0 }
    }
}

class GitHubUpdater(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Telkit-Android/${BuildConfig.VERSION_NAME}")
            }

            val statusCode = connection.responseCode
            if (statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.UpToDate
            }
            if (statusCode !in 200..299) {
                return@withContext UpdateCheckResult.Error(
                    "GitHub sunucusundan beklenmeyen yanıt alındı (HTTP $statusCode).",
                )
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val release = json.decodeFromString<GitHubReleaseDto>(body)
            val remoteVersion = release.tagName.trim().removePrefix("v").removePrefix("V")

            if (!VersionComparator.isNewer(remoteVersion, currentVersion)) {
                return@withContext UpdateCheckResult.UpToDate
            }

            val apkAsset = release.assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true)
            } ?: return@withContext UpdateCheckResult.Error(
                "Yeni sürüm (v$remoteVersion) bulundu ancak APK dosyası henüz eklenmemiş.",
            )

            UpdateCheckResult.UpdateAvailable(
                UpdateInfo(
                    versionName = remoteVersion,
                    releaseTitle = release.name.ifBlank { "Telkit v$remoteVersion" },
                    releaseNotes = release.body.ifBlank { "Sürüm notu eklenmemiş." },
                    apkUrl = apkAsset.browserDownloadUrl,
                    apkSizeBytes = apkAsset.size,
                    htmlUrl = release.htmlUrl,
                ),
            )
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "İnternet bağlantısı kontrol edilemedi.",
            )
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApk(
        url: String,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "telkit-update.apk")
        val tempFile = File(updatesDir, "telkit-update.apk.part")

        var connection: HttpURLConnection? = null
        try {
            connection = openFollowingRedirects(url)
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                throw IllegalStateException("APK indirilemedi (HTTP $statusCode).")
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0) {
                            onProgress((downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(1f)
            targetFile
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            throw e
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(5) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = TIMEOUT_MS
                readTimeout = DOWNLOAD_TIMEOUT_MS
                setRequestProperty("User-Agent", "Telkit-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = connection.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val nextUrl = connection.getHeaderField("Location")
                connection.disconnect()
                if (!nextUrl.isNullOrBlank()) {
                    currentUrl = nextUrl
                } else {
                    throw IllegalStateException("Yönlendirme adresi alınamadı.")
                }
            } else {
                return connection
            }
        }
        throw IllegalStateException("Çok fazla yönlendirme yapıldı.")
    }

    fun installApk(apkFile: File): InstallResult {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val permissionIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permissionIntent)
            return InstallResult.NeedsPermission
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return InstallResult.Launched
    }

    private companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/tekindev/telkit/releases/latest"
        const val TIMEOUT_MS = 15_000
        const val DOWNLOAD_TIMEOUT_MS = 60_000
    }
}
