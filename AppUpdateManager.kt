package com.example.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.example.core.local.PersistentStorageHelper
import com.example.core.model.AppRelease
import com.example.core.util.computeFileSha256
import com.example.core.util.isValidHttpsUrl
import com.example.core.util.isValidSha256
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val progressPct: Int, val downloadedBytes: Long, val totalBytes: Long) : UpdateDownloadState
    data class Paused(val progressPct: Int, val downloadedBytes: Long, val totalBytes: Long, val partialFile: File) : UpdateDownloadState
    data class Verifying(val file: File) : UpdateDownloadState
    data class ReadyToInstall(val file: File, val sha256Verified: String) : UpdateDownloadState
    data class Failed(val message: String, val canResume: Boolean) : UpdateDownloadState
}

/**
 * Smart in-app online update downloader for MovieBox APK releases:
 * - HTTPS-only download URL validation
 * - Byte-range pause/resume support
 * - SHA-256 integrity verification prior to install
 * - Stores APKs in persistent external-files/updates/, never touching downloads/ or Room DB
 */
class AppUpdateManager(
    private val context: Context,
    private val storageHelper: PersistentStorageHelper
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _state = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val state: StateFlow<UpdateDownloadState> = _state.asStateFlow()

    @Volatile
    private var pausedRequested = false
    private var activeRelease: AppRelease? = null
    private var currentJob: Job? = null

    fun currentAppVersionCode(): Long {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    fun currentAppVersionName(): String {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return info.versionName ?: "1.0"
    }

    fun pauseDownload() {
        pausedRequested = true
    }

    fun resetState() {
        pausedRequested = false
        _state.value = UpdateDownloadState.Idle
    }

    suspend fun downloadAndVerify(release: AppRelease, resume: Boolean = false) = withContext(Dispatchers.IO) {
        if (!isValidHttpsUrl(release.downloadUrl)) {
            _state.value = UpdateDownloadState.Failed("Blocked: Update URL must use HTTPS.", canResume = false)
            return@withContext
        }
        if (!isValidSha256(release.sha256Checksum)) {
            _state.value = UpdateDownloadState.Failed("Blocked: Release SHA-256 checksum is invalid.", canResume = false)
            return@withContext
        }
        activeRelease = release
        pausedRequested = false

        val updatesDir = storageHelper.updatesDir()
        val safeName = "moviebox-v${release.versionCode}.apk"
        val partialFile = File(updatesDir, "$safeName.part")
        val finalFile = File(updatesDir, safeName)

        if (!resume && partialFile.exists()) {
            partialFile.delete()
        }

        val existingBytes = if (resume && partialFile.exists()) partialFile.length() else 0L
        val reqBuilder = Request.Builder().url(release.downloadUrl)
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        try {
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    _state.value = UpdateDownloadState.Failed(
                        "Download failed (HTTP ${response.code})",
                        canResume = partialFile.exists()
                    )
                    return@withContext
                }
                val body = response.body ?: run {
                    _state.value = UpdateDownloadState.Failed("Empty response body.", canResume = false)
                    return@withContext
                }

                val isResumedResponse = response.code == 206 && existingBytes > 0L
                val totalBytes = when {
                    isResumedResponse -> existingBytes + body.contentLength().coerceAtLeast(0L)
                    body.contentLength() > 0L -> body.contentLength()
                    else -> release.sizeBytes
                }

                var downloaded = if (isResumedResponse) existingBytes else 0L
                _state.value = UpdateDownloadState.Downloading(
                    progressPct = computePct(downloaded, totalBytes),
                    downloadedBytes = downloaded,
                    totalBytes = totalBytes
                )

                val out = if (isResumedResponse) {
                    val raf = RandomAccessFile(partialFile, "rw")
                    raf.seek(downloaded)
                    object : java.io.OutputStream() {
                        override fun write(b: Int) = raf.write(b)
                        override fun write(b: ByteArray, off: Int, len: Int) = raf.write(b, off, len)
                        override fun close() = raf.close()
                    }
                } else {
                    FileOutputStream(partialFile, false)
                }

                out.use { stream ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (pausedRequested) {
                                _state.value = UpdateDownloadState.Paused(
                                    progressPct = computePct(downloaded, totalBytes),
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes,
                                    partialFile = partialFile
                                )
                                return@withContext
                            }
                            val read = input.read(buffer)
                            if (read <= 0) break
                            stream.write(buffer, 0, read)
                            downloaded += read
                            _state.value = UpdateDownloadState.Downloading(
                                progressPct = computePct(downloaded, totalBytes),
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes
                            )
                        }
                    }
                }

                _state.value = UpdateDownloadState.Verifying(partialFile)
                val computedHash = computeFileSha256(partialFile)
                if (!computedHash.equals(release.sha256Checksum.trim(), ignoreCase = true)) {
                    partialFile.delete()
                    _state.value = UpdateDownloadState.Failed(
                        "Checksum mismatch. Download removed for safety.",
                        canResume = false
                    )
                    return@withContext
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partialFile.renameTo(finalFile)) {
                    partialFile.copyTo(finalFile, overwrite = true)
                    partialFile.delete()
                }
                _state.value = UpdateDownloadState.ReadyToInstall(finalFile, computedHash)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = UpdateDownloadState.Failed(
                message = e.localizedMessage ?: "Network error during update download.",
                canResume = partialFile.exists() && partialFile.length() > 0L
            )
        }
    }

    fun launchInstaller(apkFile: File): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri()
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            error("Please allow installing updates from MovieBox Admin, then tap Install again.")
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
    }

    private fun computePct(downloaded: Long, total: Long): Int =
        if (total <= 0L) 0 else ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
}
