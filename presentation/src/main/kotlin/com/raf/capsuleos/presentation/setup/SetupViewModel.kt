package com.raf.capsuleos.presentation.setup

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.raf.capsuleos.domain.backup.CapsulePreferencesJsonCodec
import com.raf.capsuleos.domain.model.AppUpdateInfo
import com.raf.capsuleos.domain.model.AppUpdateState
import com.raf.capsuleos.domain.model.CameraAnchorPosition
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.MarketSymbolValidationResult
import com.raf.capsuleos.domain.model.NotificationHistoryLogic
import com.raf.capsuleos.domain.repository.AppUpdateRepository
import com.raf.capsuleos.domain.repository.AudioVisualizerRepository
import com.raf.capsuleos.domain.repository.BluetoothRepository
import com.raf.capsuleos.domain.repository.BrightnessRepository
import com.raf.capsuleos.domain.repository.CapsuleSettingsRepository
import com.raf.capsuleos.domain.repository.MarketTickerRepository
import com.raf.capsuleos.domain.repository.NotificationHistoryRepository
import com.raf.capsuleos.domain.repository.NotificationRepository
import com.raf.capsuleos.domain.repository.StatusBarIconController
import com.raf.capsuleos.domain.repository.SystemEventsRepository
import com.raf.capsuleos.domain.repository.VolumeRepository
import com.raf.capsuleos.presentation.capsule.service.CapsuleOverlayController
import com.raf.capsuleos.presentation.capsule.service.CapsuleTestAction
import com.raf.capsuleos.presentation.capsule.service.CutoutGeometryResolver
import com.raf.capsuleos.presentation.common.OemCompatibilityHelper
import com.raf.capsuleos.presentation.common.OemValidationReport
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

/** One-shot UI feedback emitted from [SetupViewModel]. */
sealed interface SetupFeedback {
    data class CutoutDetected(
        val position: CameraAnchorPosition,
        val holeWidthDp: Int,
        val hasHardwareCutout: Boolean,
    ) : SetupFeedback
}

/**
 * Coordinates accessibility overlay status, permissions, initial/manual camera cutout detection,
 * tuning preferences, live quick-test triggers, settings backup/restore, and in-app updates.
 */
