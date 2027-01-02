package com.raf.capsuleos.presentation.capsule.service

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.PowerManager
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.view.Choreographer
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import com.raf.capsuleos.presentation.common.OemCompatibilityHelper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.raf.capsuleos.domain.coordinator.IslandStateCoordinator
import com.raf.capsuleos.domain.model.AppUpdateState
import com.raf.capsuleos.domain.model.AudioStreamType
import com.raf.capsuleos.domain.model.CameraAnchorPosition
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CapsuleEffect
import com.raf.capsuleos.domain.model.CapsuleEvent
import com.raf.capsuleos.domain.model.CapsuleUiState
import com.raf.capsuleos.domain.model.CapsuleVisualState
import com.raf.capsuleos.domain.model.CustomViewActionButton
import com.raf.capsuleos.domain.model.CustomViewActionType
import com.raf.capsuleos.domain.model.CustomViewConfig
import com.raf.capsuleos.domain.model.HorizontalMediaGlowStyle
import com.raf.capsuleos.domain.model.LandscapeCameraSide
import com.raf.capsuleos.domain.model.MarketHorizontalDisplayMode
import com.raf.capsuleos.domain.model.RingerModeState
import com.raf.capsuleos.domain.model.SystemStatusKind
import com.raf.capsuleos.domain.repository.AppUpdateRepository
import com.raf.capsuleos.domain.repository.AudioVisualizerRepository
import com.raf.capsuleos.domain.repository.BluetoothRepository
import com.raf.capsuleos.domain.repository.BrightnessRepository
import com.raf.capsuleos.domain.repository.CapsuleSettingsRepository
import com.raf.capsuleos.domain.repository.MarketTickerRepository
import com.raf.capsuleos.domain.repository.MediaSessionRepository
import com.raf.capsuleos.domain.repository.NotificationRepository
import com.raf.capsuleos.domain.repository.StatusBarIconController
import com.raf.capsuleos.domain.repository.SystemEventsRepository
import com.raf.capsuleos.domain.repository.TorchRepository
import com.raf.capsuleos.domain.repository.VolumeRepository
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_BLUR_SPRING_DAMPING
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_BLUR_SPRING_STIFFNESS
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_COLLAPSE_DAMPING
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_COLLAPSE_STIFFNESS
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_EXPAND_DAMPING
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_EXPAND_STIFFNESS
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_JIGGLE_DAMPING
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_JIGGLE_DURATION_MS
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_JIGGLE_STIFFNESS
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_JIGGLE_VELOCITY_DP_PER_SEC
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_SCRUB_MAX_COAST_VELOCITY_PX
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_SPRING_DAMPING
import com.raf.capsuleos.presentation.capsule.ui.CAPSULE_SPRING_STIFFNESS
import com.raf.capsuleos.presentation.capsule.ui.CapsuleScrubPresentation
import com.raf.capsuleos.presentation.capsule.ui.CapsuleSpringAxis
import com.raf.capsuleos.presentation.capsule.ui.IslandCapsule
import com.raf.capsuleos.presentation.capsule.ui.computeCapsuleLayoutDpSpec
import com.raf.capsuleos.presentation.capsule.ui.lerpCapsuleFloat
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.resolveAppShortcutCategories
import com.raf.capsuleos.presentation.navigation.CAPSULE_EXTRA_START_ROUTE
import com.raf.capsuleos.presentation.navigation.CAPSULE_ROUTE_APP_SHORTCUTS
import com.raf.capsuleos.presentation.shader.OuterScreenExpansionAura
import com.raf.capsuleos.presentation.shader.resolveOuterExpansionAuraColors
import com.raf.capsuleos.presentation.shader.shouldShowOuterExpansionAura
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.function.Consumer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Supported quick-test actions triggered from the setup calibration dashboard. */
enum class OverlayHostMode {
    DETACHED,
    DIALOG,
    DIRECT_WM,
    FAILED,
}

/** Live runtime attachment status of the capsule overlay window. */
data class OverlayHealthStatus(
    val mode: OverlayHostMode = OverlayHostMode.DETACHED,
    val isWindowAttached: Boolean = false,
    val lastError: String? = null,
)

enum class CapsuleTestAction {
    VOLUME,
    ALARM,
    NOW_BRIEF,
    NOTIFICATION,
    CUSTOM_VIEW,
}

/**
 * Shared singleton controller managing the Accessibility-native capsule overlay window.
 * Drives exact `1:1` Window + Card + Blur sizing on vsync using a single damped spring solver
 * anchored directly around the measured device camera cutout across Pixel 6/7/8/9+ devices.
 */
