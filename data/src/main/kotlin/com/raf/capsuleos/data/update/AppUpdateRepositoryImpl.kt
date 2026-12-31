package com.raf.capsuleos.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.raf.capsuleos.domain.model.AppUpdateInfo
import com.raf.capsuleos.domain.model.AppUpdateState
import com.raf.capsuleos.domain.repository.AppUpdateRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import java.util.Locale

/**
 * GitHub Releases in-app updater executing inside singleton scope so downloads continue even
 * while the app Activity is closed and surface as a Live Activity progress bar inside the overlay.
 *
 * Security chain:
 * - HTTPS-only allowlisted GitHub hosts.
 * - Anti-downgrade `versionCode` check + `minSdk` compatibility check.
 * - Streaming SHA-256 checksum verification against `update-manifest.json`.
 * - APK signing certificate SHA-256 pinning against currently installed app package.
 * - Standard user-confirmed system package installer via scoped `FileProvider`.
 */
@Singleton
class AppUpdateRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    baseHttpClient: OkHttpClient,
) : AppUpdateRepository {

    private val httpClient: OkHttpClient = baseHttpClient.newBuilder()
        .connectTimeout(12.seconds)
        .readTimeout(60.seconds)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    override val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private var downloadJob: Job? = null
    private var checkJob: Job? = null
    private var lastAutoCheckEpochMs: Long = 0L

    private val updatesDir: File
        get() = File(appContext.cacheDir, "updates").apply { mkdirs() }

    init {
        scope.launch { cleanupStaleDownloads() }
    }

    override fun currentVersionName(): String = runCatching {
        appContext.packageManager.getPackageInfo(
            appContext.packageName,
            PackageManager.PackageInfoFlags.of(0L),
        ).versionName.orEmpty()
    }.getOrDefault("1.6.0")

    override fun currentVersionCode(): Long = runCatching {
        appContext.packageManager.getPackageInfo(
            appContext.packageName,
            PackageManager.PackageInfoFlags.of(0L),
        ).longVersionCode
    }.getOrDefault(0L)

    override fun canRequestPackageInstalls(): Boolean =
        appContext.packageManager.canRequestPackageInstalls()

    override fun checkForUpdates(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastAutoCheckEpochMs < AUTO_CHECK_THROTTLE_MS) return
        if (_updateState.value is AppUpdateState.Downloading || _updateState.value is AppUpdateState.Verifying) {
            return
        }
        if (checkJob?.isActive == true) return
        lastAutoCheckEpochMs = now
        _updateState.value = AppUpdateState.Checking

        checkJob = scope.launch {
            val result = fetchManifestWithFallback()
            result.fold(
                onSuccess = { info ->
                    val installedCode = currentVersionCode()
                    if (info == null || info.versionCode <= installedCode) {
                        _updateState.value = AppUpdateState.UpToDate(
                            currentVersionName = currentVersionName(),
                            checkedAtMs = System.currentTimeMillis(),
                        )
                    } else if (Build.VERSION.SDK_INT < info.minSdk) {
                        _updateState.value = AppUpdateState.UpToDate(
                            currentVersionName = currentVersionName(),
                            checkedAtMs = System.currentTimeMillis(),
                        )
                    } else if (!isAllowedGitHubHttpsUrl(info.apkUrl)) {
                        _updateState.value = AppUpdateState.Error("Untrusted update host", canRetry = false)
                    } else {
                        val existing = File(updatesDir, "update-${info.versionCode}.apk")
                        if (existing.exists() && existing.length() > 0L && verifyApkIntegrityAndSigner(existing, info).isSuccess) {
                            _updateState.value = AppUpdateState.ReadyToInstall(info, existing.absolutePath)
                        } else {
                            _updateState.value = AppUpdateState.Available(info)
                        }
                    }
                },
                onFailure = { err ->
                    _updateState.value = AppUpdateState.Error(
                        message = err.message?.takeIf { it.isNotBlank() } ?: "Update check failed",
                        canRetry = true,
                    )
                },
            )
        }
    }

    override fun startDownload(info: AppUpdateInfo) {
        if (!isAllowedGitHubHttpsUrl(info.apkUrl)) {
            _updateState.value = AppUpdateState.Error("Untrusted download URL", canRetry = false)
            return
        }
        if (info.versionCode <= currentVersionCode()) {
            _updateState.value = AppUpdateState.Error("Downgrade blocked", canRetry = false)
            return
        }
        downloadJob?.cancel()
        downloadJob = scope.launch {
            val dir = updatesDir
            val partFile = File(dir, "update-${info.versionCode}.apk.part")
            val finalFile = File(dir, "update-${info.versionCode}.apk")
            partFile.delete()
            _updateState.value = AppUpdateState.Downloading(
                info = info,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = info.sizeBytes.coerceAtLeast(0L),
            )

            val downloadResult = runCatching {
                val request = Request.Builder()
                    .url(info.apkUrl)
                    .header("User-Agent", "RAF-Capsule/${currentVersionName()}")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("HTTP ${response.code} downloading update")
                    }
                    val finalUrl = response.request.url.toString()
                    if (!isAllowedGitHubHttpsUrl(finalUrl)) {
                        error("Redirect blocked to untrusted host")
                    }
                    val body = response.body
                    val total = if (body.contentLength() > 0L) body.contentLength() else info.sizeBytes
                    val digest = MessageDigest.getInstance("SHA-256")
                    var downloaded = 0L
                    var lastEmittedPct = -1
                    var lastEmittedAt = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (isActive) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                downloaded += read
                                val pct = if (total > 0L) {
                                    ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                } else {
                                    0
                                }
                                val now = System.currentTimeMillis()
                                if (pct - lastEmittedPct >= 2 || now - lastEmittedAt >= 250L) {
                                    lastEmittedPct = pct
                                    lastEmittedAt = now
                                    _updateState.value = AppUpdateState.Downloading(
                                        info = info,
                                        progressPercent = pct,
                                        downloadedBytes = downloaded,
                                        totalBytes = total.coerceAtLeast(downloaded),
                                    )
                                }
                            }
                        }
                    }
                    if (!isActive) {
                        partFile.delete()
                        return@launch
                    }

                    _updateState.value = AppUpdateState.Verifying(info)
                    val computedHex = digest.digest().toHexString()
                    if (info.sha256.isNotBlank() && !computedHex.equals(info.sha256, ignoreCase = true)) {
                        partFile.delete()
                        error("SHA-256 verification failed")
                    }
                    verifySignerPinning(partFile).getOrThrow()

                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }
                    finalFile.absolutePath
                }
            }

            downloadResult.fold(
                onSuccess = { path ->
                    _updateState.value = AppUpdateState.ReadyToInstall(info, path)
                },
                onFailure = { err ->
                    partFile.delete()
                    _updateState.value = AppUpdateState.Error(
                        message = err.message?.takeIf { it.isNotBlank() } ?: "Download failed",
                        canRetry = true,
                    )
                },
            )
        }
    }

    override fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        scope.launch {
            try {
                updatesDir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".part")) file.delete()
                }
            } catch (_: Exception) {
            }
        }
        val prev = _updateState.value
        _updateState.value = when (prev) {
            is AppUpdateState.Downloading -> AppUpdateState.Available(prev.info)
            is AppUpdateState.Verifying -> AppUpdateState.Available(prev.info)
            else -> AppUpdateState.Idle
        }
    }

    override fun dismissUpdatePrompt() {
        _updateState.value = AppUpdateState.Idle
    }

    override fun launchInstaller(apkFilePath: String): Boolean {
        if (!canRequestPackageInstalls()) {
            openUnknownSourcesSettings()
            return false
        }
        val apkFile = File(apkFilePath)
        if (!apkFile.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    override fun openUnknownSourcesSettings() {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${appContext.packageName}".toUri(),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun fetchManifestWithFallback(): Result<AppUpdateInfo?> {
        val manifestResult = runCatching {
            val req = Request.Builder()
                .url(MANIFEST_URL)
                .header("User-Agent", "RAF-Capsule/${currentVersionName()}")
                .build()
            httpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) error("Manifest HTTP ${response.code}")
                val raw = response.body.string()
                val dto = json.decodeFromString(UpdateManifestDto.serializer(), raw)
                AppUpdateInfo(
                    versionCode = dto.versionCode,
                    versionName = dto.versionName,
                    minSdk = dto.minSdk,
                    apkFileName = dto.apkFileName,
                    apkUrl = dto.apkUrl,
                    sha256 = dto.sha256,
                    sizeBytes = dto.sizeBytes,
                    releaseNotes = dto.releaseNotes,
                )
            }
        }
        if (manifestResult.isSuccess) return manifestResult

        return runCatching {
            val req = Request.Builder()
                .url(RELEASES_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "RAF-Capsule/${currentVersionName()}")
                .build()
            httpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) error("GitHub API HTTP ${response.code}")
                val raw = response.body.string()
                val release = json.decodeFromString(GitHubReleaseDto.serializer(), raw)
                val apkAsset = release.assets.firstOrNull { asset ->
                    asset.name.endsWith("-release.apk")
                } ?: return@use null
                val cleanTag = release.tagName.removePrefix("v")
                val syntheticCode = if (cleanTag != currentVersionName()) currentVersionCode() + 1L else currentVersionCode()
                AppUpdateInfo(
                    versionCode = syntheticCode,
                    versionName = cleanTag,
                    minSdk = 33,
                    apkFileName = apkAsset.name,
                    apkUrl = apkAsset.browserDownloadUrl,
                    sha256 = "",
                    sizeBytes = apkAsset.size,
                    releaseNotes = release.body.orEmpty(),
                )
            }
        }
    }

    private fun verifyApkIntegrityAndSigner(file: File, info: AppUpdateInfo): Result<Unit> = runCatching {
        if (info.sha256.isNotBlank()) {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    digest.update(buf, 0, read)
                }
            }
            val hex = digest.digest().toHexString()
            require(hex.equals(info.sha256, ignoreCase = true)) { "Checksum mismatch" }
        }
        verifySignerPinning(file).getOrThrow()
    }

    private fun verifySignerPinning(apkFile: File): Result<Unit> = runCatching {
        val pm = appContext.packageManager
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
        val installed = pm.getPackageInfo(appContext.packageName, flags)
        val archive = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: error("Corrupted update APK archive")
        val installedSigners = installed.signingInfo?.apkContentsSigners?.map { sha256Bytes(it.toByteArray()) }
            .orEmpty()
        val archiveSigners = archive.signingInfo?.apkContentsSigners?.map { sha256Bytes(it.toByteArray()) }
            .orEmpty()
        require(installedSigners.isNotEmpty() && archiveSigners.isNotEmpty()) {
            "Missing signing certificates"
        }
        val matches = archiveSigners.any { candidate ->
            installedSigners.any { trusted -> MessageDigest.isEqual(candidate, trusted) }
        }
        require(matches) { "APK signature does not match installed build" }
    }

    private fun sha256Bytes(input: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(input)

    private fun cleanupStaleDownloads() {
        try {
            val currentCode = currentVersionCode()
            updatesDir.listFiles()?.forEach { file ->
                val keepReady = file.name.startsWith("update-") &&
                    file.name.endsWith(".apk") &&
                    (file.name.removePrefix("update-").removeSuffix(".apk").toLongOrNull() ?: 0L) > currentCode
                if (!keepReady) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun isAllowedGitHubHttpsUrl(url: String): Boolean {
        val parsed = runCatching { url.toUri() }.getOrNull() ?: return false
        val host = parsed.host?.lowercase() ?: return false
        return parsed.scheme.equals("https", ignoreCase = true) &&
            (host == "github.com" || host == "api.github.com" || host.endsWith(".githubusercontent.com"))
    }

    private fun ByteArray.toHexString(): String = joinToString(separator = "") { "%02x".format(Locale.US, it) }

    private companion object {
        const val MANIFEST_URL =
            "https://github.com/RidhwanAF/RAF-Capsule/releases/latest/download/update-manifest.json"
        const val RELEASES_API_URL =
            "https://api.github.com/repos/RidhwanAF/RAF-Capsule/releases/latest"
        const val AUTO_CHECK_THROTTLE_MS = 6L * 60L * 60L * 1000L
    }
}

@Serializable
private data class UpdateManifestDto(
    val versionCode: Long = 0L,
    val versionName: String = "",
    val minSdk: Int = 33,
    val apkFileName: String = "",
    val apkUrl: String = "",
    val sha256: String = "",
    val sizeBytes: Long = 0L,
    val releaseNotes: String = "",
)

@Serializable
private data class GitHubReleaseDto(
    @kotlinx.serialization.SerialName("tag_name") val tagName: String = "",
    val body: String? = null,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @kotlinx.serialization.SerialName("browser_download_url") val browserDownloadUrl: String = "",
)
