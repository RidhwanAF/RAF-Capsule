package com.raf.capsuleos.domain.repository

import com.raf.capsuleos.domain.model.AppUpdateInfo
import com.raf.capsuleos.domain.model.AppUpdateState
import kotlinx.coroutines.flow.StateFlow

/**
 * Manages free, verified in-app updates backed by GitHub Releases static manifests and
 * signing-certificate pinning. Downloads run in singleton scope so progress continues in the
 * overlay Live Activity even when the app UI is closed.
 */
interface AppUpdateRepository {
    /** Reactive update lifecycle state shared between App Settings, Setup banner, and overlay. */
    val updateState: StateFlow<AppUpdateState>

    /** Returns currently installed app `versionName`. */
    fun currentVersionName(): String

    /** Returns currently installed app `longVersionCode`. */
    fun currentVersionCode(): Long

    /** Returns true when Android allows this app to launch the system package installer. */
    fun canRequestPackageInstalls(): Boolean

    /** Checks GitHub Releases for a newer compatible signed release. */
    fun checkForUpdates(force: Boolean = false)

    /** Begins downloading [info] in background singleton scope with SHA-256 and signer verification. */
    fun startDownload(info: AppUpdateInfo)

    /** Cancels any active APK download and removes partial files. */
    fun cancelDownload()

    /** Dismisses an available/ready update prompt back to [AppUpdateState.Idle]. */
    fun dismissUpdatePrompt()

    /** Launches the standard user-confirmed system package installer for [apkFilePath]. */
    fun launchInstaller(apkFilePath: String): Boolean

    /** Opens Android's "Install unknown apps" settings screen for this package. */
    fun openUnknownSourcesSettings()
}