@Singleton
class CapsuleOverlayController @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val mediaSessionRepository: MediaSessionRepository,
    private val notificationRepository: NotificationRepository,
    private val torchRepository: TorchRepository,
    private val volumeRepository: VolumeRepository,
    private val brightnessRepository: BrightnessRepository,
    private val bluetoothRepository: BluetoothRepository,
    private val systemEventsRepository: SystemEventsRepository,
    private val statusBarIconController: StatusBarIconController,
    private val settingsRepository: CapsuleSettingsRepository,
    private val audioVisualizerRepository: AudioVisualizerRepository,
    private val marketTickerRepository: MarketTickerRepository,
    private val appUpdateRepository: AppUpdateRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val keyguardManager = appContext.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    val coordinator = IslandStateCoordinator(
        scope = scope,
        nowBriefProvider = {
            val (percent, charging) = systemEventsRepository.currentBatteryState()
            val cachedWeather = systemEventsRepository.currentWeatherSummary()
            if (cachedWeather == null && systemEventsRepository.hasLocationPermission()) {
                systemEventsRepository.refreshWeatherNow()
            }
            CapsuleContent.NowBrief(
                batteryPercent = percent,
                isCharging = charging,
                torch = torchRepository.currentSnapshot(),
                volume = volumeRepository.currentSnapshot(AudioStreamType.MEDIA),
                nextAlarmLabel = systemEventsRepository.currentNextAlarmLabel(),
                liveActivity = notificationRepository.currentLiveActivity(),
                brightness = brightnessRepository.currentSnapshot(),
                weather = cachedWeather,
                activeNotificationCount = notificationRepository.currentActiveNotificationCount(),
            )
        },
        clockMillis = SystemClock::uptimeMillis,
    )

    private var activeDialog: Dialog? = null
    private var activeAuraDialog: Dialog? = null
    private var activeDirectView: View? = null
    private var activeDirectAuraView: View? = null
    private var activeDirectParams: WindowManager.LayoutParams? = null
    private var activeDirectAuraParams: WindowManager.LayoutParams? = null
    private var activeHostWindowManager: WindowManager? = null
    private var activeContainer: FrameLayout? = null
    private var activeLifecycleOwner: ComposeOverlayLifecycleOwner? = null
    private var activeHostContext: Context? = null
    private var lockScreenAction: (() -> Boolean)? = null
    private var openNotificationShadeAction: (() -> Boolean)? = null
    private var cardBlurDrawable: CapsuleBlurDrawable? = null
    private var windowObserverJob: Job? = null
    private var collapseStageJob: Job? = null
    private var state3EnteredAtMs: Long = 0L
    private var isReplyInputFocused = false

    private var minClampWPx = 100f
    private var minClampHPx = 100f
    private val animatedCornerDpState = mutableFloatStateOf(25f)

    private val widthSpring = CapsuleSpringAxis()
    private val heightSpring = CapsuleSpringAxis()
    private val offsetXSpring = CapsuleSpringAxis()
    private val topYSpring = CapsuleSpringAxis()
    private val cornerDpSpring = CapsuleSpringAxis()
    private val blurRadiusSpring = CapsuleSpringAxis()
    private var lastFrameNanos = 0L
    private var activeMotionStiffness = CAPSULE_SPRING_STIFFNESS
    private var activeMotionDamping = CAPSULE_SPRING_DAMPING
    private val reusableWindowParams = WindowManager.LayoutParams()
    private var isSpringLoopRunning = false
    private val isHoldingCapsuleState = mutableStateOf(false)
    private val forceCameraCircleStageState = mutableStateOf(false)
    private val suppressSatelliteStageState = mutableStateOf(false)
    private val holdPillBeforeRingState = mutableStateOf<CapsuleUiState?>(null)
    private var skipNextCollapseStaging = false
    private var jiggleUntilMs = 0L
    private var notifSwipeOffsetXPx = 0f
    private var notifSwipePullFraction = 0f
    private val scrubPresentationState = mutableStateOf<CapsuleScrubPresentation?>(null)
    private var activeScrubSession: ScrubSession? = null
    private var marketIdleDisconnectJob: Job? = null
    private var marketIdlePaused: Boolean = false
    private var lastAutoUpdateCheckTrigger: Boolean = false
    private var pendingReadyApkPath: String? = null

    private val _isAccessibilityActive = MutableStateFlow(false)

    /** True when [CapsuleAccessibilityService] is bound and hosting `TYPE_ACCESSIBILITY_OVERLAY`. */
    val isAccessibilityActive: StateFlow<Boolean> = _isAccessibilityActive.asStateFlow()

    private val _isUserPaused = MutableStateFlow(false)

    /** True when the user temporarily paused the capsule overlay from Setup. */
    val isUserPaused: StateFlow<Boolean> = _isUserPaused.asStateFlow()

    private val _overlayHealthStatus = MutableStateFlow(OverlayHealthStatus())

    /** Live diagnostic state tracking how the overlay window is attached. */
    val overlayHealthStatus: StateFlow<OverlayHealthStatus> = _overlayHealthStatus.asStateFlow()

    private val _isBlurEnabled = MutableStateFlow(
        !OemCompatibilityHelper.isChineseOem && windowManager.isCrossWindowBlurEnabled,
    )
    private val _appLocaleVersion = MutableStateFlow(0)

    private val blurEnabledListener = Consumer<Boolean> { enabled ->
        _isBlurEnabled.value = !OemCompatibilityHelper.isChineseOem && enabled
        updateSpringTargets()
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                activeHostContext?.let { measureDeviceCutout(it) }
                dispatchEnvironmentVisibility()
                activeHostContext?.let { syncAuraWindowHeight(it) }
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            dispatchEnvironmentVisibility()
        }
    }

    private val vsyncCallback = Choreographer.FrameCallback { frameTimeNanos ->
        stepWindowSprings(frameTimeNanos)
    }

    init {
        displayManager.registerDisplayListener(displayListener, null)
        windowManager.addCrossWindowBlurEnabledListener(appContext.mainExecutor, blurEnabledListener)
        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_DREAMING_STARTED)
            addAction(Intent.ACTION_DREAMING_STOPPED)
        }
        ContextCompat.registerReceiver(appContext, screenReceiver, screenFilter, ContextCompat.RECEIVER_EXPORTED)
        collectDomainStreams()
        collectEffects()
        scope.launch { ensureInitialCameraDetected(appContext) }
    }

    /** Runs hardware cutout detection once on initial setup without overwriting live orientation geometry. */
    suspend fun ensureInitialCameraDetected(hostContext: Context = appContext) {
        val currentPrefs = settingsRepository.observePreferences().first()
        val liveContext = activeHostContext ?: hostContext
        coordinator.updateCutoutGeometry(CutoutGeometryResolver.detectLiveOverlayGeometry(liveContext))
        if (!currentPrefs.hasAutoDetectedCamera) {
            val measurement = CutoutGeometryResolver.detect(hostContext)
            settingsRepository.updatePreferences { prefs ->
                if (prefs.hasAutoDetectedCamera) {
                    prefs
                } else {
                    prefs.copy(
                        cameraPosition = measurement.detectedPosition,
                        horizontalOffsetDp = 0f,
                        topOffsetAdjustDp = 0f,
                        expandedCornerRadiusDp = 0f,
                        hasAutoDetectedCamera = true,
                    )
                }
            }
        }
    }

    /** Explicitly auto-detects physical camera cutout alignment and resets fine-tune offsets. */
    internal suspend fun autoDetectCameraPosition(hostContext: Context = appContext): DetectedCutoutMeasurement {
        val measurement = CutoutGeometryResolver.detect(hostContext)
        val liveContext = activeHostContext ?: hostContext
        coordinator.updateCutoutGeometry(CutoutGeometryResolver.detectLiveOverlayGeometry(liveContext))
        settingsRepository.updatePreferences { prefs ->
            prefs.copy(
                cameraPosition = measurement.detectedPosition,
                horizontalOffsetDp = 0f,
                topOffsetAdjustDp = 0f,
                expandedCornerRadiusDp = 0f,
                hasAutoDetectedCamera = true,
            )
        }
        return measurement
    }

    /** Attaches the capsule using `TYPE_ACCESSIBILITY_OVERLAY` directly over the camera & status bar. */
    fun attachAccessibilityHost(
        serviceContext: Context,
        onLockScreen: () -> Boolean = { false },
        onOpenNotificationShade: () -> Boolean = { false },
    ) {
        _isAccessibilityActive.value = true
        lockScreenAction = onLockScreen
        openNotificationShadeAction = onOpenNotificationShade
        attachOverlay(hostContext = serviceContext)
    }

    /** Detaches the `TYPE_ACCESSIBILITY_OVERLAY` host when the accessibility service unbinds. */
    fun detachAccessibilityHost() {
        _isAccessibilityActive.value = false
        lockScreenAction = null
        openNotificationShadeAction = null
        tearDownCurrentOverlay()
    }

    private fun triggerLockScreen() {
        coordinator.onEvent(CapsuleEvent.CollapseCapsule)
        lockScreenAction?.invoke()
    }

    private fun triggerOpenNotificationShade() {
        coordinator.onEvent(CapsuleEvent.CollapseCapsule)
        openNotificationShadeAction?.invoke()
    }

    /** Dispatches device keyguard lockscreen state from the accessibility host. */
    fun setKeyguardLocked(isLocked: Boolean) {
        coordinator.onEvent(CapsuleEvent.KeyguardLockedChanged(isLocked))
    }

    private fun launchSystemIntent(intent: Intent, onFailure: (() -> Unit)? = null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            appContext.startActivity(intent, OemCompatibilityHelper.buildBackgroundLaunchOptions())
        }.onFailure { onFailure?.invoke() }
    }

    /** Dispatches Quick Settings / notification shade open state from the accessibility service. */
    fun setQuickSettingsOpen(isOpen: Boolean) {
        coordinator.onEvent(CapsuleEvent.QuickSettingsChanged(isOpen))
    }

    /** Dispatches immersive fullscreen app state (gaming, video playback) across any orientation. */
    fun setFullscreenMode(isFullscreen: Boolean) {
        coordinator.onEvent(CapsuleEvent.FullscreenChanged(isFullscreen))
    }

    /** Toggles temporary pause/resume of the active capsule without unbinding Accessibility. */
    fun toggleUserPause() {
        _isUserPaused.value = !_isUserPaused.value
        dispatchEnvironmentVisibility()
    }

    /** Dispatches a configuration change from the active accessibility host service. */
    fun onConfigurationChanged(hostContext: Context, newConfig: Configuration) {
        measureDeviceCutout(hostContext)
        dispatchEnvironmentVisibility(newConfig)
        syncAuraWindowHeight(hostContext)
        updateSpringTargets()
        _appLocaleVersion.value += 1
    }

    /** Notifies the overlay composition to re-read the selected per-app locale immediately. */
    fun notifyAppLocaleChanged() {
        _appLocaleVersion.value += 1
    }

    private fun syncAuraWindowHeight(hostContext: Context) {
        val state = coordinator.uiState.value
        val bounds = windowManager.maximumWindowMetrics.bounds
        val displayW = bounds.width().takeIf { it > 0 } ?: hostContext.resources.displayMetrics.widthPixels
        val displayH = bounds.height().takeIf { it > 0 } ?: hostContext.resources.displayMetrics.heightPixels
        val isLandscape = state.isLandscape
        val targetW: Int
        val targetH: Int
        val targetGravity: Int
        if (isLandscape) {
            targetW = (displayW * 0.56f).roundToInt().coerceAtLeast(1)
            targetH = WindowManager.LayoutParams.MATCH_PARENT
            targetGravity = if (state.cutout.landscapeCameraSide == LandscapeCameraSide.RIGHT) {
                Gravity.RIGHT or Gravity.CENTER_VERTICAL
            } else {
                Gravity.LEFT or Gravity.CENTER_VERTICAL
            }
        } else {
            targetW = WindowManager.LayoutParams.MATCH_PARENT
            targetH = (displayH * 0.52f).roundToInt().coerceAtLeast(1)
            targetGravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        activeAuraDialog?.window?.let { auraWin ->
            val current = auraWin.attributes
            if (current.width != targetW || current.height != targetH || current.gravity != targetGravity) {
                auraWin.attributes = WindowManager.LayoutParams().apply {
                    copyFrom(current)
                    width = targetW
                    height = targetH
                    gravity = targetGravity
                }
            }
        }
        val directAura = activeDirectAuraView
        val directAuraLp = activeDirectAuraParams
        val hostWm = activeHostWindowManager
        if (directAura != null && directAuraLp != null && hostWm != null) {
            if (directAuraLp.width != targetW || directAuraLp.height != targetH || directAuraLp.gravity != targetGravity) {
                directAuraLp.width = targetW
                directAuraLp.height = targetH
                directAuraLp.gravity = targetGravity
                runCatching { hostWm.updateViewLayout(directAura, directAuraLp) }
            }
        }
    }

    /** Dispatches a synthetic test event from the setup dashboard. */
    fun dispatchTestAction(action: CapsuleTestAction) {
        coordinator.onEvent(CapsuleEvent.QuickSettingsChanged(false))
        when (action) {
            CapsuleTestAction.VOLUME -> coordinator.onEvent(
                CapsuleEvent.VolumeChanged(volumeRepository.currentSnapshot(AudioStreamType.MEDIA)),
            )
            CapsuleTestAction.ALARM -> coordinator.onEvent(
                CapsuleEvent.AlarmUpdated(
                    CapsuleContent.Alarm(
                        triggerTimeMillis = System.currentTimeMillis() + 3_600_000L,
                        formattedTime = "07:00",
                        isSet = true,
                    ),
                ),
            )
            CapsuleTestAction.NOW_BRIEF -> coordinator.onEvent(CapsuleEvent.ExpandNowBrief)
            CapsuleTestAction.CUSTOM_VIEW -> coordinator.onEvent(CapsuleEvent.ExpandCustomView)
            CapsuleTestAction.NOTIFICATION -> coordinator.onEvent(
                CapsuleEvent.NotificationPosted(
                    CapsuleContent.NotificationAlert(
                        key = "test|com.raf.capsuleos|${System.currentTimeMillis()}",
                        packageName = appContext.packageName,
                        appName = "Raf Capsule",
                        title = "New Message — Tap to expand & open",
                        text = "Sample notification preview with frosted vertical blur.\n" +
                            "Long messaging threads automatically expand taller for comfortable reading.\n" +
                            "Scroll down to see the directional primary top & bottom edge indicators appear only when more content is available in that direction.\n" +
                            "Inline photos, GIFs, and stickers from messaging apps also render directly below the message text.\n" +
                            "Tap Open to jump straight into the app or Dismiss to clear.",
                        iconBytes = null,
                        timestampMs = System.currentTimeMillis(),
                    ),
                ),
            )
        }
    }

    private fun attachOverlay(hostContext: Context) {
        tearDownCurrentOverlay()
        activeHostContext = hostContext

        measureDeviceCutout(hostContext)
        dispatchEnvironmentVisibility(hostContext.resources.configuration)

        val lifecycleOwner = ComposeOverlayLifecycleOwner().apply { onCreateAndResume() }
        activeLifecycleOwner = lifecycleOwner

        val blurDrawable = CapsuleBlurDrawable()
        cardBlurDrawable = blurDrawable

        val hostWm = (hostContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: windowManager
        activeHostWindowManager = hostWm
        val useDirectWm = OemCompatibilityHelper.isChineseOem

        val composeView = ComposeView(hostContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val state by coordinator.uiState.collectAsStateWithLifecycle()
                val audioBeat by audioVisualizerRepository.beatState.collectAsStateWithLifecycle()
                val blurSupported by _isBlurEnabled.collectAsStateWithLifecycle()
                val localeVersion by _appLocaleVersion.collectAsStateWithLifecycle()
                val selectedAppLocale = remember(localeVersion, hostContext) {
                    com.raf.capsuleos.presentation.common.resolveSelectedAppLocale(hostContext)
                }
                val forceCamera by forceCameraCircleStageState
                val suppressSatellite by suppressSatelliteStageState
                val heldPill by holdPillBeforeRingState
                val effectiveUiState = heldPill ?: state
                androidx.compose.runtime.CompositionLocalProvider(
                    com.raf.capsuleos.presentation.common.LocalCapsuleAppLocale provides selectedAppLocale,
                ) {
                MaterialTheme(colorScheme = OemCompatibilityHelper.safeDynamicDarkColorScheme(hostContext)) {
                    IslandCapsule(
                        uiState = effectiveUiState,
                        cornerRadiusDp = animatedCornerDpState.floatValue,
                        isBlurSupported = blurSupported,
                        scrubPresentation = scrubPresentationState.value,
                        isForceCameraCircleStage = forceCamera,
                        isSatelliteDelayedStage = suppressSatellite,
                        isBatterySaverThrottled = effectiveUiState.isBatterySaverActive &&
                            effectiveUiState.preferences.throttleShadersOnBatterySaver,
                        audioBeatState = audioBeat,
                        onHoldingStateChanged = { holding ->
                            if (isHoldingCapsuleState.value != holding) {
                                isHoldingCapsuleState.value = holding
                                updateSpringTargets()
                            }
                        },
                        onHoldPeekStart = { coordinator.onEvent(CapsuleEvent.HoldPeekStarted) },
                        onHoldPeekEnd = { coordinator.onEvent(CapsuleEvent.HoldPeekReleased) },
                        onTap = { coordinator.onEvent(CapsuleEvent.TapCapsule) },
                        onExpand = { coordinator.onEvent(CapsuleEvent.ExpandToFull) },
                        onLongHoldGesture = { coordinator.onEvent(CapsuleEvent.LongHoldCapsule) },
                        onDoubleTapGesture = { coordinator.onEvent(CapsuleEvent.DoubleTapCapsule) },
                        onExpandSatellite = {
                            holdPillBeforeRingState.value = null
                            forceCameraCircleStageState.value = false
                            suppressSatelliteStageState.value = false
                            coordinator.onEvent(CapsuleEvent.ExpandLeftSatellite)
                        },
                        onMergeSatelliteIntoMainBeforeCamera = {
                            collapseStageJob?.cancel()
                            collapseStageJob = null
                            holdPillBeforeRingState.value = null
                            forceCameraCircleStageState.value = false
                            suppressSatelliteStageState.value = true
                            updateSpringTargets()
                        },
                        onMergeToCameraBeforeExpand = {
                            collapseStageJob?.cancel()
                            collapseStageJob = null
                            holdPillBeforeRingState.value = null
                            suppressSatelliteStageState.value = false
                            forceCameraCircleStageState.value = true
                            updateSpringTargets()
                        },
                        onCycleSatellite = { direction -> coordinator.onEvent(CapsuleEvent.CycleLeftSatellite(direction)) },
                        onUserInteraction = { coordinator.onEvent(CapsuleEvent.UserInteractedInCard) },
                        onCycleContent = { direction -> coordinator.onEvent(CapsuleEvent.CycleContent(direction)) },
                        onVerticalScrubStart = ::startVerticalScrub,
                        onVerticalScrubProgress = ::updateVerticalScrub,
                        onVerticalScrubEnd = ::endVerticalScrub,
                        onSelectNotification = { index ->
                            coordinator.onEvent(CapsuleEvent.SelectNotification(index))
                        },
                        onOpenNotification = { alert ->
                            setOverlayKeyboardFocus(false)
                            notificationRepository.openNotificationOrApp(alert.key, alert.packageName)
                            coordinator.onEvent(CapsuleEvent.NotificationRemoved(alert.key))
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                        },
                        onTriggerNotificationAction = { alert, actionId, replyText ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            notificationRepository.executeNotificationAction(alert.key, actionId, replyText)
                            if (replyText != null) {
                                setOverlayKeyboardFocus(false)
                                coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            }
                        },
                        onDismissNotification = { alert ->
                            setOverlayKeyboardFocus(false)
                            notificationRepository.dismissNotification(alert.key)
                            coordinator.onEvent(CapsuleEvent.NotificationRemoved(alert.key))
                        },
                        onNotificationSwipeChanged = { offsetXDp, pullFraction ->
                            val density = hostContext.resources.displayMetrics.density.coerceAtLeast(1f)
                            notifSwipeOffsetXPx = offsetXDp * density * 1.15f
                            notifSwipePullFraction = pullFraction
                            applySpringsToActiveHost(hostContext)
                        },
                        onReplyFocusChanged = ::setOverlayKeyboardFocus,
                        onOpenMediaApp = { pkg ->
                            notificationRepository.openNotificationOrApp(null, pkg)
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                        },
                        onSelectMediaSession = { index ->
                            coordinator.onEvent(CapsuleEvent.SelectMediaSession(index))
                            audioVisualizerRepository.notifyMediaTransportHint()
                        },
                        onOpenAudioOutput = {
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            val activeMedia = coordinator.uiState.value.content as? CapsuleContent.Media
                            val shown = mediaSessionRepository.showSystemAudioOutputSwitcher(
                                activeMedia?.sessionTokenKey?.ifBlank { null },
                            )
                            if (!shown) {
                                launchSystemIntent(Intent(Settings.Panel.ACTION_VOLUME))
                            }
                        },
                        onLyricsActiveChanged = { active ->
                            coordinator.onEvent(CapsuleEvent.MediaLyricsExpandedChanged(active))
                        },
                        onTogglePlayPause = { tokenKey ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            mediaSessionRepository.togglePlayPause(tokenKey.ifBlank { null })
                            audioVisualizerRepository.notifyMediaTransportHint()
                        },
                        onSkipNext = { tokenKey ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            mediaSessionRepository.skipNext(tokenKey.ifBlank { null })
                            audioVisualizerRepository.notifyMediaTransportHint()
                        },
                        onSkipPrevious = { tokenKey ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            mediaSessionRepository.skipPrevious(tokenKey.ifBlank { null })
                            audioVisualizerRepository.notifyMediaTransportHint()
                        },
                        onSeekTo = { tokenKey, positionMs ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            mediaSessionRepository.seekTo(positionMs, tokenKey.ifBlank { null })
                            audioVisualizerRepository.notifyMediaTransportHint()
                        },
                        onToggleTorch = { enabled ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            torchRepository.setTorchEnabled(enabled)
                        },
                        onSetTorchStrength = { level ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            torchRepository.setTorchStrength(level)
                            coordinator.onEvent(
                                CapsuleEvent.TorchUpdated(
                                    torchRepository.currentSnapshot().copy(
                                        isEnabled = true,
                                        strengthLevel = level,
                                    ),
                                ),
                            )
                        },
                        onSetStreamVolume = { stream, value ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            volumeRepository.setStreamVolume(stream, value)
                            val snap = volumeRepository.currentSnapshot(stream)
                            val optimistic = snap.copy(
                                streams = snap.streams.map { info ->
                                    if (info.streamType == stream) {
                                        info.copy(current = value.coerceIn(0, info.max.coerceAtLeast(1)))
                                    } else {
                                        info
                                    }
                                },
                            )
                            coordinator.onEvent(CapsuleEvent.VolumeChanged(optimistic))
                        },
                        onCycleRingerMode = {
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            val updatedRinger = volumeRepository.cycleRingerMode()
                            val activeStream = (coordinator.uiState.value.content as? CapsuleContent.Volume)
                                ?.activeStream
                                ?: (coordinator.uiState.value.content as? CapsuleContent.NowBrief)
                                    ?.volume?.activeStream
                                ?: AudioStreamType.MEDIA
                            coordinator.onEvent(
                                CapsuleEvent.VolumeChanged(
                                    volumeRepository.currentSnapshot(activeStream).copy(ringerMode = updatedRinger),
                                ),
                            )
                        },
                        onSetRingerMode = { mode ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            val updatedRinger = volumeRepository.setRingerMode(mode)
                            if (mode == RingerModeState.SILENT && updatedRinger != RingerModeState.SILENT) {
                                coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            } else {
                                val activeStream = (coordinator.uiState.value.content as? CapsuleContent.Volume)
                                    ?.activeStream
                                    ?: (coordinator.uiState.value.content as? CapsuleContent.NowBrief)
                                        ?.volume?.activeStream
                                    ?: AudioStreamType.RING
                                coordinator.onEvent(
                                    CapsuleEvent.VolumeChanged(
                                        volumeRepository.currentSnapshot(activeStream).copy(ringerMode = updatedRinger),
                                    ),
                                )
                            }
                        },
                        onSetBrightnessPercent = { percent ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            val updated = brightnessRepository.setBrightnessPercent(percent)
                            coordinator.onEvent(CapsuleEvent.BrightnessChanged(updated))
                        },
                        onToggleAutoBrightness = {
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            val updated = brightnessRepository.toggleAutoBrightness()
                            coordinator.onEvent(CapsuleEvent.BrightnessChanged(updated))
                        },
                        onAnswerCall = { call ->
                            coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                            notificationRepository.answerCall(call.key)
                        },
                        onDeclineCall = { call ->
                            notificationRepository.declineCall(call.key)
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                        },
                        onOpenCallApp = { call ->
                            notificationRepository.openNotificationOrApp(call.key, call.packageName)
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                        },
                        onOpenLiveActivityApp = { live ->
                            if (live.key == IslandStateCoordinator.STACK_UPDATE_LIVE_KEY) {
                                val apkPath = pendingReadyApkPath
                                if (apkPath != null) {
                                    appUpdateRepository.launchInstaller(apkPath)
                                }
                                coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            } else {
                                notificationRepository.openNotificationOrApp(live.key, live.packageName.orEmpty())
                                coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            }
                        },
                        onTriggerLiveActivityAction = { live, actionId ->
                            if (live.key == IslandStateCoordinator.STACK_UPDATE_LIVE_KEY) {
                                when (actionId) {
                                    UPDATE_ACTION_CANCEL -> appUpdateRepository.cancelDownload()
                                    UPDATE_ACTION_INSTALL -> {
                                        val apkPath = pendingReadyApkPath
                                        if (apkPath != null) {
                                            appUpdateRepository.launchInstaller(apkPath)
                                        }
                                    }
                                    UPDATE_ACTION_DISMISS -> appUpdateRepository.dismissUpdatePrompt()
                                }
                                coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            } else {
                                coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                                notificationRepository.executeNotificationAction(live.key, actionId, null)
                                coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            }
                        },
                        onOpenSystemStatusSettings = { kind ->
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            val primaryIntent = when (kind) {
                                SystemStatusKind.AIRPLANE_MODE -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                                SystemStatusKind.DO_NOT_DISTURB -> Intent("android.settings.ZEN_MODE_SETTINGS")
                                SystemStatusKind.BATTERY_SAVER -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                                SystemStatusKind.VPN -> Intent(Settings.ACTION_VPN_SETTINGS)
                                SystemStatusKind.RINGER_MUTED -> Intent(Settings.ACTION_SOUND_SETTINGS)
                                SystemStatusKind.DATA_SAVER -> Intent(Settings.ACTION_DATA_USAGE_SETTINGS)
                            }
                            launchSystemIntent(primaryIntent) {
                                launchSystemIntent(Intent(Settings.ACTION_SETTINGS))
                            }
                        },
                        onOpenBluetoothSettings = {
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            launchSystemIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        },
                        onOpenHotspotSettings = {
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            launchSystemIntent(Intent("android.settings.TETHER_SETTINGS")) {
                                launchSystemIntent(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                            }
                        },
                        onLockScreen = ::triggerLockScreen,
                        onOpenNotificationShade = ::triggerOpenNotificationShade,
                        onOpenClock = {
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            val clockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { appContext.startActivity(clockIntent) }
                        },
                        onOpenCalendar = {
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                            val defaultCalIntent = Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_APP_CALENDAR)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            val launchedDefault = runCatching { appContext.startActivity(defaultCalIntent) }.isSuccess
                            if (!launchedDefault) {
                                val gcalIntent = appContext.packageManager
                                    .getLaunchIntentForPackage("com.google.android.calendar")
                                    ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                val launchedGcal = gcalIntent != null &&
                                    runCatching { appContext.startActivity(gcalIntent) }.isSuccess
                                if (!launchedGcal) {
                                    val fallbackUriIntent = Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { appContext.startActivity(fallbackUriIntent) }
                                }
                            }
                        },
                        onSelectMarketSymbol = { sym ->
                            coordinator.onEvent(CapsuleEvent.SelectMarketSymbol(sym))
                        },
                        onLaunchAppShortcut = { pkg ->
                            notificationRepository.openNotificationOrApp(null, pkg)
                            coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                        },
                        onOpenAppShortcuts = {
                            coordinator.onEvent(CapsuleEvent.ExpandAppShortcuts)
                        },
                        onOpenAppShortcutsSettings = {
                            coordinator.onEvent(CapsuleEvent.OpenAppShortcutsSettings)
                        },
                        onOpenVolumeMixer = {
                            coordinator.onEvent(CapsuleEvent.ExpandVolumeMixer)
                        },
                        onExecuteCustomViewAction = { action ->
                            coordinator.onEvent(CapsuleEvent.ExecuteCustomViewAction(action))
                        },
                        onStartSleepTimer = { mins ->
                            coordinator.onEvent(CapsuleEvent.StartSleepTimer(mins))
                        },
                        onCancelSleepTimer = {
                            coordinator.onEvent(CapsuleEvent.CancelSleepTimer)
                        },
                        onToggleStopwatch = {
                            coordinator.onEvent(CapsuleEvent.ToggleStopwatch)
                        },
                        onResetStopwatch = {
                            coordinator.onEvent(CapsuleEvent.ResetStopwatch)
                        },
                        onDownloadAppUpdate = { info ->
                            coordinator.onEvent(CapsuleEvent.StartAppUpdateDownload(info))
                        },
                        onDismissAppUpdate = {
                            coordinator.onEvent(CapsuleEvent.DismissAppUpdateAvailable)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                }
            }
        }

        val container = object : FrameLayout(hostContext) {
            private val gestureExclusionRect = Rect()
            private val gestureExclusionRects = listOf(gestureExclusionRect)

            override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                super.onLayout(changed, left, top, right, bottom)
                val w = right - left
                val h = bottom - top
                if (w > 0 && h > 0) {
                    gestureExclusionRect.set(0, 0, w, h)
                    systemGestureExclusionRects = gestureExclusionRects
                }
            }

            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                val isState3 = coordinator.uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED
                if (ev.action == MotionEvent.ACTION_OUTSIDE && isState3 && !isReplyInputFocused) {
                    val sinceExpand = System.currentTimeMillis() - state3EnteredAtMs
                    if (sinceExpand > 360L) {
                        coordinator.onEvent(CapsuleEvent.CollapseCapsule)
                    }
                    return true
                }
                if (ev.action == MotionEvent.ACTION_DOWN || ev.action == MotionEvent.ACTION_MOVE) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    if (isState3) {
                        coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
                    }
                }
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        activeContainer = container

        val auraComposeView = ComposeView(hostContext).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    val auraState by coordinator.uiState.collectAsStateWithLifecycle()
                    val audioBeat by audioVisualizerRepository.beatState.collectAsStateWithLifecycle()
                    MaterialTheme(colorScheme = OemCompatibilityHelper.safeDynamicDarkColorScheme(hostContext)) {
                        val (auraColorA, auraColorB) = resolveOuterExpansionAuraColors(
                            state = auraState,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            tertiaryColor = MaterialTheme.colorScheme.tertiary,
                        )
                        val layoutSpec = computeCapsuleLayoutDpSpec(
                            state = auraState,
                            isHoldingCapsule = false,
                        )
                        val edgeMode = when {
                            !auraState.isLandscape -> 0
                            auraState.cutout.landscapeCameraSide == LandscapeCameraSide.RIGHT -> 2
                            else -> 1
                        }
                        val cutoutOriginNormalized = if (auraState.isLandscape) {
                            Offset(if (edgeMode == 2) 1f else 0f, 0.5f)
                        } else {
                            Offset(
                                x = when (auraState.preferences.cameraPosition) {
                                    CameraAnchorPosition.LEFT -> 0.16f
                                    CameraAnchorPosition.RIGHT -> 0.84f
                                    CameraAnchorPosition.CENTER -> 0.5f
                                },
                                y = 0f,
                            )
                        }
                        val isAuraMediaPlaying = (auraState.content as? CapsuleContent.Media)?.isPlaying == true
                        val isAuraBatteryThrottled = auraState.isBatterySaverActive &&
                            auraState.preferences.throttleShadersOnBatterySaver
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (auraState.isLandscape) {
                                val outerAuraWidthDp = (auraState.cutout.landscapeHoleEdgeInsetDp + layoutSpec.widthDp + 44f)
                                    .coerceAtLeast(220f)
                                    .dp
                                OuterScreenExpansionAura(
                                    visible = shouldShowOuterExpansionAura(auraState),
                                    colorA = auraColorA,
                                    colorB = auraColorB,
                                    screenCornerRadiusDp = auraState.cutout.screenTopCornerRadiusDp.coerceIn(28f, 52f),
                                    spreadDp = auraState.preferences.outerGlowSpreadDp.coerceIn(40f, 110f),
                                    animationStyle = auraState.preferences.animationStyle,
                                    animationSpeed = auraState.preferences.animationSpeed,
                                    intensityScale = auraState.preferences.outerGlowIntensity,
                                    dotIntensityScale = auraState.preferences.dotNeuronDensity,
                                    edgeMode = edgeMode,
                                    cutoutOriginNormalized = cutoutOriginNormalized,
                                    audioBeatState = audioBeat,
                                    isMediaPlaying = isAuraMediaPlaying,
                                    isBatterySaverThrottled = isAuraBatteryThrottled,
                                    modifier = Modifier
                                        .align(
                                            if (edgeMode == 2) Alignment.CenterEnd else Alignment.CenterStart,
                                        )
                                        .width(outerAuraWidthDp)
                                        .fillMaxHeight(),
                                )
                            } else {
                                val outerAuraHeightDp = (layoutSpec.topYDp + layoutSpec.heightDp + 36f)
                                    .coerceAtLeast(180f)
                                    .dp
                                OuterScreenExpansionAura(
                                    visible = shouldShowOuterExpansionAura(auraState),
                                    colorA = auraColorA,
                                    colorB = auraColorB,
                                    screenCornerRadiusDp = auraState.cutout.screenTopCornerRadiusDp.coerceIn(28f, 52f),
                                    spreadDp = auraState.preferences.outerGlowSpreadDp.coerceIn(40f, 110f),
                                    animationStyle = auraState.preferences.animationStyle,
                                    animationSpeed = auraState.preferences.animationSpeed,
                                    intensityScale = auraState.preferences.outerGlowIntensity,
                                    dotIntensityScale = auraState.preferences.dotNeuronDensity,
                                    edgeMode = 0,
                                    cutoutOriginNormalized = cutoutOriginNormalized,
                                    audioBeatState = audioBeat,
                                    isMediaPlaying = isAuraMediaPlaying,
                                    isBatterySaverThrottled = isAuraBatteryThrottled,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .height(outerAuraHeightDp),
                                )
                            }
                        }
                    }
                }
            }
        val auraContainer = FrameLayout(hostContext).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            addView(
                auraComposeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }

        val state = coordinator.uiState.value
        val spec = computeTargetWindowSpec(hostContext, state)
        val initialDensity = hostContext.resources.displayMetrics.density.coerceAtLeast(1f)
        forceCameraCircleStageState.value = false
        suppressSatelliteStageState.value = false
        holdPillBeforeRingState.value = null
        skipNextCollapseStaging = false
        snapSpringsTo(spec)
        blurDrawable.setCornerRadiusPx(spec.cornerDp * initialDensity)

        val auraHeightPx = (hostContext.resources.displayMetrics.heightPixels * 0.52f)
            .roundToInt()
            .coerceAtLeast(1)
        val baseAuraParams = WindowManager.LayoutParams().apply {
            type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = auraHeightPx
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 0
            format = PixelFormat.TRANSLUCENT
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        val baseMainParams = WindowManager.LayoutParams().apply {
            type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            width = spec.widthPx.roundToInt().coerceAtLeast(1)
            height = spec.heightPx.roundToInt().coerceAtLeast(1)
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = spec.offsetXPx.roundToInt()
            y = spec.topYPx.roundToInt()
            format = PixelFormat.TRANSLUCENT
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        fun attachDirectWindowHost(priorError: String? = null) {
            runCatching {
                hostWm.addView(auraContainer, baseAuraParams)
                activeDirectAuraView = auraContainer
                activeDirectAuraParams = baseAuraParams
            }
            val mainAttach = runCatching {
                hostWm.addView(container, baseMainParams)
                activeDirectView = container
                activeDirectParams = baseMainParams
                syncAuraWindowHeight(hostContext)
                startObservingWindowState()
            }
            if (mainAttach.isSuccess) {
                _overlayHealthStatus.value = OverlayHealthStatus(
                    mode = OverlayHostMode.DIRECT_WM,
                    isWindowAttached = true,
                    lastError = priorError,
                )
            } else {
                _overlayHealthStatus.value = OverlayHealthStatus(
                    mode = OverlayHostMode.FAILED,
                    isWindowAttached = false,
                    lastError = mainAttach.exceptionOrNull()?.message ?: priorError ?: "addView failed",
                )
            }
        }

        if (useDirectWm) {
            // Chinese OEM skins (HyperOS, ColorOS, OriginOS, HarmonyOS) can kill or corrupt Dialog windows.
            attachDirectWindowHost()
        } else {
            val auraDialog = Dialog(hostContext, android.R.style.Theme_Translucent_NoTitleBar).apply {
                requestWindowFeature(Window.FEATURE_NO_TITLE)
                setContentView(auraContainer)
                window?.let { auraWin ->
                    auraWin.decorView.setPadding(0, 0, 0, 0)
                    auraWin.setDimAmount(0f)
                    auraWin.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    auraWin.attributes = WindowManager.LayoutParams().apply {
                        copyFrom(auraWin.attributes)
                        copyFrom(baseAuraParams)
                    }
                }
            }
            val dialog = Dialog(hostContext, android.R.style.Theme_Translucent_NoTitleBar).apply {
                requestWindowFeature(Window.FEATURE_NO_TITLE)
                setContentView(container)
                window?.let { win ->
                    win.decorView.setPadding(0, 0, 0, 0)
                    win.setBackgroundDrawable(blurDrawable)
                    win.setDimAmount(0f)
                    win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    win.attributes = WindowManager.LayoutParams().apply {
                        copyFrom(win.attributes)
                        copyFrom(baseMainParams)
                    }
                }
            }
            runCatching {
                auraDialog.show()
                activeAuraDialog = auraDialog
                syncAuraWindowHeight(hostContext)
            }
            val dialogResult = runCatching {
                dialog.show()
                activeDialog = dialog
                startObservingWindowState()
            }
            if (dialogResult.isSuccess) {
                _overlayHealthStatus.value = OverlayHealthStatus(
                    mode = OverlayHostMode.DIALOG,
                    isWindowAttached = true,
                    lastError = null,
                )
            } else {
                val errMsg = dialogResult.exceptionOrNull()?.message ?: "Dialog.show failed"
                runCatching { activeAuraDialog?.dismiss() }
                activeAuraDialog = null
                runCatching { (auraContainer.parent as? android.view.ViewGroup)?.removeView(auraContainer) }
                runCatching { (container.parent as? android.view.ViewGroup)?.removeView(container) }
                attachDirectWindowHost(priorError = errMsg)
            }
        }
    }

    private fun tearDownCurrentOverlay() {
        stopSpringLoop()
        clearScrubState()
        collapseStageJob?.cancel()
        collapseStageJob = null
        forceCameraCircleStageState.value = false
        suppressSatelliteStageState.value = false
        holdPillBeforeRingState.value = null
        isHoldingCapsuleState.value = false
        isReplyInputFocused = false
        notifSwipeOffsetXPx = 0f
        notifSwipePullFraction = 0f
        windowObserverJob?.cancel()
        windowObserverJob = null
        statusBarIconController.restoreIcons()
        statusBarIconController.setSystemHeadsUpSuppressed(false)
        audioVisualizerRepository.setCaptureSession(shouldAttach = false, isPlaying = false)
        marketIdleDisconnectJob?.cancel()
        marketIdleDisconnectJob = null
        marketIdlePaused = false
        marketTickerRepository.setSubscription(enabled = false, symbols = emptyList())
        runCatching { activeDialog?.dismiss() }
        activeDialog = null
        runCatching { activeAuraDialog?.dismiss() }
        activeAuraDialog = null
        val hostWm = activeHostWindowManager ?: windowManager
        activeDirectView?.let { direct ->
            runCatching { hostWm.removeViewImmediate(direct) }
        }
        activeDirectAuraView?.let { directAura ->
            runCatching { hostWm.removeViewImmediate(directAura) }
        }
        activeDirectView = null
        activeDirectAuraView = null
        activeDirectParams = null
        activeDirectAuraParams = null
        activeHostWindowManager = null
        activeContainer = null
        activeLifecycleOwner?.onDestroy()
        activeLifecycleOwner = null
        activeHostContext = null
        cardBlurDrawable = null
        _overlayHealthStatus.value = OverlayHealthStatus()
    }

    private fun applyEffectiveAudioSyncConfig(
        prefs: com.raf.capsuleos.domain.model.CapsulePreferences = coordinator.uiState.value.preferences,
    ) {
        audioVisualizerRepository.setAudioSyncConfig(
            bluetoothDelayMs = prefs.bluetoothAudioSyncOffsetMs,
            autoBluetoothDelay = true,
        )
    }

    private fun collectDomainStreams() {
        scope.launch {
            settingsRepository.observePreferences().collectLatest { prefs ->
                applyEffectiveAudioSyncConfig(prefs)
                coordinator.updatePreferences(prefs)
                if (prefs.autoCheckAppUpdates && !lastAutoUpdateCheckTrigger) {
                    lastAutoUpdateCheckTrigger = true
                    appUpdateRepository.checkForUpdates(force = false)
                } else if (!prefs.autoCheckAppUpdates) {
                    lastAutoUpdateCheckTrigger = false
                }
            }
        }
        scope.launch {
            settingsRepository.observePreferences()
                .map { prefs -> prefs.effectiveShortcutCategories(appContext.getString(R.string.label_shortcut_category_default, 1)) }
                .distinctUntilChanged()
                .collectLatest { categories ->
                    val resolvedCategories = resolveAppShortcutCategories(appContext, categories)
                    val firstApps = resolvedCategories.firstOrNull()?.apps.orEmpty()
                    coordinator.onEvent(
                        CapsuleEvent.AppShortcutsUpdated(
                            apps = firstApps,
                            categories = resolvedCategories,
                        ),
                    )
                }
        }
        scope.launch {
            settingsRepository.observePreferences()
                .map { it.customView }
                .distinctUntilChanged()
                .collectLatest { config ->
                    if (!config.enabled) {
                        coordinator.onEvent(CapsuleEvent.CustomViewUpdated(null))
                    } else {
                        val imageBytes = kotlinx.coroutines.withContext(Dispatchers.IO) {
                            loadCustomViewImageBytes(config.imagePath)
                        }
                        coordinator.onEvent(
                            CapsuleEvent.CustomViewUpdated(
                                CapsuleContent.CustomView(
                                    pillIcon = config.pillIcon,
                                    pillText = config.pillText,
                                    expandedTitle = config.expandedTitle,
                                    expandedBody = config.expandedBody,
                                    imageBytes = imageBytes,
                                    actions = config.actions.take(CustomViewConfig.MAX_ACTION_BUTTONS),
                                ),
                            ),
                        )
                    }
                }
        }
        scope.launch {
            combine(
                marketTickerRepository.snapshots,
                marketTickerRepository.isConnected,
            ) { snaps, connected -> snaps to connected }
                .collectLatest { (snaps, connected) ->
                    coordinator.onEvent(CapsuleEvent.MarketTickersUpdated(snaps, connected))
                }
        }
        scope.launch {
            appUpdateRepository.updateState.collectLatest { updateState ->
                val liveActivity = when (updateState) {
                    is AppUpdateState.Downloading -> {
                        pendingReadyApkPath = null
                        CapsuleContent.LiveActivity(
                            key = IslandStateCoordinator.STACK_UPDATE_LIVE_KEY,
                            title = "RAF Capsule v${updateState.info.versionName}",
                            statusText = "${updateState.progressPercent}%",
                            subtitle = "Downloading update…",
                            packageName = appContext.packageName,
                            progress = updateState.progressPercent,
                            progressMax = 100,
                            actions = listOf(
                                CapsuleContent.NotificationActionItem(
                                    actionId = UPDATE_ACTION_CANCEL,
                                    label = "Cancel",
                                ),
                            ),
                        )
                    }
                    is AppUpdateState.Verifying -> {
                        pendingReadyApkPath = null
                        CapsuleContent.LiveActivity(
                            key = IslandStateCoordinator.STACK_UPDATE_LIVE_KEY,
                            title = "RAF Capsule v${updateState.info.versionName}",
                            statusText = "99%",
                            subtitle = "Verifying signature & SHA-256…",
                            packageName = appContext.packageName,
                            progress = 99,
                            progressMax = 100,
                        )
                    }
                    is AppUpdateState.ReadyToInstall -> {
                        pendingReadyApkPath = updateState.apkFilePath
                        CapsuleContent.LiveActivity(
                            key = IslandStateCoordinator.STACK_UPDATE_LIVE_KEY,
                            title = "RAF Capsule v${updateState.info.versionName}",
                            statusText = "Install",
                            subtitle = "Verified update ready to install",
                            packageName = appContext.packageName,
                            progress = 100,
                            progressMax = 100,
                            actions = listOf(
                                CapsuleContent.NotificationActionItem(
                                    actionId = UPDATE_ACTION_INSTALL,
                                    label = "Install",
                                ),
                                CapsuleContent.NotificationActionItem(
                                    actionId = UPDATE_ACTION_DISMISS,
                                    label = "Dismiss",
                                ),
                            ),
                        )
                    }
                    else -> {
                        pendingReadyApkPath = null
                        null
                    }
                }
                coordinator.onEvent(CapsuleEvent.AppUpdateLiveActivityUpdated(liveActivity))
                coordinator.onEvent(
                    CapsuleEvent.AppUpdateAvailableUpdated((updateState as? AppUpdateState.Available)?.info),
                )
            }
        }
        scope.launch {
            mediaSessionRepository.observeActiveMedia().collectLatest { media ->
                coordinator.onEvent(CapsuleEvent.MediaUpdated(media))
            }
        }
        scope.launch {
            mediaSessionRepository.observeMediaSessions().collectLatest { sessions ->
                coordinator.onEvent(CapsuleEvent.MediaSessionsUpdated(sessions))
            }
        }
        scope.launch {
            notificationRepository.observeNotificationEvents().collectLatest { event ->
                coordinator.onEvent(event)
            }
        }
        scope.launch {
            torchRepository.observeTorchState().collectLatest { torch ->
                coordinator.onEvent(CapsuleEvent.TorchUpdated(torch))
            }
        }
        scope.launch {
            volumeRepository.observeVolumeChanges().collectLatest { volume ->
                coordinator.onEvent(CapsuleEvent.VolumeChanged(volume))
            }
        }
        scope.launch {
            bluetoothRepository.observeBluetoothEvents().collectLatest { event ->
                coordinator.onEvent(event)
            }
        }
        scope.launch {
            systemEventsRepository.observeSystemEvents().collectLatest { event ->
                coordinator.onEvent(event)
            }
        }
        scope.launch {
            brightnessRepository.observeBrightnessChanges().collectLatest { brightness ->
                coordinator.onEvent(CapsuleEvent.BrightnessChanged(brightness))
            }
        }
        scope.launch {
            systemEventsRepository.observeWeatherSummary().collectLatest { weather ->
                coordinator.onEvent(CapsuleEvent.WeatherUpdated(weather))
            }
        }
    }

    private fun collectEffects() {
        scope.launch {
            coordinator.effects.collectLatest { effect ->
                when (effect) {
                    is CapsuleEffect.LaunchApp -> {
                        notificationRepository.openNotificationOrApp(effect.notificationKey, effect.packageName)
                    }
                    CapsuleEffect.LockScreen -> triggerLockScreen()
                    CapsuleEffect.OpenNotificationShade -> triggerOpenNotificationShade()
                    CapsuleEffect.ToggleTorch -> {
                        val nextEnabled = !torchRepository.currentSnapshot().isEnabled
                        torchRepository.setTorchEnabled(nextEnabled)
                    }
                    CapsuleEffect.ToggleMediaPlayPause -> {
                        mediaSessionRepository.togglePlayPause()
                    }
                    CapsuleEffect.PauseMediaPlayback -> {
                        mediaSessionRepository.pauseActiveMedia()
                    }
                    is CapsuleEffect.LoadMarketKlines -> {
                        val symbol = effect.symbol
                        coordinator.onEvent(CapsuleEvent.MarketKlinesUpdated(symbol, emptyList(), isLoading = true))
                        scope.launch(Dispatchers.IO) {
                            val result = marketTickerRepository.fetchKlines(symbol)
                            coordinator.onEvent(
                                CapsuleEvent.MarketKlinesUpdated(
                                    symbol = symbol,
                                    klines = result.getOrDefault(emptyList()),
                                    isLoading = false,
                                ),
                            )
                        }
                    }
                    is CapsuleEffect.SwitchMediaSession -> {
                        mediaSessionRepository.selectMediaSession(effect.sessionTokenKey)
                    }
                    CapsuleEffect.OpenAppShortcutsSettings -> openAppShortcutsSettingsScreen()
                    is CapsuleEffect.ExecuteCustomViewAction -> executeCustomViewAction(effect.action)
                    is CapsuleEffect.StartAppUpdateDownload -> appUpdateRepository.startDownload(effect.info)
                    CapsuleEffect.DismissAppUpdateAvailable -> appUpdateRepository.dismissUpdatePrompt()
                }
            }
        }
    }

    private fun loadCustomViewImageBytes(imagePath: String?): ByteArray? {
        val path = imagePath?.takeIf(String::isNotBlank) ?: return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxDim <= 0) return@runCatching file.readBytes()
            var sample = 1
            while (maxDim / sample > 960) {
                sample *= 2
            }
            val bitmap = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return@runCatching null
            val bytes = ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.toByteArray()
            }
            bitmap.recycle()
            bytes
        }.getOrNull()
    }

    private fun executeCustomViewAction(action: CustomViewActionButton) {
        val target = action.targetValue.trim()
        val bal = OemCompatibilityHelper.buildBackgroundLaunchOptions()
        when (action.actionType) {
            CustomViewActionType.OPEN_LINK -> {
                if (target.isEmpty()) return
                val uriString = if (target.contains("://")) target else "https://$target"
                val intent = Intent(Intent.ACTION_VIEW, uriString.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { appContext.startActivity(intent, bal) }
            }
            CustomViewActionType.OPEN_APP -> {
                if (target.isEmpty()) return
                notificationRepository.openNotificationOrApp(null, target)
            }
            CustomViewActionType.COPY_TEXT -> {
                if (target.isEmpty()) return
                val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText(action.label.ifBlank { "RAF Capsule" }, target))
            }
            CustomViewActionType.SHARE_TEXT -> {
                if (target.isEmpty()) return
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, target)
                }
                val chooser = Intent.createChooser(share, action.label.ifBlank { null }).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { appContext.startActivity(chooser, bal) }
            }
        }
    }

    private fun openAppShortcutsSettingsScreen() {
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
            ?: return
        launchIntent.putExtra(CAPSULE_EXTRA_START_ROUTE, CAPSULE_ROUTE_APP_SHORTCUTS)
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP,
        )
        runCatching {
            appContext.startActivity(launchIntent, OemCompatibilityHelper.buildBackgroundLaunchOptions())
        }
    }

    private fun startObservingWindowState() {
        windowObserverJob?.cancel()
        windowObserverJob = scope.launch {
            var lastVisualState: CapsuleVisualState? = null
            var lastQsRingOnly = false
            var lastAuraLandscape = coordinator.uiState.value.isLandscape
            var lastAuraSide = coordinator.uiState.value.cutout.landscapeCameraSide
            var lastSwipeJiggleSeq = coordinator.uiState.value.swipeJiggleSeq

            coordinator.uiState.collect { state ->
                val shouldSuppressHeadsUp = _isAccessibilityActive.value &&
                    !_isUserPaused.value &&
                    state.preferences.suppressSystemHeadsUp &&
                    !state.isQsRingOnlyActive
                statusBarIconController.setSystemHeadsUpSuppressed(shouldSuppressHeadsUp)

                val isBatterySaverThrottled = state.isBatterySaverActive &&
                    state.preferences.throttleShadersOnBatterySaver
                val isMarketEligible = _isAccessibilityActive.value &&
                    !_isUserPaused.value &&
                    state.preferences.enableLiveMarketTicker &&
                    state.preferences.selectedMarketSymbols.isNotEmpty() &&
                    state.visualState != CapsuleVisualState.HIDDEN_SYSTEM &&
                    !state.isQsRingOnlyActive &&
                    !state.isFullscreen &&
                    !isBatterySaverThrottled
                val isMarketActivelyDisplayed = state.content is CapsuleContent.MarketTicker && (
                    state.visualState == CapsuleVisualState.STATE2_HORIZONTAL_PILL ||
                        state.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED
                    )
                val isPeriodicMarketMode =
                    state.preferences.marketHorizontalDisplayMode != MarketHorizontalDisplayMode.ALWAYS
                if (!isMarketEligible) {
                    marketIdleDisconnectJob?.cancel()
                    marketIdleDisconnectJob = null
                    marketIdlePaused = false
                    marketTickerRepository.setSubscription(enabled = false, symbols = emptyList())
                } else if (isMarketActivelyDisplayed) {
                    marketIdleDisconnectJob?.cancel()
                    marketIdleDisconnectJob = null
                    marketIdlePaused = false
                    marketTickerRepository.setSubscription(
                        enabled = true,
                        symbols = state.preferences.selectedMarketSymbols,
                    )
                } else if (isPeriodicMarketMode || state.visualState == CapsuleVisualState.STATE1_CUTOUT_ANCHOR) {
                    marketIdleDisconnectJob?.cancel()
                    marketIdleDisconnectJob = null
                    marketIdlePaused = true
                    marketTickerRepository.setSubscription(enabled = false, symbols = emptyList())
                } else if (!marketIdlePaused) {
                    marketTickerRepository.setSubscription(
                        enabled = true,
                        symbols = state.preferences.selectedMarketSymbols,
                    )
                    if (marketIdleDisconnectJob?.isActive != true) {
                        marketIdleDisconnectJob = scope.launch {
                            delay(10.seconds)
                            marketIdlePaused = true
                            marketTickerRepository.setSubscription(enabled = false, symbols = emptyList())
                        }
                    }
                }

                val activeMedia = state.content as? CapsuleContent.Media
                val anySessionPlaying = activeMedia?.isPlaying == true || state.mediaSessions.any { it.isPlaying }
                val isMediaSurfaceVisible = !_isUserPaused.value &&
                    !state.isQsRingOnlyActive &&
                    when (state.visualState) {
                        CapsuleVisualState.STATE3_FULL_EXPANDED -> activeMedia != null
                        CapsuleVisualState.STATE2_HORIZONTAL_PILL -> activeMedia != null
                        CapsuleVisualState.STATE1_CUTOUT_ANCHOR ->
                            state.preferences.horizontalMediaGlowStyle == HorizontalMediaGlowStyle.CAMERA_RING &&
                                (activeMedia != null || anySessionPlaying)
                        CapsuleVisualState.HIDDEN_SYSTEM -> false
                    }
                audioVisualizerRepository.setCaptureSession(
                    shouldAttach = isMediaSurfaceVisible && !isBatterySaverThrottled,
                    isPlaying = isMediaSurfaceVisible && anySessionPlaying && !isBatterySaverThrottled,
                )

                val container = activeContainer ?: return@collect
                val win = activeDialog?.window
                val directView = activeDirectView
                if (win == null && directView == null) return@collect
                val host = activeHostContext ?: return@collect

                if (state.isLandscape != lastAuraLandscape || state.cutout.landscapeCameraSide != lastAuraSide) {
                    lastAuraLandscape = state.isLandscape
                    lastAuraSide = state.cutout.landscapeCameraSide
                    syncAuraWindowHeight(host)
                }

                setOverlayNotTouchableForQs(state.isQsRingOnlyActive)

                val isVisible = state.visualState != CapsuleVisualState.HIDDEN_SYSTEM
                val rootDecor = win?.decorView ?: directView
                val auraDecor = activeAuraDialog?.window?.decorView ?: activeDirectAuraView
                if (isVisible) {
                    container.animate().cancel()
                    auraDecor?.animate()?.cancel()
                    if (rootDecor != null && rootDecor.visibility != View.VISIBLE) {
                        rootDecor.visibility = View.VISIBLE
                    }
                    if (auraDecor != null && auraDecor.visibility != View.VISIBLE) {
                        auraDecor.visibility = View.VISIBLE
                    }
                    container.visibility = View.VISIBLE
                    auraDecor?.let { if (it.alpha < 0.999f) it.animate().alpha(1f).setDuration(140L).start() }
                    if (container.alpha < 0.999f && lastVisualState != CapsuleVisualState.HIDDEN_SYSTEM) {
                        container.animate().alpha(1f).setDuration(120L).start()
                    }
                }
                if (state.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED) {
                    setOverlayKeyboardFocus(false)
                }

                if (state.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                    lastVisualState != CapsuleVisualState.STATE3_FULL_EXPANDED
                ) {
                    state3EnteredAtMs = System.currentTimeMillis()
                }
                val wasHidden = lastVisualState == CapsuleVisualState.HIDDEN_SYSTEM
                val wasState3 = lastVisualState == CapsuleVisualState.STATE3_FULL_EXPANDED
                val wasQsRingOnly = lastQsRingOnly
                lastVisualState = state.visualState
                lastQsRingOnly = state.isQsRingOnlyActive

                val activeScrub = activeScrubSession
                if (activeScrub != null) {
                    val isExpectedTransition = !activeScrub.isFingerDown &&
                        state.visualState == activeScrub.expectedCoastVisualState
                    if (state.visualState != CapsuleVisualState.HIDDEN_SYSTEM &&
                        (activeScrub.isFingerDown || isExpectedTransition)
                    ) {
                        return@collect
                    }
                    clearScrubState()
                }

                if (state.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
                    collapseStageJob?.cancel()
                    collapseStageJob = null
                    holdPillBeforeRingState.value = null
                    forceCameraCircleStageState.value = false
                    suppressSatelliteStageState.value = false
                    activeMotionStiffness = CAPSULE_EXPAND_STIFFNESS
                    activeMotionDamping = CAPSULE_EXPAND_DAMPING
                    updateSpringTargets()
                    return@collect
                }

                if (!isVisible) {
                    collapseStageJob?.cancel()
                    collapseStageJob = null
                    holdPillBeforeRingState.value = null
                    forceCameraCircleStageState.value = false
                    suppressSatelliteStageState.value = false
                    skipNextCollapseStaging = false
                    activeMotionStiffness = CAPSULE_SPRING_STIFFNESS
                    activeMotionDamping = CAPSULE_SPRING_DAMPING
                    if (rootDecor?.isVisible == true || container.isVisible) {
                        container.animate().cancel()
                        auraDecor?.animate()?.cancel()
                        auraDecor?.animate()?.alpha(0f)?.setDuration(130L)?.start()
                        container.animate()
                            .alpha(0f)
                            .setDuration(130L)
                            .withEndAction {
                                if (coordinator.uiState.value.visualState == CapsuleVisualState.HIDDEN_SYSTEM) {
                                    rootDecor?.visibility = View.GONE
                                    (activeAuraDialog?.window?.decorView ?: activeDirectAuraView)?.visibility = View.GONE
                                    container.visibility = View.GONE
                                }
                            }
                            .start()
                    }
                    return@collect
                }

                if (wasHidden) {
                    collapseStageJob?.cancel()
                    collapseStageJob = null
                    holdPillBeforeRingState.value = null
                    forceCameraCircleStageState.value = false
                    suppressSatelliteStageState.value = false
                    skipNextCollapseStaging = false
                    activeMotionStiffness = CAPSULE_SPRING_STIFFNESS
                    activeMotionDamping = CAPSULE_SPRING_DAMPING
                    val spec = computeTargetWindowSpec(host, state)
                    snapSpringsTo(spec)
                    applySpringsToActiveHost(host)
                    container.animate().cancel()
                    container.alpha = 0f
                    container.animate().alpha(1f).setDuration(160L).start()
                    return@collect
                }

                // When collapsing from Horizontal Expand -> Camera Ring while the separated circle
                // remains active, DO NOT merge/hide/re-separate the circle — let the horizontal
                // capsule smoothly shrink to the camera ring while the separated circle glides beside it.
                if (state.isQsRingOnlyActive) {
                    collapseStageJob?.cancel()
                    collapseStageJob = null
                    holdPillBeforeRingState.value = null
                    forceCameraCircleStageState.value = false
                    suppressSatelliteStageState.value = false
                    activeMotionStiffness = CAPSULE_COLLAPSE_STIFFNESS
                    activeMotionDamping = CAPSULE_COLLAPSE_DAMPING
                    updateSpringTargets()
                    return@collect
                }

                val suppressStaging = skipNextCollapseStaging
                skipNextCollapseStaging = false
                if (wasState3) {
                    activeMotionStiffness = CAPSULE_COLLAPSE_STIFFNESS
                    activeMotionDamping = CAPSULE_COLLAPSE_DAMPING
                    collapseStageJob?.cancel()
                    val hasSatellite = state.leftSatellite != null
                    if (hasSatellite) {
                        // Collapse fully into the main capsule FIRST with left circle completely gone;
                        // only after the main capsule has completely settled, separate the left circle.
                        forceCameraCircleStageState.value = false
                        suppressSatelliteStageState.value = true
                        updateSpringTargets()
                        val mainOnlySpec = computeTargetWindowSpec(host, state.copy(leftSatellite = null))
                        collapseStageJob = scope.launch {
                            val startMs = SystemClock.uptimeMillis()
                            while (SystemClock.uptimeMillis() - startMs < 520L) {
                                delay(16L.milliseconds)
                                val closeToMain = abs(widthSpring.value - mainOnlySpec.widthPx) <= 1.5f &&
                                    abs(heightSpring.value - mainOnlySpec.heightPx) <= 1.5f &&
                                    abs(offsetXSpring.value - mainOnlySpec.offsetXPx) <= 1.5f &&
                                    abs(widthSpring.velocity) <= 12f &&
                                    abs(heightSpring.velocity) <= 12f
                                if (closeToMain) break
                            }
                            delay(150L.milliseconds)

                            val finalState = coordinator.uiState.value
                            if (finalState.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED &&
                                finalState.visualState != CapsuleVisualState.HIDDEN_SYSTEM &&
                                !finalState.isQsRingOnlyActive
                            ) {
                                suppressSatelliteStageState.value = false
                                activeMotionStiffness = CAPSULE_SPRING_STIFFNESS
                                activeMotionDamping = CAPSULE_SPRING_DAMPING
                                updateSpringTargets()
                            }
                        }
                    } else if (!suppressStaging && state.visualState == CapsuleVisualState.STATE2_HORIZONTAL_PILL) {
                        forceCameraCircleStageState.value = false
                        suppressSatelliteStageState.value = false
                        updateSpringTargets()
                    } else {
                        forceCameraCircleStageState.value = false
                        suppressSatelliteStageState.value = false
                        updateSpringTargets()
                    }
                    return@collect
                }

                // Returning from QS-only ring when both horizontal pill and left satellite are active:
                // restore main horizontal pill first, then slightly delay left circle separation.
                if (wasQsRingOnly &&
                    !state.isQsRingOnlyActive &&
                    state.visualState == CapsuleVisualState.STATE2_HORIZONTAL_PILL &&
                    state.leftSatellite != null
                ) {
                    collapseStageJob?.cancel()
                    forceCameraCircleStageState.value = false
                    suppressSatelliteStageState.value = true
                    updateSpringTargets()
                    val mainOnlySpec = computeTargetWindowSpec(host, state.copy(leftSatellite = null))
                    collapseStageJob = scope.launch {
                        val startMs = SystemClock.uptimeMillis()
                        while (SystemClock.uptimeMillis() - startMs < 250L) {
                            delay(16L.milliseconds)
                            val closeToMain = abs(widthSpring.value - mainOnlySpec.widthPx) <= 3.5f &&
                                abs(offsetXSpring.value - mainOnlySpec.offsetXPx) <= 3.5f
                            if (closeToMain) break
                        }
                        delay(90L.milliseconds)
                        val latestState = coordinator.uiState.value
                        if (!latestState.isQsRingOnlyActive &&
                            latestState.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED &&
                            latestState.visualState != CapsuleVisualState.HIDDEN_SYSTEM
                        ) {
                            suppressSatelliteStageState.value = false
                            updateSpringTargets()
                        }
                    }
                    return@collect
                }

                if (state.swipeJiggleSeq != lastSwipeJiggleSeq) {
                    lastSwipeJiggleSeq = state.swipeJiggleSeq
                    val density = host.resources.displayMetrics.density.coerceAtLeast(1f)
                    val dir = if (state.swipeDirection < 0) -1f else 1f
                    jiggleUntilMs = SystemClock.uptimeMillis() + CAPSULE_JIGGLE_DURATION_MS
                    if (state.isLandscape) {
                        topYSpring.velocity = dir * CAPSULE_JIGGLE_VELOCITY_DP_PER_SEC * density
                    } else {
                        offsetXSpring.velocity = dir * CAPSULE_JIGGLE_VELOCITY_DP_PER_SEC * density
                    }
                    ensureSpringLoopRunning()
                }

                if (!forceCameraCircleStageState.value) {
                    updateSpringTargets()
                }
            }
        }
    }

    private fun updateSpringTargets() {
        val host = activeHostContext ?: return
        val rawState = holdPillBeforeRingState.value ?: coordinator.uiState.value
        val state = when {
            forceCameraCircleStageState.value && rawState.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED ->
                rawState.copy(
                    visualState = CapsuleVisualState.STATE1_CUTOUT_ANCHOR,
                    content = CapsuleContent.Idle,
                    leftSatellite = null,
                )
            suppressSatelliteStageState.value && rawState.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED ->
                rawState.copy(leftSatellite = null)
            else -> rawState
        }
        val spec = computeTargetWindowSpec(host, state)
        minClampWPx = spec.minWidthPx
        minClampHPx = spec.minHeightPx

        widthSpring.target = spec.widthPx
        heightSpring.target = spec.heightPx
        offsetXSpring.target = spec.offsetXPx
        topYSpring.target = spec.topYPx
        cornerDpSpring.target = spec.cornerDp
        blurRadiusSpring.target = spec.blurRadiusPx

        ensureSpringLoopRunning()
    }

    private fun snapSpringsTo(spec: WindowSpec) {
        minClampWPx = spec.minWidthPx
        minClampHPx = spec.minHeightPx
        widthSpring.snapTo(spec.widthPx)
        heightSpring.snapTo(spec.heightPx)
        offsetXSpring.snapTo(spec.offsetXPx)
        topYSpring.snapTo(spec.topYPx)
        cornerDpSpring.snapTo(spec.cornerDp)
        blurRadiusSpring.snapTo(spec.blurRadiusPx)
        animatedCornerDpState.floatValue = spec.cornerDp
    }

    private fun ensureSpringLoopRunning() {
        if (isSpringLoopRunning) return
        isSpringLoopRunning = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(vsyncCallback)
    }

    private fun stopSpringLoop() {
        isSpringLoopRunning = false
        Choreographer.getInstance().removeFrameCallback(vsyncCallback)
    }

    private fun stepWindowSprings(frameTimeNanos: Long) {
        if (!isSpringLoopRunning) return
        val host = activeHostContext
        if (host == null || (activeDialog?.window == null && activeDirectView == null)) {
            isSpringLoopRunning = false
            return
        }

        val dtSec = if (lastFrameNanos == 0L) {
            0.016f
        } else {
            ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.002f, 0.032f)
        }
        lastFrameNanos = frameTimeNanos

        // Sub-step twice per frame with matched geometric spring constants so camera cutout stays 1:1 anchored
        val halfDt = dtSec * 0.5f
        val isJiggling = SystemClock.uptimeMillis() < jiggleUntilMs
        val xStiffness = if (isJiggling) CAPSULE_JIGGLE_STIFFNESS else activeMotionStiffness
        val xDamping = if (isJiggling) CAPSULE_JIGGLE_DAMPING else activeMotionDamping
        var active = false
        repeat(2) {
            val wMoving = widthSpring.step(halfDt, stiffness = activeMotionStiffness, dampingRatio = activeMotionDamping)
            val hMoving = heightSpring.step(halfDt, stiffness = activeMotionStiffness, dampingRatio = activeMotionDamping)
            val xMoving = offsetXSpring.step(halfDt, stiffness = xStiffness, dampingRatio = xDamping)
            val yMoving = topYSpring.step(halfDt, stiffness = activeMotionStiffness, dampingRatio = activeMotionDamping)
            val cMoving = cornerDpSpring.step(halfDt, stiffness = activeMotionStiffness, dampingRatio = activeMotionDamping)
            val bMoving = blurRadiusSpring.step(halfDt, stiffness = CAPSULE_BLUR_SPRING_STIFFNESS, dampingRatio = CAPSULE_BLUR_SPRING_DAMPING)
            active = wMoving || hMoving || xMoving || yMoving || cMoving || bMoving
        }

        applySpringsToActiveHost(host)

        val session = activeScrubSession
        if (session != null && !session.isFingerDown) {
            val density = host.resources.displayMetrics.density.coerceAtLeast(1f)
            val coastFraction = if (session.isLandscape) {
                ((widthSpring.value - session.compactBaseSpec.widthPx) / session.travelPx).coerceIn(-0.04f, 1.14f)
            } else {
                ((heightSpring.value - session.compactBaseSpec.heightPx) / session.travelPx).coerceIn(-0.04f, 1.14f)
            }
            val t = coastFraction.coerceIn(0f, 1f)
            val satThreshold = 0.14f
            val satLeadT = if (!session.isCollapsing && session.compactUiState.leftSatellite != null) {
                ((satThreshold - t) / satThreshold).coerceIn(0f, 1f)
            } else {
                0f
            }
            val liveWidthDp = (widthSpring.value.coerceAtLeast(minClampWPx) / density).coerceAtLeast(1f)
            val liveHeightDp = (heightSpring.value.coerceAtLeast(minClampHPx) / density).coerceAtLeast(1f)
            scrubPresentationState.value = scrubPresentationState.value?.copy(
                fraction = coastFraction,
                currentWidthDp = liveWidthDp,
                currentHeightDp = liveHeightDp,
                satelliteFraction = satLeadT,
            )
        }

        if (active) {
            Choreographer.getInstance().postFrameCallback(vsyncCallback)
        } else {
            isSpringLoopRunning = false
            val scrubFinished = activeScrubSession?.isFingerDown == false
            if (scrubFinished) {
                clearScrubState()
            }
        }
    }

    private fun startVerticalScrub(): Pair<Float, Float> {
        val host = activeHostContext ?: return 420f to 0f
        val win = activeDialog?.window
        collapseStageJob?.cancel()
        collapseStageJob = null
        holdPillBeforeRingState.value = null
        forceCameraCircleStageState.value = false
        suppressSatelliteStageState.value = false
        stopSpringLoop()
        isHoldingCapsuleState.value = false

        val current = coordinator.uiState.value
        val isFromExpanded = current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED
        val compactState: CapsuleUiState
        val expandedState: CapsuleUiState

        if (isFromExpanded) {
            expandedState = current
            val (collapseVis, collapseContent) = coordinator.resolveCollapseTarget()
            compactState = current.copy(visualState = collapseVis, content = collapseContent)
        } else {
            compactState = if (current.content is CapsuleContent.BatteryPeek || current.content is CapsuleContent.Charging) {
                val (collapseVis, collapseContent) = coordinator.resolveCollapseTarget()
                current.copy(visualState = collapseVis, content = collapseContent)
            } else {
                current
            }
            expandedState = current.copy(
                visualState = CapsuleVisualState.STATE3_FULL_EXPANDED,
                content = coordinator.resolveExpandTargetContent(),
            )
        }

        val compactSpec = computeTargetWindowSpec(host, compactState)
        val compactBaseSpec = computeTargetWindowSpec(host, compactState.copy(leftSatellite = null))
        val expandedSpec = computeTargetWindowSpec(host, expandedState)
        val density = host.resources.displayMetrics.density.coerceAtLeast(1f)
        val isLandscape = current.isLandscape
        val travelPx = if (isLandscape) {
            (expandedSpec.widthPx - compactBaseSpec.widthPx).coerceAtLeast(160f)
        } else {
            (expandedSpec.heightPx - compactBaseSpec.heightPx).coerceAtLeast(160f)
        }
        val initialFraction = if (isLandscape) {
            ((widthSpring.value - compactBaseSpec.widthPx) / travelPx).coerceIn(-0.04f, 1.14f)
        } else {
            ((heightSpring.value - compactBaseSpec.heightPx) / travelPx).coerceIn(-0.04f, 1.14f)
        }

        val session = ScrubSession(
            compactUiState = compactState,
            compactSpec = compactSpec,
            compactBaseSpec = compactBaseSpec,
            expandedUiState = expandedState,
            expandedSpec = expandedSpec,
            expandedWidthDp = expandedSpec.widthPx / density,
            expandedHeightDp = expandedSpec.heightPx / density,
            travelPx = travelPx,
            isLandscape = isLandscape,
            isFingerDown = true,
            isCollapsing = isFromExpanded,
            expectedCoastVisualState = expandedState.visualState,
        )
        activeScrubSession = session
        minClampWPx = compactSpec.minWidthPx
        minClampHPx = compactSpec.minHeightPx

        applyScrubFrame(session, initialFraction, host)
        return travelPx to initialFraction
    }

    private fun updateVerticalScrub(fraction: Float) {
        val session = activeScrubSession ?: return
        val host = activeHostContext ?: return
        applyScrubFrame(session, fraction, host)
    }

    private fun endVerticalScrub(
        commitExpanded: Boolean,
        velocityYPxPerSec: Float,
        isFastDirectSwipe: Boolean,
    ) {
        val session = activeScrubSession ?: return
        session.isFingerDown = false
        session.expectedCoastVisualState = if (commitExpanded) {
            CapsuleVisualState.STATE3_FULL_EXPANDED
        } else {
            session.compactUiState.visualState
        }

        if (isFastDirectSwipe) {
            // Release scrub crossfade immediately on fast flick so SharedTransitionLayout album morph runs
            activeScrubSession = null
            scrubPresentationState.value = null
        }

        if (commitExpanded) {
            if (coordinator.uiState.value.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED) {
                coordinator.onEvent(CapsuleEvent.ExpandToFull)
            } else {
                coordinator.onEvent(CapsuleEvent.UserInteractedInCard)
            }
            audioVisualizerRepository.notifyMediaTransportHint()
        } else {
            skipNextCollapseStaging = true
            if (coordinator.uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
                coordinator.onEvent(CapsuleEvent.CollapseCapsule)
            } else {
                coordinator.onEvent(CapsuleEvent.HoldPeekReleased)
            }
        }

        val hideSatUntilSettled = !commitExpanded && session.isCollapsing && session.compactUiState.leftSatellite != null
        val targetSpec = when {
            commitExpanded -> session.expandedSpec
            hideSatUntilSettled -> session.compactBaseSpec
            else -> session.compactSpec
        }
        if (hideSatUntilSettled) {
            suppressSatelliteStageState.value = true
        }
        if (commitExpanded) {
            activeMotionStiffness = CAPSULE_EXPAND_STIFFNESS
            activeMotionDamping = CAPSULE_EXPAND_DAMPING
        } else {
            activeMotionStiffness = CAPSULE_COLLAPSE_STIFFNESS
            activeMotionDamping = CAPSULE_COLLAPSE_DAMPING
        }
        minClampWPx = targetSpec.minWidthPx
        minClampHPx = targetSpec.minHeightPx

        widthSpring.target = targetSpec.widthPx
        heightSpring.target = targetSpec.heightPx
        offsetXSpring.target = targetSpec.offsetXPx
        topYSpring.target = targetSpec.topYPx
        cornerDpSpring.target = targetSpec.cornerDp
        blurRadiusSpring.target = targetSpec.blurRadiusPx

        val coastVel = velocityYPxPerSec.coerceIn(
            -CAPSULE_SCRUB_MAX_COAST_VELOCITY_PX,
            CAPSULE_SCRUB_MAX_COAST_VELOCITY_PX,
        )
        if (session.isLandscape) {
            widthSpring.velocity = coastVel
        } else {
            heightSpring.velocity = coastVel
        }
        ensureSpringLoopRunning()
    }

    private fun applyScrubFrame(
        session: ScrubSession,
        fraction: Float,
        host: Context,
    ) {
        val t = fraction.coerceIn(0f, 1f)
        val overFraction = (fraction - 1f).coerceAtLeast(0f)
        val hasMergingSatellite = !session.isCollapsing && session.compactUiState.leftSatellite != null
        val satThreshold = 0.14f
        val satLeadT = if (hasMergingSatellite) {
            ((satThreshold - t) / satThreshold).coerceIn(0f, 1f)
        } else {
            0f
        }
        // Merge the separated circle quickly BEFORE beginning card expansion during slow drag
        val expandT = if (hasMergingSatellite) {
            ((t - 0.11f) / 0.89f).coerceIn(0f, 1f)
        } else {
            t
        }
        val blurT = ((expandT - 0.08f) / 0.65f).coerceIn(0f, 1f)
        val density = host.resources.displayMetrics.density.coerceAtLeast(1f)

        val extraLeadW = session.compactSpec.widthPx - session.compactBaseSpec.widthPx
        val extraLeadH = session.compactSpec.heightPx - session.compactBaseSpec.heightPx
        val extraLeadX = session.compactSpec.offsetXPx - session.compactBaseSpec.offsetXPx
        val extraLeadY = session.compactSpec.topYPx - session.compactBaseSpec.topYPx
        val mainW = lerpCapsuleFloat(session.compactBaseSpec.widthPx, session.expandedSpec.widthPx, expandT) +
            if (session.isLandscape) overFraction * 110f else overFraction * 24f
        val mainH = lerpCapsuleFloat(session.compactBaseSpec.heightPx, session.expandedSpec.heightPx, expandT) +
            if (session.isLandscape) overFraction * 24f else overFraction * 140f
        val baseW = mainW + satLeadT * extraLeadW
        val baseH = mainH + satLeadT * extraLeadH
        val targetX = lerpCapsuleFloat(session.compactBaseSpec.offsetXPx, session.expandedSpec.offsetXPx, expandT) +
            satLeadT * extraLeadX
        val targetY = lerpCapsuleFloat(session.compactBaseSpec.topYPx, session.expandedSpec.topYPx, expandT) +
            satLeadT * extraLeadY
        val circleCornerNowDp = (min(mainW, mainH) / density) * 0.5f
        val compactCornerTarget = if (session.compactUiState.visualState == CapsuleVisualState.STATE1_CUTOUT_ANCHOR) {
            circleCornerNowDp
        } else {
            session.compactBaseSpec.cornerDp
        }
        val cornerDp = lerpCapsuleFloat(compactCornerTarget, session.expandedSpec.cornerDp, expandT)
        val blurPx = lerpCapsuleFloat(session.compactBaseSpec.blurRadiusPx, session.expandedSpec.blurRadiusPx, blurT)

        widthSpring.snapTo(baseW.coerceAtLeast(minClampWPx))
        heightSpring.snapTo(baseH.coerceAtLeast(minClampHPx))
        offsetXSpring.snapTo(targetX)
        topYSpring.snapTo(targetY)
        cornerDpSpring.snapTo(cornerDp)
        blurRadiusSpring.snapTo(blurPx)

        applySpringsToActiveHost(host)

        scrubPresentationState.value = CapsuleScrubPresentation(
            fraction = fraction,
            compactVisualState = session.compactUiState.visualState,
            compactContent = session.compactUiState.content,
            expandedContent = session.expandedUiState.content,
            expandedWidthDp = session.expandedWidthDp,
            expandedHeightDp = session.expandedHeightDp,
            currentWidthDp = (widthSpring.value.coerceAtLeast(minClampWPx) / density).coerceAtLeast(1f),
            currentHeightDp = (heightSpring.value.coerceAtLeast(minClampHPx) / density).coerceAtLeast(1f),
            isCollapsing = session.isCollapsing,
            satelliteFraction = satLeadT,
            fromSatellite = session.expandedUiState.isExpandedFromSatellite,
        )
    }

    private fun clearScrubState() {
        val wasCollapsingWithSat = activeScrubSession?.let {
            it.isCollapsing && it.expectedCoastVisualState != CapsuleVisualState.STATE3_FULL_EXPANDED &&
                it.compactUiState.leftSatellite != null
        } == true
        activeScrubSession = null
        scrubPresentationState.value = null
        if (wasCollapsingWithSat && suppressSatelliteStageState.value) {
            collapseStageJob?.cancel()
            collapseStageJob = scope.launch {
                delay(150L.milliseconds)
                val finalState = coordinator.uiState.value
                if (finalState.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED &&
                    finalState.visualState != CapsuleVisualState.HIDDEN_SYSTEM &&
                    !finalState.isQsRingOnlyActive
                ) {
                    suppressSatelliteStageState.value = false
                    updateSpringTargets()
                }
            }
        }
    }

    private data class ScrubSession(
        val compactUiState: CapsuleUiState,
        val compactSpec: WindowSpec,
        val compactBaseSpec: WindowSpec,
        val expandedUiState: CapsuleUiState,
        val expandedSpec: WindowSpec,
        val expandedWidthDp: Float,
        val expandedHeightDp: Float,
        val travelPx: Float,
        val isLandscape: Boolean,
        var isFingerDown: Boolean,
        val isCollapsing: Boolean,
        var expectedCoastVisualState: CapsuleVisualState,
    )

    private fun setOverlayNotTouchableForQs(notTouchable: Boolean) {
        activeDialog?.window?.let { window ->
            val currentFlags = window.attributes.flags
            val isCurrentlyNotTouchable = (currentFlags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0
            if (isCurrentlyNotTouchable != notTouchable) {
                if (notTouchable) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                }
            }
        }
        val directView = activeDirectView
        val directLp = activeDirectParams
        val hostWm = activeHostWindowManager
        if (directView != null && directLp != null && hostWm != null) {
            val isCurrentlyNotTouchable = (directLp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0
            if (isCurrentlyNotTouchable != notTouchable) {
                directLp.flags = if (notTouchable) {
                    directLp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else {
                    directLp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                }
                runCatching { hostWm.updateViewLayout(directView, directLp) }
            }
        }
    }

    private fun setOverlayKeyboardFocus(focused: Boolean) {
        isReplyInputFocused = focused
        coordinator.onEvent(CapsuleEvent.ReplyFocusChanged(focused))
        activeDialog?.window?.let { win ->
            if (focused) {
                win.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
            } else {
                win.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            }
            return
        }
        val directView = activeDirectView
        val directLp = activeDirectParams
        val hostWm = activeHostWindowManager
        if (directView != null && directLp != null && hostWm != null) {
            directLp.flags = if (focused) {
                directLp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            } else {
                directLp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            }
            if (focused) {
                directLp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            }
            runCatching { hostWm.updateViewLayout(directView, directLp) }
        }
    }

    private fun applySpringsToActiveHost(context: Context) {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val clampedW = widthSpring.value.coerceAtLeast(minClampWPx).roundToInt().coerceAtLeast(1)
        val clampedH = heightSpring.value.coerceAtLeast(minClampHPx).roundToInt().coerceAtLeast(1)
        val targetX = (offsetXSpring.value + notifSwipeOffsetXPx).roundToInt()
        val targetY = topYSpring.value.roundToInt()
        val cornerDp = cornerDpSpring.value.coerceAtLeast(8f)
        val cornerPx = cornerDp * density
        val blurScale = (1f - notifSwipePullFraction * 4.5f).coerceIn(0f, 1f)
        val blurPx = if (_isBlurEnabled.value) {
            (blurRadiusSpring.value * blurScale).roundToInt().coerceIn(0, 80)
        } else {
            0
        }

        animatedCornerDpState.floatValue = cornerDp
        cardBlurDrawable?.setCornerRadiusPx(cornerPx)

        activeDialog?.window?.let { window ->
            if (!OemCompatibilityHelper.isChineseOem) {
                runCatching { window.setBackgroundBlurRadius(blurPx) }
            }
            val current = window.attributes
            if (current.width != clampedW || current.height != clampedH ||
                current.x != targetX || current.y != targetY
            ) {
                reusableWindowParams.copyFrom(current)
                reusableWindowParams.x = targetX
                reusableWindowParams.y = targetY
                reusableWindowParams.width = clampedW
                reusableWindowParams.height = clampedH
                runCatching { window.attributes = reusableWindowParams }
            }
            return
        }

        val directView = activeDirectView
        val directLp = activeDirectParams
        val hostWm = activeHostWindowManager
        if (directView != null && directLp != null && hostWm != null) {
            if (directLp.width != clampedW || directLp.height != clampedH ||
                directLp.x != targetX || directLp.y != targetY
            ) {
                directLp.x = targetX
                directLp.y = targetY
                directLp.width = clampedW
                directLp.height = clampedH
                runCatching { hostWm.updateViewLayout(directView, directLp) }
            }
        }
    }

    private data class WindowSpec(
        val widthPx: Float,
        val heightPx: Float,
        val minWidthPx: Float,
        val minHeightPx: Float,
        val offsetXPx: Float,
        val topYPx: Float,
        val cornerDp: Float,
        val blurRadiusPx: Float,
    )

    private fun computeTargetWindowSpec(context: Context, state: CapsuleUiState): WindowSpec {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val dpSpec = computeCapsuleLayoutDpSpec(state = state, isHoldingCapsule = isHoldingCapsuleState.value)
        val blurPx = if (state.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED && _isBlurEnabled.value) {
            64f
        } else {
            0f
        }
        return WindowSpec(
            widthPx = dpSpec.widthDp * density,
            heightPx = dpSpec.heightDp * density,
            minWidthPx = dpSpec.minWidthDp * density,
            minHeightPx = dpSpec.minHeightDp * density,
            offsetXPx = dpSpec.offsetXDp * density,
            topYPx = dpSpec.topYDp * density,
            cornerDp = dpSpec.cornerDp,
            blurRadiusPx = blurPx,
        )
    }

    private fun measureDeviceCutout(context: Context) {
        coordinator.updateCutoutGeometry(CutoutGeometryResolver.detectLiveOverlayGeometry(context))
    }

    private fun dispatchEnvironmentVisibility(config: Configuration = appContext.resources.configuration) {
        val defaultDisplay = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
        val rotation = defaultDisplay?.rotation ?: Surface.ROTATION_0
        val isRotatedLandscape = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
        val isConfigLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

        val displayState = defaultDisplay?.state ?: Display.STATE_OFF
        val isInteractive = powerManager.isInteractive
        val isDisplayActive = displayState == Display.STATE_ON || displayState == Display.STATE_ON_SUSPEND
        val isScreenOffOrAod = !isInteractive || !isDisplayActive || _isUserPaused.value

        coordinator.onEvent(CapsuleEvent.OrientationChanged(isConfigLandscape || isRotatedLandscape))
        coordinator.onEvent(CapsuleEvent.ScreenInactiveChanged(isScreenOffOrAod))
        coordinator.onEvent(CapsuleEvent.KeyguardLockedChanged(keyguardManager.isKeyguardLocked))
    }

    private class CapsuleBlurDrawable : Drawable() {
        private val inner = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 100f
            setColor(Color.TRANSPARENT)
        }

        fun setCornerRadiusPx(radiusPx: Float) {
            inner.cornerRadius = radiusPx
            invalidateSelf()
        }

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            inner.bounds = bounds
        }

        override fun draw(canvas: Canvas) = inner.draw(canvas)

        override fun setAlpha(alpha: Int) {
            inner.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            inner.colorFilter = colorFilter
        }


        @Deprecated("Deprecated in Java",
            ReplaceWith("PixelFormat.TRANSLUCENT", "android.graphics.PixelFormat")
        )
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        override fun getOutline(outline: Outline) {
            inner.getOutline(outline)
        }
    }

    private companion object {
        const val UPDATE_ACTION_CANCEL = 9001
        const val UPDATE_ACTION_INSTALL = 9002
        const val UPDATE_ACTION_DISMISS = 9003
    }
}