@HiltViewModel
class SetupViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsRepository: CapsuleSettingsRepository,
    private val statusBarIconController: StatusBarIconController,
    private val brightnessRepository: BrightnessRepository,
    private val volumeRepository: VolumeRepository,
    private val bluetoothRepository: BluetoothRepository,
    private val systemEventsRepository: SystemEventsRepository,
    private val audioVisualizerRepository: AudioVisualizerRepository,
    private val marketTickerRepository: MarketTickerRepository,
    private val notificationRepository: NotificationRepository,
    private val notificationHistoryRepository: NotificationHistoryRepository,
    private val appUpdateRepository: AppUpdateRepository,
    private val overlayController: CapsuleOverlayController,
) : ViewModel() {

    private val permissionRefreshTrigger = MutableStateFlow(0)
    private val detectedState = MutableStateFlow(CutoutGeometryResolver.detect(context))
    private val feedbackChannel = Channel<SetupFeedback>(Channel.BUFFERED)

    /** One-shot user feedback events (e.g. hardware camera auto-detect results). */
    val feedback: Flow<SetupFeedback> = feedbackChannel.receiveAsFlow()

    /** Reactive GitHub Releases in-app update lifecycle shared with the overlay host. */
    val updateState: StateFlow<AppUpdateState> = appUpdateRepository.updateState

    /** Live runtime validation checklist covering Settings toggles, active binders, overlay host, and Xiaomi AppOps. */
    val oemValidationReport: StateFlow<OemValidationReport> = combine(
        permissionRefreshTrigger,
        overlayController.isAccessibilityActive,
        overlayController.overlayHealthStatus,
        notificationRepository.observeListenerConnected(),
    ) { _, a11yActive, health, nlsConnected ->
        OemCompatibilityHelper.validate(
            context = context,
            isAccessibilityServiceBound = a11yActive,
            isOverlayWindowAttached = health.isWindowAttached,
            overlayHostModeLabel = health.mode.name,
            overlayLastError = health.lastError,
            isNotificationListenerConnected = nlsConnected,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OemValidationReport(
            oemFamily = OemCompatibilityHelper.oemFamily,
            oemDisplayName = OemCompatibilityHelper.oemDisplayName,
        ),
    )

    /** Count of non-expired 24-hour local Notification History entries for the Pro Feature badge. */
    val notificationHistoryCount: StateFlow<Int> = notificationHistoryRepository.observeHistory()
        .map { entries -> NotificationHistoryLogic.pruneExpired(entries, System.currentTimeMillis()).size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    init {
        viewModelScope.launch {
            overlayController.ensureInitialCameraDetected(context)
            detectedState.value = CutoutGeometryResolver.detect(context)
        }
    }

    /** Reactive dashboard state combining permissions, overlay state, cutout geometry, and preferences. */
    val uiState: StateFlow<SetupUiState> = combine(
        combine(
            permissionRefreshTrigger,
            overlayController.isAccessibilityActive,
            overlayController.isUserPaused,
        ) { _, a11yActive, paused -> a11yActive to paused },
        settingsRepository.observePreferences(),
        overlayController.coordinator.uiState.map { it.cutout }.distinctUntilChanged(),
        detectedState,
    ) { (a11yActive, paused), prefs, liveCutout, initialDetect ->
        val effectiveCutout = if (initialDetect.hasHardwareCutout) liveCutout else initialDetect.geometry
        SetupUiState(
            hasAccessibilityOverlay = a11yActive,
            hasNotificationListener = NotificationManagerCompat
                .getEnabledListenerPackages(context)
                .contains(context.packageName),
            hasWriteSecureSettings = statusBarIconController.hasSecureSettingsPermission(),
            hasWriteSettings = brightnessRepository.currentSnapshot().canWrite,
            hasDndPolicyAccess = volumeRepository.canChangeSilentMode(),
            hasBluetoothPermission = bluetoothRepository.hasBluetoothPermission(),
            hasLocationPermission = systemEventsRepository.hasLocationPermission(),
            hasAudioVisualizerPermission = audioVisualizerRepository.hasAudioPermission(),
            isUserPaused = paused,
            cutoutGeometry = effectiveCutout,
            detectedPosition = initialDetect.detectedPosition,
            hasHardwareCutout = initialDetect.hasHardwareCutout,
            preferences = prefs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SetupUiState(),
    )

    /** Re-evaluates all system permission checks after returning from Settings. */
    fun refreshPermissions() {
        permissionRefreshTrigger.value += 1
        if (OemCompatibilityHelper.isNotificationListenerEnabledInSettings(context) &&
            !notificationRepository.isListenerConnected()
        ) {
            notificationRepository.requestListenerRebind()
        }
        if (systemEventsRepository.hasLocationPermission()) {
            systemEventsRepository.refreshWeatherNow()
        }
    }

    /** Requests Android to rebind the Notification Listener Service after an OEM kill. */
    fun requestNotificationListenerRebind() {
        notificationRepository.requestListenerRebind()
        permissionRefreshTrigger.value += 1
    }

    /** Updates persisted cutout tuning and marks manual calibration active so initial detect stays overridden. */
    fun updatePreferences(transform: (CapsulePreferences) -> CapsulePreferences) {
        viewModelScope.launch {
            settingsRepository.updatePreferences { current ->
                transform(current).copy(hasAutoDetectedCamera = true)
            }
        }
    }

    /** Explicitly detects physical camera cutout bounds from the host window/display and aligns the capsule. */
    fun autoDetectCameraPosition(hostContext: Context = context) {
        viewModelScope.launch {
            val measurement = overlayController.autoDetectCameraPosition(hostContext)
            detectedState.value = measurement
            feedbackChannel.trySend(
                SetupFeedback.CutoutDetected(
                    position = measurement.detectedPosition,
                    holeWidthDp = measurement.geometry.holeWidthDp.roundToInt(),
                    hasHardwareCutout = measurement.hasHardwareCutout,
                ),
            )
        }
    }

    /** Pauses or resumes the active Accessibility overlay capsule. */
    fun toggleUserPause() {
        overlayController.toggleUserPause()
    }

    /** Triggers a synthetic test action directly on the overlay controller. */
    fun triggerTestAction(action: CapsuleTestAction) {
        overlayController.dispatchTestAction(action)
    }

    /** Serializes current preferences to a portable versioned JSON string. */
    fun exportPreferencesJson(): String =
        CapsulePreferencesJsonCodec.encode(uiState.value.preferences)

    /** Parses and applies a JSON preferences backup string via SAF with strict validation. */
    fun importPreferencesJson(rawJson: String): Result<Unit> {
        val decoded = CapsulePreferencesJsonCodec.decode(rawJson)
        return decoded.map { imported ->
            viewModelScope.launch {
                settingsRepository.updatePreferences { imported }
            }
        }
    }

    /** Validates a custom market symbol against live Binance/Yahoo endpoints before adding it. */
    suspend fun validateMarketSymbol(rawInput: String): MarketSymbolValidationResult =
        marketTickerRepository.validateSymbol(rawInput)

    fun currentVersionName(): String = appUpdateRepository.currentVersionName()
    fun canRequestPackageInstalls(): Boolean = appUpdateRepository.canRequestPackageInstalls()
    fun checkForUpdates(force: Boolean = true) = appUpdateRepository.checkForUpdates(force)
    fun startUpdateDownload(info: AppUpdateInfo) = appUpdateRepository.startDownload(info)
    fun cancelUpdateDownload() = appUpdateRepository.cancelDownload()
    fun dismissUpdatePrompt() = appUpdateRepository.dismissUpdatePrompt()
    fun installUpdate(apkFilePath: String): Boolean = appUpdateRepository.launchInstaller(apkFilePath)
    fun openUnknownSourcesSettings() = appUpdateRepository.openUnknownSourcesSettings()
    fun notifyAppLocaleChanged() = overlayController.notifyAppLocaleChanged()
}
