package com.raf.capsuleos.domain.model

/**
 * Release metadata parsed from GitHub Releases `update-manifest.json` (or API fallback).
 */
data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val minSdk: Int,
    val apkFileName: String,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val releaseNotes: String,
)

/**
 * Reactive state machine for in-app update checks, background overlay downloads, verification,
 * and system installer handoff.
 */
sealed interface AppUpdateState {
    /** No update check has run yet in this session. */
    data object Idle : AppUpdateState

    /** Checking GitHub Releases metadata. */
    data object Checking : AppUpdateState

    /** Current installed build is equal to or newer than the latest published release. */
    data class UpToDate(
        val currentVersionName: String,
        val checkedAtMs: Long,
    ) : AppUpdateState

    /** A newer compatible release is ready to download. */
    data class Available(
        val info: AppUpdateInfo,
    ) : AppUpdateState

    /** APK download is actively streaming inside the background singleton/overlay scope. */
    data class Downloading(
        val info: AppUpdateInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : AppUpdateState

    /** Verifying SHA-256 digest and APK signing certificate pinning against installed app. */
    data class Verifying(
        val info: AppUpdateInfo,
    ) : AppUpdateState

    /** APK passed integrity and signer checks and is staged for user-confirmed installation. */
    data class ReadyToInstall(
        val info: AppUpdateInfo,
        val apkFilePath: String,
    ) : AppUpdateState

    /** Check, download, or verification failed cleanly with an optional retry cue. */
    data class Error(
        val message: String,
        val canRetry: Boolean = true,
    ) : AppUpdateState
}
