package com.salman.gpamanager.util

import android.content.Context
import com.salman.gpamanager.config.AppLinks
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Serializable
data class VersionInfo(
    val versionCode: Int,
    val versionName: String,
    val minVersionCode: Int = 1,
    val apkUrl: String? = null,
    val sha256: String? = null,
    val notes: String? = null
)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersionCode: Int) : UpdateCheckResult
    data class UpdateAvailable(val versionInfo: VersionInfo, val downloadedApkFile: File) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

object UpdateManager {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVersionCode = try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        } catch (_: Exception) {
            1
        }

        val versionJsonStr = try {
            val url = URL(AppLinks.VERSION_FILE_URL)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                instanceFollowRedirects = true
            }
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> connection.inputStream.bufferedReader().use { it.readText() }
                HttpURLConnection.HTTP_NOT_FOUND -> return@withContext UpdateCheckResult.Error("Release or file not found (404). Please ensure the repository is public and version.json exists in releases.")
                else -> return@withContext UpdateCheckResult.Error("Download failed with HTTP code ${connection.responseCode}")
            }
        } catch (_: java.io.IOException) {
            return@withContext UpdateCheckResult.Error("No internet connection or network error.")
        } catch (e: Exception) {
            return@withContext UpdateCheckResult.Error("Failed to check for updates: ${e.message}")
        }

        val versionInfo = try {
            json.decodeFromString<VersionInfo>(versionJsonStr)
        } catch (_: Exception) {
            return@withContext UpdateCheckResult.Error("Invalid version file format.")
        }

        if (versionInfo.versionCode <= currentVersionCode) {
            return@withContext UpdateCheckResult.UpToDate(currentVersionCode)
        }

        val validApkUrl = if (!versionInfo.apkUrl.isNullOrBlank()) {
            val lower = versionInfo.apkUrl.lowercase()
            if (lower.startsWith("https://") && (lower.contains("github.com") || lower.contains("githubusercontent.com"))) {
                versionInfo.apkUrl
            } else {
                AppLinks.APK_DOWNLOAD_URL
            }
        } else {
            AppLinks.APK_DOWNLOAD_URL
        }

        val updateDir = File(context.cacheDir, "updates")
        updateDir.mkdirs()
        val apkFile = File(updateDir, "smartgpa_update.apk")

        try {
            val url = URL(validApkUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                instanceFollowRedirects = true
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext UpdateCheckResult.Error("Failed to download APK (HTTP ${connection.responseCode}).")
            }
            connection.inputStream.use { input ->
                apkFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } catch (_: java.io.IOException) {
            return@withContext UpdateCheckResult.Error("Download failed: No internet connection.")
        } catch (e: Exception) {
            return@withContext UpdateCheckResult.Error("Download failed: ${e.message}")
        }

        if (!versionInfo.sha256.isNullOrBlank()) {
            val calculatedHash = calculateSha256(apkFile)
            if (!calculatedHash.equals(versionInfo.sha256.trim(), ignoreCase = true)) {
                return@withContext UpdateCheckResult.Error("Checksum mismatch: The downloaded APK verification failed.")
            }
        }

        return@withContext UpdateCheckResult.UpdateAvailable(versionInfo, apkFile)
    }

    fun parseVersionInfo(jsonString: String): Result<VersionInfo> {
        return runCatching {
            json.decodeFromString<VersionInfo>(jsonString)
        }
    }

    private fun calculateSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { fis ->
            val buffer = ByteArray(8192)
            var bytesRead = fis.read(buffer)
            while (bytesRead != -1) {
                digest.update(buffer, 0, bytesRead)
                bytesRead = fis.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
