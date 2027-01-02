package com.raf.capsuleos.domain.coordinator

import com.raf.capsuleos.domain.model.AppShortcutItem
import com.raf.capsuleos.domain.model.AppUpdateInfo
import com.raf.capsuleos.domain.model.CustomViewActionButton
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_APPS_PER_CATEGORY
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_CATEGORIES
import com.raf.capsuleos.domain.model.ResolvedAppShortcutCategory
import com.raf.capsuleos.domain.model.AudioStreamType
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.BrightnessInfo
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CapsuleEffect
import com.raf.capsuleos.domain.model.CapsuleEvent
import com.raf.capsuleos.domain.model.CapsuleGestureAction
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.CapsuleUiState
import com.raf.capsuleos.domain.model.CapsuleVisualState
import com.raf.capsuleos.domain.model.CutoutGeometry
import com.raf.capsuleos.domain.model.GestureActionBinding
import com.raf.capsuleos.domain.model.MarketHorizontalDisplayMode
import com.raf.capsuleos.domain.model.MarketKlinePoint
import com.raf.capsuleos.domain.model.MarketTickerSnapshot
import com.raf.capsuleos.domain.model.NotificationRuleMode
import com.raf.capsuleos.domain.model.SatelliteSource
import com.raf.capsuleos.domain.model.SleepTimerState
import com.raf.capsuleos.domain.model.StopwatchState
import com.raf.capsuleos.domain.model.SystemStatusKind
import com.raf.capsuleos.domain.model.WeatherSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Pure Kotlin state machine orchestrating the 3-state camera cutout capsule:
 * - **State 1 (1:1 Camera Ring)**: Resting 1:1 circle showing live battery progress arc
 *   (Theme primary on battery; percentage-tiered Red/Orange/Yellow/Green while charging).
 * - **State 2 (Horizontal Side Pill)**: View-stacked horizontal expansion supporting slide rotation
 *   across active items, 2-second minimum dwell lock, and automatic 10-second return to canonical
 *   priority order (Media -> Notification/LiveActivity -> Charging -> Torch).
 * - **State 3 (Big Container)**: Expanded card opened via hold or expandable pill tap,
 *   auto-collapsing per settings and resetting timer while interacted with.
 *
 * @property scope Coroutine scope tied to the accessibility overlay service lifecycle.
 * @property nowBriefProvider Supplies live system snapshot data when expanding Now Brief.
 * @property clockMillis Monotonic or test-injectable millisecond clock for deterministic timers.
 * @property wallClockMillis Wall-clock epoch millisecond supplier for UI countdown timestamps.
 */
class IslandStateCoordinator(
    private val scope: CoroutineScope,
    private val nowBriefProvider: () -> CapsuleContent.NowBrief = {
        CapsuleContent.NowBrief(
            batteryPercent = 85,
            isCharging = false,
            torch = CapsuleContent.Torch(isEnabled = false, strengthLevel = 1, maxStrengthLevel = 1),
            volume = CapsuleContent.Volume(activeStream = AudioStreamType.MEDIA, streams = emptyList()),
            nextAlarmLabel = null,
            liveActivity = null,
        )
    },
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val wallClockMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val _uiState = MutableStateFlow(CapsuleUiState())

    /** Reactive stream of the current capsule visual state and payload. */
    val uiState: StateFlow<CapsuleUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<CapsuleEffect>(extraBufferCapacity = 8)

    /** One-shot navigation effects emitted when tapping app-backed capsules or cards. */
    val effects: SharedFlow<CapsuleEffect> = _effects.asSharedFlow()

    private var activeMedia: CapsuleContent.Media? = null
    private var allMediaSessions: List<CapsuleContent.Media> = emptyList()
    private var selectedMediaSessionKey: String? = null
    private var activeLiveActivity: CapsuleContent.LiveActivity? = null
    private var activeUpdateLiveActivity: CapsuleContent.LiveActivity? = null
    private var availableAppUpdate: AppUpdateInfo? = null
    private var activeStopwatchLiveActivity: CapsuleContent.LiveActivity? = null
    private var activeTorch: CapsuleContent.Torch? = null
    private var activeHotspot: CapsuleContent.Hotspot? = null
    private val activeSystemStatuses = LinkedHashMap<SystemStatusKind, CapsuleContent.SystemStatus>()
    private var selectedSatelliteSource: SatelliteSource? = null
    private var satelliteSwipeSeq: Int = 0
    private var satelliteJiggleSeq: Int = 0
    private var activeCall: CapsuleContent.CallAlert? = null
    private var autoExpandedCallKey: String? = null
    private var activeBrightness: BrightnessInfo? = null
    private var activeWeather: WeatherSummary? = null
    private var activeNotificationCount: Int? = null
    private var marketSnapshots: Map<String, MarketTickerSnapshot> = emptyMap()
    private var marketConnected: Boolean = false
    private var marketRotatingIndex: Int = 0
    private var marketSelectedSymbol: String? = null
    private var marketKlinesBySymbol = LinkedHashMap<String, List<MarketKlinePoint>>()
    private var marketKlinesLoading: Boolean = false
    private var configuredAppShortcuts: List<AppShortcutItem> = emptyList()
    private var configuredShortcutCategories: List<ResolvedAppShortcutCategory> = emptyList()
    private var configuredCustomView: CapsuleContent.CustomView? = null
    private var latestVolumeSnapshot: CapsuleContent.Volume? = null
    private var batteryPercent: Int = 85
    private var isCharging: Boolean = false
    private var isLandscape: Boolean = false
    private var isScreenInactive: Boolean = false
    private var isKeyguardLocked: Boolean = false
    private var isQsOpen: Boolean = false
    private var isFullscreen: Boolean = false

    private data class StackEntry(
        val stackId: String,
        val content: CapsuleContent,
        val isTransient: Boolean,
        val expiresAtMs: Long,
        val priority: Int,
        val updatedAtMs: Long,
        val burstUntilMs: Long = 0L,
    )

    private val viewStack = mutableListOf<StackEntry>()
    private var currentStackId: String? = null
    private var currentStackShownAtMs: Long = 0L
    private var manualSwipeSeq: Int = 0
    private var swipeJiggleSeq: Int = 0

    private var manualOverrideStackId: String? = null
    private var manualOverrideExpiresAtMs: Long = 0L

    private var stackScheduleJob: Job? = null
    private var manualOverrideJob: Job? = null
    private var state3AutoCollapseJob: Job? = null
    private var neuralPulseJob: Job? = null
    private var collapseWaveJob: Job? = null
    private var ringGlowJob: Job? = null
    private var satelliteGlowJob: Job? = null
    private var notifSummaryPeriodicJob: Job? = null
    private var marketRotateJob: Job? = null
    private var marketPeriodicRollJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var isHoldFromRingActive: Boolean = false
    private var hasInteractedInCurrentState3: Boolean = false
    private var hasInteractedNotificationInCard: Boolean = false
    private var isReplyingInCard: Boolean = false
    private var isMediaLyricsActive: Boolean = false

    /** Updates measured device camera cutout and screen geometry when changed. */
    fun updateCutoutGeometry(cutout: CutoutGeometry) {
        if (_uiState.value.cutout != cutout) {
            _uiState.update { current -> current.copy(cutout = cutout) }
        }
    }

    /** Updates user preferences for cutout alignment, satellite behavior, and auto-collapse timing when changed. */
    fun updatePreferences(preferences: CapsulePreferences) {
        val prev = _uiState.value.preferences
        if (prev != preferences) {
            val wasHidden = isHiddenByEnvironment
            val wasRestricted = isRestrictedToRingByQs
            _uiState.update { current -> current.copy(preferences = preferences) }
            val routingChanged = prev.enableLeftSatelliteBubble != preferences.enableLeftSatelliteBubble ||
                prev.showTorchInSatellite != preferences.showTorchInSatellite ||
                prev.showHotspotInSatellite != preferences.showHotspotInSatellite ||
                prev.showLiveActivityInSatellite != preferences.showLiveActivityInSatellite ||
                prev.showAirplaneInSatellite != preferences.showAirplaneInSatellite ||
                prev.showDndInSatellite != preferences.showDndInSatellite ||
                prev.showBatterySaverInSatellite != preferences.showBatterySaverInSatellite ||
                prev.showVpnInSatellite != preferences.showVpnInSatellite ||
                prev.showRingerMutedInSatellite != preferences.showRingerMutedInSatellite ||
                prev.showDataSaverInSatellite != preferences.showDataSaverInSatellite ||
                prev.showUpdateInSatellite != preferences.showUpdateInSatellite ||
                prev.enableBluetoothAlerts != preferences.enableBluetoothAlerts
            if (routingChanged) {
                reconcileSatelliteAndMainStack(preferences)
            }
            if (prev.mutedNotificationPackages != preferences.mutedNotificationPackages ||
                prev.notificationAppRules != preferences.notificationAppRules
            ) {
                pruneMutedNotifications(preferences)
            }
            if (prev.enableLiveMarketTicker != preferences.enableLiveMarketTicker ||
                prev.selectedMarketSymbols != preferences.selectedMarketSymbols ||
                prev.marketHorizontalDisplayMode != preferences.marketHorizontalDisplayMode
            ) {
                reconcileMarketTickerStack(preferences)
            }
            if (wasHidden != isHiddenByEnvironment) {
                syncHiddenOrActive()
            } else if (wasRestricted != isRestrictedToRingByQs) {
                syncQuickSettingsVisibility()
            } else if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                (prev.autoCollapseDelayMs != preferences.autoCollapseDelayMs ||
                    prev.mediaFollowGlobalAutoCollapse != preferences.mediaFollowGlobalAutoCollapse ||
                    prev.mediaAutoCollapseDelayMs != preferences.mediaAutoCollapseDelayMs)
            ) {
                scheduleState3AutoCollapse()
            }
        }
    }

    /** Processes a system, media, notification, or user gesture event. */
    fun onEvent(event: CapsuleEvent) {
        when (event) {
            is CapsuleEvent.OrientationChanged -> {
                if (isLandscape != event.isLandscape) {
                    val wasHidden = isHiddenByEnvironment
                    isLandscape = event.isLandscape
                    _uiState.update { current -> current.copy(isLandscape = isLandscape) }
                    if (wasHidden != isHiddenByEnvironment) {
                        syncHiddenOrActive()
                    }
                }
            }
            is CapsuleEvent.ScreenInactiveChanged -> {
                val nextInactive = event.isScreenInactive
                if (isScreenInactive != nextInactive) {
                    isScreenInactive = nextInactive
                    syncHiddenOrActive()
                }
            }
            is CapsuleEvent.KeyguardLockedChanged -> {
                if (isKeyguardLocked != event.isLocked) {
                    isKeyguardLocked = event.isLocked
                    _uiState.update { current -> current.copy(isKeyguardLocked = isKeyguardLocked) }
                    if (!event.isLocked && !_uiState.value.preferences.showOnLockScreen) {
                        viewStack.removeAll { it.stackId == STACK_UNLOCK }
                    }
                    syncQuickSettingsVisibility()
                }
            }
            is CapsuleEvent.QuickSettingsChanged -> {
                if (isQsOpen != event.isQsOpen) {
                    isQsOpen = event.isQsOpen
                    _uiState.update { current -> current.copy(isQsOpen = isQsOpen) }
                    syncQuickSettingsVisibility()
                }
            }
            is CapsuleEvent.FullscreenChanged -> {
                if (isFullscreen != event.isFullscreen) {
                    isFullscreen = event.isFullscreen
                    _uiState.update { current -> current.copy(isFullscreen = isFullscreen) }
                    syncFullscreenMode()
                }
            }
            is CapsuleEvent.BatteryUpdated -> handleBatteryUpdated(event.percent, event.isCharging)
            is CapsuleEvent.LiveActivityUpdated -> handleLiveActivityUpdated(event.liveActivity)
            is CapsuleEvent.MediaUpdated -> handleMediaUpdated(event.media)
            is CapsuleEvent.MediaSessionsUpdated -> handleMediaSessionsUpdated(event.sessions)
            is CapsuleEvent.SelectMediaSession -> handleSelectMediaSession(event.index)
            is CapsuleEvent.BluetoothDeviceUpdated -> handleBluetoothDeviceUpdated(event.device)
            is CapsuleEvent.HotspotUpdated -> handleHotspotUpdated(event.hotspot)
            is CapsuleEvent.SystemStatusUpdated -> handleSystemStatusUpdated(event.status)
            is CapsuleEvent.CallUpdated -> handleCallUpdated(event.call)
            CapsuleEvent.ExpandLeftSatellite -> handleExpandLeftSatellite()
            is CapsuleEvent.CycleLeftSatellite -> handleCycleLeftSatellite(event.direction)
            is CapsuleEvent.NotificationPosted -> handleNotificationPosted(event.notification)
            is CapsuleEvent.NotificationRemoved -> handleNotificationRemoved(event.key)
            is CapsuleEvent.SelectNotification -> handleSelectNotification(event.index)
            is CapsuleEvent.TorchUpdated -> handleTorchUpdated(event.torch)
            is CapsuleEvent.VolumeChanged -> handleVolumeChanged(event.volume)
            is CapsuleEvent.AlarmUpdated -> enqueueTransient(
                stackId = STACK_ALARM,
                content = event.alarm,
                priority = PRIORITY_ALARM,
                durationMs = effectiveAutoCollapseMs(),
            )
            is CapsuleEvent.DeviceUnlocked -> {
                if (_uiState.value.preferences.showOnLockScreen) {
                    enqueueTransient(
                        stackId = STACK_UNLOCK,
                        content = event.unlock,
                        priority = PRIORITY_UNLOCK,
                        durationMs = NON_ACTION_HORIZONTAL_DISMISS_MS,
                        minDurationMs = NON_ACTION_HORIZONTAL_DISMISS_MS,
                    )
                }
            }
            CapsuleEvent.HoldPeekStarted -> handleHoldPeekStarted()
            CapsuleEvent.HoldPeekReleased -> handleHoldPeekReleased()
            CapsuleEvent.DoubleTapCapsule -> handleDoubleTapGesture()
            CapsuleEvent.LongHoldCapsule -> handleLongHoldGesture()
            CapsuleEvent.ExpandToFull -> handleExpandToFull()
            CapsuleEvent.ExpandNowBrief -> handleExpandNowBrief()
            CapsuleEvent.ExpandAppShortcuts -> handleExpandAppShortcuts()
            CapsuleEvent.OpenAppShortcutsSettings -> handleOpenAppShortcutsSettings()
            CapsuleEvent.ExpandVolumeMixer -> handleExpandVolumeMixer()
            CapsuleEvent.UserInteractedInCard -> handleCardInteraction()
            is CapsuleEvent.ReplyFocusChanged -> handleReplyFocusChanged(event.isReplying)
            is CapsuleEvent.MediaLyricsExpandedChanged -> handleMediaLyricsExpandedChanged(event.isLyricsVisible)
            is CapsuleEvent.CycleContent -> handleCycleContent(event.direction)
            CapsuleEvent.TapCapsule -> handleTapInteraction()
            CapsuleEvent.CollapseCapsule -> collapseToBaseState()
            is CapsuleEvent.BrightnessChanged -> handleBrightnessChanged(event.brightness)
            is CapsuleEvent.WeatherUpdated -> handleWeatherUpdated(event.weather)
            is CapsuleEvent.ActiveNotificationCountUpdated -> handleActiveNotificationCountUpdated(event.count)
            is CapsuleEvent.MarketTickersUpdated -> handleMarketTickersUpdated(event.snapshots, event.isConnected)
            is CapsuleEvent.MarketKlinesUpdated -> handleMarketKlinesUpdated(event.symbol, event.klines, event.isLoading)
            is CapsuleEvent.SelectMarketSymbol -> handleSelectMarketSymbol(event.symbol)
            is CapsuleEvent.AppShortcutsUpdated -> handleAppShortcutsUpdated(event.apps, event.categories)
            is CapsuleEvent.CustomViewUpdated -> handleCustomViewUpdated(event.customView)
            CapsuleEvent.ExpandCustomView -> handleExpandCustomView()
            is CapsuleEvent.ExecuteCustomViewAction -> handleExecuteCustomViewAction(event.action)
            is CapsuleEvent.AppUpdateLiveActivityUpdated -> handleAppUpdateLiveActivityUpdated(event.liveActivity)
            is CapsuleEvent.AppUpdateAvailableUpdated -> handleAppUpdateAvailableUpdated(event.info)
            is CapsuleEvent.StartAppUpdateDownload -> handleStartAppUpdateDownload(event.info)
            CapsuleEvent.DismissAppUpdateAvailable -> handleDismissAppUpdateAvailable()
            is CapsuleEvent.StartSleepTimer -> handleStartSleepTimer(event.durationMinutes)
            CapsuleEvent.CancelSleepTimer -> handleCancelSleepTimer()
            CapsuleEvent.ToggleStopwatch -> handleToggleStopwatch()
            CapsuleEvent.ResetStopwatch -> handleResetStopwatch()
        }
    }

    private fun syncHiddenOrActive() {
        if (isHiddenByEnvironment) {
            isHoldFromRingActive = false
            clearManualOverride()
            viewStack.removeAll { it.stackId == STACK_CHARGING_PEEK || it.stackId == STACK_BATTERY_PEEK }
            cancelAllTimers()
            currentStackId = null
            manualOverrideStackId = null
            _uiState.update { current ->
                current.copy(
                    visualState = CapsuleVisualState.HIDDEN_SYSTEM,
                    leftSatellite = null,
                    isNeuralPulseActive = false,
                    isCollapseWaveActive = false,
                    isRingGlowActive = false,
                )
            }
        } else if (isRestrictedToRingByQs) {
            syncQuickSettingsVisibility()
        } else {
            refreshLeftSatellite()
            collapseToBaseState(dismissShownTransient = false)
        }
    }

    private fun syncQuickSettingsVisibility() {
        if (isHiddenByEnvironment) return
        if (isRestrictedToRingByQs) {
            isHoldFromRingActive = false
            isReplyingInCard = false
            isMediaLyricsActive = false
            state3AutoCollapseJob?.cancel()
            state3AutoCollapseJob = null
            stackScheduleJob?.cancel()
            stackScheduleJob = null
            neuralPulseJob?.cancel()
            neuralPulseJob = null
            collapseWaveJob?.cancel()
            collapseWaveJob = null
            ringGlowJob?.cancel()
            ringGlowJob = null
            satelliteGlowJob?.cancel()
            satelliteGlowJob = null
            currentStackId = null
            _uiState.update { current ->
                current.copy(
                    visualState = CapsuleVisualState.STATE1_CUTOUT_ANCHOR,
                    content = CapsuleContent.Idle,
                    leftSatellite = null,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    isQsOpen = isQsOpen,
                    isKeyguardLocked = isKeyguardLocked,
                    isNeuralPulseActive = false,
                    isCollapseWaveActive = false,
                    isRingGlowActive = false,
                    isExpandedFromSatellite = false,
                    isSatelliteGlowActive = false,
                )
            }
        } else {
            refreshLeftSatellite()
            evaluateViewStack(allowPulse = false)
        }
    }

    private val isHiddenByEnvironment: Boolean
        get() = isScreenInactive || (isLandscape && !_uiState.value.preferences.enableLandscapeMode)

    private val isRestrictedToRingByQs: Boolean
        get() = (isQsOpen && _uiState.value.preferences.hideOnQsOpen) ||
            (isKeyguardLocked && !_uiState.value.preferences.showOnLockScreen)

    private fun isAllowedInFullscreen(content: CapsuleContent): Boolean =
        content is CapsuleContent.CallAlert || content is CapsuleContent.NotificationAlert

    private fun syncFullscreenMode() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        refreshLeftSatellite()
        if (isFullscreen) {
            isHoldFromRingActive = false
            clearManualOverride()
            viewStack.removeAll { it.stackId == STACK_CHARGING_PEEK || it.stackId == STACK_BATTERY_PEEK }
            collapseToBaseState(dismissShownTransient = false)
            _uiState.update { current ->
                current.copy(
                    isNeuralPulseActive = false,
                    isCollapseWaveActive = false,
                    isRingGlowActive = false,
                    isSatelliteGlowActive = false,
                )
            }
        } else {
            evaluateViewStack(allowPulse = false)
        }
    }

    private fun handleBatteryUpdated(percent: Int, charging: Boolean) {
        val wasCharging = isCharging
        batteryPercent = percent.coerceIn(0, 100)
        isCharging = charging

        _uiState.update { current ->
            val updatedContent = when (val c = current.content) {
                is CapsuleContent.Charging -> c.copy(batteryPercent = batteryPercent)
                is CapsuleContent.BatteryPeek -> c.copy(batteryPercent = batteryPercent)
                is CapsuleContent.NowBrief -> c.copy(
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                )
                else -> c
            }
            current.copy(
                batteryPercent = batteryPercent,
                isCharging = isCharging,
                content = updatedContent,
            )
        }

        upsertInPlaceIfPresent(STACK_CHARGING_PEEK) {
            CapsuleContent.Charging(batteryPercent = batteryPercent)
        }
        upsertInPlaceIfPresent(STACK_BATTERY_PEEK) {
            CapsuleContent.BatteryPeek(batteryPercent = batteryPercent)
        }

        if (isHiddenByEnvironment) return
        if (charging) {
            upsertPersistent(
                stackId = STACK_CHARGING_PEEK,
                content = CapsuleContent.Charging(batteryPercent = batteryPercent),
                priority = PRIORITY_CHARGING,
                burstDurationMs = null,
                refreshTimestamp = !wasCharging,
            )
        } else if (wasCharging) {
            if (manualOverrideStackId == STACK_CHARGING_PEEK) {
                clearManualOverride()
            }
            removeStackItem(STACK_CHARGING_PEEK, allowImmediateReplace = true)
        }
    }

    private fun handleLiveActivityUpdated(liveActivity: CapsuleContent.LiveActivity?) {
        activeLiveActivity = liveActivity
        reconcileEffectiveLiveActivity()
    }

    private fun handleAppUpdateLiveActivityUpdated(liveActivity: CapsuleContent.LiveActivity?) {
        activeUpdateLiveActivity = liveActivity
        if (liveActivity != null && availableAppUpdate != null) {
            availableAppUpdate = null
            refreshLeftSatellite()
        }
        reconcileEffectiveLiveActivity()
    }

    private fun handleAppUpdateAvailableUpdated(info: AppUpdateInfo?) {
        availableAppUpdate = info
        val current = _uiState.value
        if (current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            current.content is CapsuleContent.AppUpdateAvailable
        ) {
            if (info != null) {
                _uiState.update { it.copy(content = CapsuleContent.AppUpdateAvailable(info)) }
            } else {
                collapseToBaseState(dismissShownTransient = false)
            }
        }
        refreshLeftSatellite()
    }

    private fun handleStartAppUpdateDownload(info: AppUpdateInfo) {
        availableAppUpdate = null
        _effects.tryEmit(CapsuleEffect.StartAppUpdateDownload(info))
        val current = _uiState.value
        if (current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            current.content is CapsuleContent.AppUpdateAvailable
        ) {
            collapseToBaseState(dismissShownTransient = false)
        }
        refreshLeftSatellite()
    }

    private fun handleDismissAppUpdateAvailable() {
        availableAppUpdate = null
        _effects.tryEmit(CapsuleEffect.DismissAppUpdateAvailable)
        val current = _uiState.value
        if (current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            current.content is CapsuleContent.AppUpdateAvailable
        ) {
            collapseToBaseState(dismissShownTransient = false)
        }
        refreshLeftSatellite()
    }

    private fun effectiveLiveActivity(): CapsuleContent.LiveActivity? =
        activeUpdateLiveActivity ?: activeLiveActivity ?: activeStopwatchLiveActivity

    private fun reconcileEffectiveLiveActivity() {
        val effective = effectiveLiveActivity()
        val currentState = _uiState.value
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            val content = currentState.content
            if (content is CapsuleContent.NowBrief) {
                _uiState.update { it.copy(content = content.copy(liveActivity = effective)) }
            } else if (content is CapsuleContent.LiveActivity) {
                val updateLive = activeUpdateLiveActivity
                val stopwatchLive = activeStopwatchLiveActivity
                if (content.key == STACK_UPDATE_LIVE_KEY && updateLive != null) {
                    _uiState.update { it.copy(content = updateLive) }
                } else if (content.key == STACK_UPDATE_LIVE_KEY && updateLive == null) {
                    collapseToBaseState(dismissShownTransient = false)
                } else if (content.key == STACK_STOPWATCH_LIVE_KEY && stopwatchLive != null) {
                    _uiState.update { it.copy(content = stopwatchLive) }
                }
            }
        }

        val prefs = currentState.preferences
        val routeToSatellite = prefs.enableLeftSatelliteBubble && prefs.showLiveActivityInSatellite
        val keepUpdateInMainStack = effective?.key == STACK_UPDATE_LIVE_KEY
        if (effective != null && (!routeToSatellite || keepUpdateInMainStack)) {
            removeMatchingStackItems(allowImmediateReplace = false) {
                it.stackId.startsWith("live:") && it.stackId != "live:${effective.key}"
            }
            upsertPersistent(
                stackId = "live:${effective.key}",
                content = effective,
                priority = if (keepUpdateInMainStack) PRIORITY_LIVE_ACTIVITY + 5 else PRIORITY_LIVE_ACTIVITY,
                refreshTimestamp = false,
            )
        } else {
            removeMatchingStackItems(allowImmediateReplace = false) { it.stackId.startsWith("live:") }
        }
        refreshLeftSatellite()
    }

    private fun handleNotificationPosted(notification: CapsuleContent.NotificationAlert) {
        val prefs = _uiState.value.preferences
        val rule = prefs.effectiveNotificationRule(notification.packageName)
        if (rule == NotificationRuleMode.MUTED) {
            return
        }
        val stackId = "notif:${notification.key}"
        val existing = viewStack.firstOrNull { it.stackId == stackId }
        val existingAlert = existing?.content as? CapsuleContent.NotificationAlert
        if (existingAlert != null &&
            existingAlert.title == notification.title &&
            existingAlert.text == notification.text &&
            existingAlert.attachmentImageBytes.contentEquals(notification.attachmentImageBytes)
        ) {
            return
        }

        val now = clockMillis()
        val hasOtherActiveState = viewStack.any { it.stackId != stackId }
        val configuredHorizontalMs = effectiveAutoCollapseMs().coerceAtMost(MAX_NOTIFICATION_AUTO_DISMISS_MS)
        val durationMs = if (!hasOtherActiveState) {
            max(MIN_NOTIFICATION_STANDALONE_DWELL_MS, configuredHorizontalMs)
        } else {
            configuredHorizontalMs
        }
        val entry = StackEntry(
            stackId = stackId,
            content = notification,
            isTransient = true,
            expiresAtMs = now + durationMs,
            priority = PRIORITY_NOTIFICATION,
            updatedAtMs = now,
            burstUntilMs = now + durationMs,
        )
        val existingIdx = viewStack.indexOfFirst { it.stackId == stackId }
        if (existingIdx >= 0) {
            viewStack[existingIdx] = entry
        } else {
            viewStack.add(entry)
        }
        viewStack.indices.forEach { idx ->
            if (viewStack[idx].stackId == STACK_MEDIA && viewStack[idx].burstUntilMs > 0L) {
                viewStack[idx] = viewStack[idx].copy(burstUntilMs = 0L)
            }
        }
        syncActiveNotificationsInUiState()

        if (isHiddenByEnvironment || isHoldFromRingActive || isRestrictedToRingByQs) return

        val currentState = _uiState.value
        if (rule == NotificationRuleMode.VIP_AUTO_EXPAND && !isFullscreen && activeCall == null && !isReplyingInCard) {
            clearManualOverride()
            enterState3Expanded(notification)
            return
        }
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            val shown = currentState.content
            if (shown is CapsuleContent.NotificationAlert) {
                if (shown.key == notification.key) {
                    _uiState.update { it.copy(content = notification) }
                    syncActiveNotificationsInUiState()
                } else {
                    val userPinnedThisNotification = hasInteractedInCurrentState3 ||
                        isReplyingInCard ||
                        hasInteractedNotificationInCard ||
                        manualOverrideStackId == "notif:${shown.key}"
                    if (!userPinnedThisNotification && !isFullscreen) {
                        enterState3Expanded(notification)
                    }
                }
            }
            return
        }

        val userPinnedNotification = manualOverrideStackId?.startsWith("notif:") == true
        if (!userPinnedNotification) {
            clearManualOverride()
            forceShowStackEntry(stackId, notification, withPulse = true)
        }
    }

    private fun handleNotificationRemoved(key: String) {
        if (manualOverrideStackId == "notif:$key") {
            clearManualOverride()
        }
        removeStackItem("notif:$key", allowImmediateReplace = false)
        val remaining = syncActiveNotificationsInUiState()
        val currentState = _uiState.value
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            val shown = currentState.content
            if (shown is CapsuleContent.NotificationAlert && shown.key == key && !isReplyingInCard) {
                val nextAlert = remaining.firstOrNull()
                if (nextAlert != null) {
                    manualOverrideStackId = "notif:${nextAlert.key}"
                    _uiState.update {
                        it.copy(
                            content = nextAlert,
                            selectedNotificationIndex = 0,
                        )
                    }
                    scheduleState3AutoCollapse()
                } else {
                    collapseToBaseState()
                }
            }
        }
    }

    private fun handleSelectNotification(index: Int) {
        val activeNotifs = currentActiveNotificationList()
        if (activeNotifs.isEmpty()) return
        val safeIndex = index.coerceIn(0, activeNotifs.lastIndex)
        val selected = activeNotifs[safeIndex]
        manualOverrideStackId = "notif:${selected.key}"
        _uiState.update { current ->
            current.copy(
                activeNotifications = activeNotifs,
                selectedNotificationIndex = safeIndex,
                content = if (current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                    current.content is CapsuleContent.NotificationAlert
                ) {
                    selected
                } else {
                    current.content
                },
            )
        }
        handleCardInteraction()
    }

    private fun pruneMutedNotifications(prefs: CapsulePreferences) {
        val removedKeys = viewStack
            .filter { entry ->
                val alert = entry.content as? CapsuleContent.NotificationAlert
                alert != null && prefs.effectiveNotificationRule(alert.packageName) == NotificationRuleMode.MUTED
            }
            .map { entry -> (entry.content as CapsuleContent.NotificationAlert).key }
        if (removedKeys.isEmpty()) {
            syncActiveNotificationsInUiState()
            return
        }
        removedKeys.forEach { key ->
            handleNotificationRemoved(key)
        }
    }

    private fun currentActiveNotificationList(): List<CapsuleContent.NotificationAlert> =
        viewStack
            .filter { it.content is CapsuleContent.NotificationAlert }
            .sortedByDescending { it.updatedAtMs }
            .map { it.content as CapsuleContent.NotificationAlert }

    private fun syncActiveNotificationsInUiState(): List<CapsuleContent.NotificationAlert> {
        val activeNotifs = currentActiveNotificationList()
        val shownKey = (_uiState.value.content as? CapsuleContent.NotificationAlert)?.key
        val selectedIdx = if (activeNotifs.isEmpty() || shownKey == null) {
            0
        } else {
            activeNotifs.indexOfFirst { it.key == shownKey }.coerceAtLeast(0)
        }
        _uiState.update { current ->
            if (current.activeNotifications == activeNotifs &&
                current.selectedNotificationIndex == selectedIdx
            ) {
                current
            } else {
                current.copy(
                    activeNotifications = activeNotifs,
                    selectedNotificationIndex = selectedIdx,
                )
            }
        }
        return activeNotifs
    }

    private fun handleMediaUpdated(media: CapsuleContent.Media?) {
        val prevMedia = activeMedia
        activeMedia = media

        val isPlaying = media != null && media.isPlaying
        if (!isPlaying &&
            _uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            _uiState.value.content is CapsuleContent.Media &&
            media == null
        ) {
            viewStack.removeAll { it.stackId == STACK_MEDIA }
            collapseToBaseState()
            return
        }

        val currentState = _uiState.value
        val isViewingMediaInCard = currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            currentState.content is CapsuleContent.Media
        if (isViewingMediaInCard && allMediaSessions.size > 1 && !selectedMediaSessionKey.isNullOrBlank()) {
            val pinnedSession = allMediaSessions.firstOrNull { it.sessionTokenKey == selectedMediaSessionKey }
            if (pinnedSession != null && media != null && media.sessionTokenKey != selectedMediaSessionKey) {
                activeMedia = pinnedSession
                if (isPlaying) {
                    upsertPersistent(
                        stackId = STACK_MEDIA,
                        content = media,
                        priority = PRIORITY_MEDIA,
                        burstDurationMs = null,
                        refreshTimestamp = false,
                    )
                }
                return
            }
        }
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            if (media != null && currentState.content is CapsuleContent.Media) {
                _uiState.update { it.copy(content = media) }
            }
        }

        if (isPlaying) {
            val isNewPlaybackEvent = prevMedia == null ||
                !prevMedia.isPlaying ||
                prevMedia.title != media.title ||
                prevMedia.packageName != media.packageName ||
                prevMedia.sessionTokenKey != media.sessionTokenKey
            upsertPersistent(
                stackId = STACK_MEDIA,
                content = media,
                priority = PRIORITY_MEDIA,
                burstDurationMs = null,
                refreshTimestamp = isNewPlaybackEvent,
            )
        } else {
            removeStackItem(STACK_MEDIA, allowImmediateReplace = false)
        }
    }

    private fun handleMediaSessionsUpdated(sessions: List<CapsuleContent.Media>) {
        allMediaSessions = sessions
        val state = _uiState.value
        val isViewingMediaInCard = state.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            state.content is CapsuleContent.Media
        val resolvedIndex = when {
            sessions.isEmpty() -> 0
            isViewingMediaInCard && !selectedMediaSessionKey.isNullOrBlank() -> {
                val kept = sessions.indexOfFirst { it.sessionTokenKey == selectedMediaSessionKey }
                if (kept >= 0) kept else sessions.indexOfFirst { it.isPlaying }.takeIf { it >= 0 } ?: 0
            }
            else -> sessions.indexOfFirst { it.isPlaying }.takeIf { it >= 0 } ?: 0
        }
        val selected = sessions.getOrNull(resolvedIndex)
        selectedMediaSessionKey = selected?.sessionTokenKey
        _uiState.update { current ->
            current.copy(
                mediaSessions = sessions,
                selectedMediaIndex = resolvedIndex,
            )
        }
        if (isViewingMediaInCard && selected != null) {
            handleMediaUpdated(selected)
        }
    }

    private fun handleSelectMediaSession(index: Int) {
        val sessions = allMediaSessions
        if (sessions.isEmpty()) return
        val safeIndex = index.coerceIn(0, sessions.lastIndex)
        val selected = sessions[safeIndex]
        selectedMediaSessionKey = selected.sessionTokenKey
        activeMedia = selected
        _uiState.update { current ->
            current.copy(
                selectedMediaIndex = safeIndex,
                content = if (current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                    current.content is CapsuleContent.Media
                ) {
                    selected
                } else {
                    current.content
                },
            )
        }
        if (selected.sessionTokenKey.isNotBlank()) {
            _effects.tryEmit(CapsuleEffect.SwitchMediaSession(selected.sessionTokenKey))
        }
        handleCardInteraction()
    }

    private fun handleBluetoothDeviceUpdated(device: CapsuleContent.BluetoothDevice?) {
        if (isHiddenByEnvironment) return
        val prefs = _uiState.value.preferences
        if (!prefs.enableBluetoothAlerts) {
            removeStackItem(STACK_BLUETOOTH, allowImmediateReplace = true)
            return
        }
        if (device != null && device.isConnected) {
            enqueueTransient(
                stackId = STACK_BLUETOOTH,
                content = device,
                priority = PRIORITY_BLUETOOTH,
                durationMs = effectiveAutoCollapseMs(),
            )
        } else {
            if (manualOverrideStackId == STACK_BLUETOOTH) {
                clearManualOverride()
            }
            removeStackItem(STACK_BLUETOOTH, allowImmediateReplace = true)
        }
    }

    private fun handleHotspotUpdated(hotspot: CapsuleContent.Hotspot) {
        activeHotspot = hotspot.takeIf { it.isEnabled }
        if (isHiddenByEnvironment) return
        val currentState = _uiState.value
        val prefs = currentState.preferences
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            currentState.content is CapsuleContent.Hotspot
        ) {
            _uiState.update { it.copy(content = hotspot) }
            scheduleState3AutoCollapse()
        }
        val routeToSatellite = prefs.enableLeftSatelliteBubble && prefs.showHotspotInSatellite
        if (hotspot.isEnabled && !routeToSatellite) {
            upsertPersistent(
                stackId = STACK_HOTSPOT,
                content = hotspot,
                priority = PRIORITY_HOTSPOT,
            )
        } else {
            if (manualOverrideStackId == STACK_HOTSPOT) {
                clearManualOverride()
            }
            removeStackItem(STACK_HOTSPOT, allowImmediateReplace = false)
        }
        refreshLeftSatellite()
    }

    private fun handleCallUpdated(call: CapsuleContent.CallAlert?) {
        activeCall = call
        if (call == null) {
            autoExpandedCallKey = null
            if (manualOverrideStackId?.startsWith("call:") == true) {
                clearManualOverride()
            }
            val wasShowingCallInState3 = _uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                _uiState.value.content is CapsuleContent.CallAlert
            removeMatchingStackItems(allowImmediateReplace = true) { it.stackId.startsWith("call:") }
            if (wasShowingCallInState3) {
                collapseToBaseState()
            }
            return
        }

        val stackId = "call:${call.key}"
        val isNewCall = autoExpandedCallKey != call.key
        upsertPersistent(
            stackId = stackId,
            content = call,
            priority = PRIORITY_CALL,
            burstDurationMs = if (isNewCall) effectiveAutoCollapseMs() else null,
            refreshTimestamp = isNewCall,
        )
        if (isHiddenByEnvironment) return

        val currentState = _uiState.value
        val isBlockedByUserInteraction = currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            (hasInteractedInCurrentState3 || isReplyingInCard)
        if (currentState.preferences.enableCallAutoExpand &&
            !isRestrictedToRingByQs &&
            !isFullscreen &&
            isNewCall &&
            !isBlockedByUserInteraction
        ) {
            autoExpandedCallKey = call.key
            clearManualOverride()
            enterState3Expanded(call)
        } else if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            currentState.content is CapsuleContent.CallAlert
        ) {
            _uiState.update { it.copy(content = call) }
        }
    }

    private fun handleTorchUpdated(torch: CapsuleContent.Torch) {
        activeTorch = torch.takeIf { it.isEnabled }
        if (isHiddenByEnvironment) return

        val currentState = _uiState.value
        val currentContent = currentState.content
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            if (torch.isEnabled) {
                if (currentContent is CapsuleContent.NowBrief || currentContent is CapsuleContent.Torch) {
                    // Morph cleanly into dedicated square Flashlight box card!
                    _uiState.update { it.copy(content = torch) }
                    scheduleState3AutoCollapse()
                }
            } else if (currentContent is CapsuleContent.Torch) {
                viewStack.removeAll { it.stackId == STACK_TORCH }
                // Keep State 3 open after Turn Off so user can toggle back ON or let auto-collapse expire
                _uiState.update { it.copy(content = torch) }
                scheduleState3AutoCollapse()
                refreshLeftSatellite()
                return
            } else if (currentContent is CapsuleContent.NowBrief) {
                _uiState.update { it.copy(content = currentContent.copy(torch = torch)) }
            }
        }

        val routeToSatellite = currentState.preferences.enableLeftSatelliteBubble &&
            currentState.preferences.showTorchInSatellite
        if (torch.isEnabled && !routeToSatellite) {
            upsertPersistent(
                stackId = STACK_TORCH,
                content = torch,
                priority = PRIORITY_TORCH,
            )
        } else {
            if (manualOverrideStackId == STACK_TORCH) {
                clearManualOverride()
            }
            removeStackItem(STACK_TORCH, allowImmediateReplace = false)
        }
        refreshLeftSatellite()
    }

    private fun handleVolumeChanged(volume: CapsuleContent.Volume) {
        latestVolumeSnapshot = volume
        if (isHiddenByEnvironment) return

        val currentState = _uiState.value
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            when (val content = currentState.content) {
                is CapsuleContent.NowBrief -> {
                    _uiState.update { it.copy(content = content.copy(volume = volume)) }
                    return
                }
                is CapsuleContent.Volume -> {
                    _uiState.update { it.copy(content = volume) }
                    scheduleState3AutoCollapse()
                    return
                }
                else -> Unit
            }
        }

        enqueueTransient(
            stackId = STACK_VOLUME,
            content = volume,
            priority = PRIORITY_VOLUME,
            durationMs = fastLowPriorityMs(),
            minDurationMs = MIN_LOW_PRIORITY_COLLAPSE_MS,
        )
    }

    private fun handleBrightnessChanged(brightness: BrightnessInfo) {
        activeBrightness = brightness
        if (isHiddenByEnvironment) return
        val currentState = _uiState.value
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            val content = currentState.content
            if (content is CapsuleContent.NowBrief) {
                _uiState.update { it.copy(content = content.copy(brightness = brightness)) }
            }
        }
    }

    private fun handleWeatherUpdated(weather: WeatherSummary?) {
        activeWeather = weather
        val currentState = _uiState.value
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            val content = currentState.content
            if (content is CapsuleContent.NowBrief) {
                _uiState.update { it.copy(content = content.copy(weather = weather)) }
            }
        }
    }

    private fun handleActiveNotificationCountUpdated(count: Int) {
        val safeCount = count.coerceAtLeast(0)
        activeNotificationCount = safeCount
        val currentState = _uiState.value
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            val content = currentState.content
            if (content is CapsuleContent.NowBrief) {
                _uiState.update { it.copy(content = content.copy(activeNotificationCount = safeCount)) }
            }
        }
        if (safeCount <= 0) {
            notifSummaryPeriodicJob?.cancel()
            notifSummaryPeriodicJob = null
            removeStackItem(STACK_NOTIF_SUMMARY, allowImmediateReplace = true)
            return
        }
        val alreadyShowing = viewStack.any { it.stackId == STACK_NOTIF_SUMMARY }
        if (alreadyShowing) {
            upsertInPlaceIfPresent(STACK_NOTIF_SUMMARY) {
                CapsuleContent.NotificationSummary(count = safeCount)
            }
            if (_uiState.value.content is CapsuleContent.NotificationSummary) {
                _uiState.update { it.copy(content = CapsuleContent.NotificationSummary(count = safeCount)) }
            }
        } else if (canShowNotifSummaryPeekNow()) {
            showNotificationSummaryPeek(safeCount)
        }
        ensureNotifSummaryPeriodicLoop()
    }

    private fun canShowNotifSummaryPeekNow(): Boolean {
        val count = activeNotificationCount ?: 0
        if (count <= 0 || isHiddenByEnvironment || isRestrictedToRingByQs || isFullscreen) return false
        if (_uiState.value.visualState != CapsuleVisualState.STATE1_CUTOUT_ANCHOR) return false
        return viewStack.none { it.stackId != STACK_NOTIF_SUMMARY }
    }

    private fun showNotificationSummaryPeek(count: Int) {
        enqueueTransient(
            stackId = STACK_NOTIF_SUMMARY,
            content = CapsuleContent.NotificationSummary(count = count),
            priority = PRIORITY_NOTIF_SUMMARY,
            durationMs = NOTIF_SUMMARY_VISIBLE_DURATION_MS,
            allowBurst = false,
        )
    }

    private fun ensureNotifSummaryPeriodicLoop() {
        if (notifSummaryPeriodicJob?.isActive == true) return
        notifSummaryPeriodicJob = scope.launch {
            while ((activeNotificationCount ?: 0) > 0) {
                if (viewStack.any { it.stackId == STACK_NOTIF_SUMMARY }) {
                    delay(NOTIF_SUMMARY_VISIBLE_DURATION_MS.milliseconds)
                }
                delay(NOTIF_SUMMARY_REAPPEAR_INTERVAL_MS.milliseconds)
                val latestCount = activeNotificationCount ?: 0
                if (latestCount <= 0) break
                if (canShowNotifSummaryPeekNow()) {
                    showNotificationSummaryPeek(latestCount)
                }
            }
        }
    }

    private fun buildNowBrief(
        liveOverride: CapsuleContent.LiveActivity? = effectiveLiveActivity(),
    ): CapsuleContent.NowBrief {
        val base = nowBriefProvider()
        return base.copy(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            liveActivity = liveOverride ?: base.liveActivity,
            brightness = activeBrightness ?: base.brightness,
            weather = activeWeather ?: base.weather,
            activeNotificationCount = activeNotificationCount ?: base.activeNotificationCount,
        )
    }

    private fun handleHoldPeekStarted() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs || isFullscreen) return
        if (_uiState.value.visualState != CapsuleVisualState.STATE1_CUTOUT_ANCHOR) return

        isHoldFromRingActive = true
        showBatteryPeekPill()
    }

    private fun showBatteryPeekPill() {
        val (stackId, peekContent) = if (isCharging) {
            STACK_CHARGING_PEEK to CapsuleContent.Charging(batteryPercent = batteryPercent)
        } else {
            STACK_BATTERY_PEEK to CapsuleContent.BatteryPeek(batteryPercent = batteryPercent)
        }
        val now = clockMillis()
        viewStack.removeAll { it.stackId == STACK_CHARGING_PEEK || it.stackId == STACK_BATTERY_PEEK }
        viewStack.add(
            StackEntry(
                stackId = stackId,
                content = peekContent,
                isTransient = true,
                expiresAtMs = now + max(MIN_VIEW_DWELL_MS, effectiveAutoCollapseMs()),
                priority = PRIORITY_MANUAL_PEEK,
                updatedAtMs = now,
            ),
        )
        forceShowStackEntry(stackId, peekContent, withPulse = true)
    }

    private fun handleHoldPeekReleased() {
        isHoldFromRingActive = false
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) return
        val activeId = currentStackId ?: return
        if (activeId == STACK_CHARGING_PEEK || activeId == STACK_BATTERY_PEEK) {
            val now = clockMillis()
            val idx = viewStack.indexOfFirst { it.stackId == activeId }
            if (idx >= 0) {
                viewStack[idx] = viewStack[idx].copy(
                    expiresAtMs = now + max(MIN_VIEW_DWELL_MS, effectiveAutoCollapseMs()),
                )
            }
            scheduleNextStackTick()
        }
    }

    /**
     * Computes the exact State 3 expanded payload matching current stack priority without mutating
     * coordinator state, used by interactive vertical scrub previews before full expansion commits.
     */
    fun resolveExpandTargetContent(): CapsuleContent {
        if (isHoldFromRingActive) return buildNowBrief()
        return when (val content = _uiState.value.content) {
            is CapsuleContent.MarketTicker -> buildMarketTickerContent(symbolOverride = content.activeSymbol)
            is CapsuleContent.AppShortcuts -> buildAppShortcutsContent(fallback = content)
            is CapsuleContent.CustomView -> configuredCustomView ?: content
            is CapsuleContent.Media,
            is CapsuleContent.NotificationAlert,
            is CapsuleContent.CallAlert,
            is CapsuleContent.BluetoothDevice,
            is CapsuleContent.Hotspot,
            is CapsuleContent.LiveActivity,
            is CapsuleContent.AppUpdateAvailable,
            is CapsuleContent.SystemStatus,
            is CapsuleContent.Torch,
            is CapsuleContent.Volume,
            is CapsuleContent.Alarm,
            is CapsuleContent.Unlock,
            -> content
            else -> buildNowBrief()
        }
    }

    /**
     * Resolves the canonical compact stage `(visualState, content)` that State 3 would collapse back
     * into cleanly, keeping interactive drag-to-collapse synced with live stack priority or latest
     * active manual selection.
     */
    fun resolveCollapseTarget(): Pair<CapsuleVisualState, CapsuleContent> {
        val now = clockMillis()
        val dismissedId = if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            transientDismissStackId(_uiState.value.content)
        } else {
            null
        }
        val overrideId = manualOverrideStackId
        val overrideCandidate = if (overrideId != null && overrideId != dismissedId && now < manualOverrideExpiresAtMs) {
            viewStack.firstOrNull { it.stackId == overrideId }
                ?: buildCarouselEntries(now).firstOrNull { it.stackId == overrideId }
        } else {
            null
        }
        val candidate = overrideCandidate?.takeIf { !isFullscreen || isAllowedInFullscreen(it.content) } ?: viewStack
            .asSequence()
            .filterNot { entry ->
                (entry.stackId == STACK_CHARGING_PEEK && !isCharging) ||
                    entry.stackId == STACK_BATTERY_PEEK ||
                    entry.stackId == dismissedId ||
                    (entry.isTransient && entry.expiresAtMs <= now) ||
                    (isFullscreen && !isAllowedInFullscreen(entry.content))
            }
            .maxWithOrNull(stackPriorityComparator(now))
        return if (candidate != null) {
            CapsuleVisualState.STATE2_HORIZONTAL_PILL to candidate.content
        } else {
            CapsuleVisualState.STATE1_CUTOUT_ANCHOR to CapsuleContent.Idle
        }
    }

    private fun handleExpandToFull() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        val currentState = _uiState.value
        if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            collapseToBaseState()
            return
        }

        val expandedContent = resolveExpandTargetContent()
        isHoldFromRingActive = false
        val overrideId = manualOverrideStackId
        if (overrideId != null) {
            val now = clockMillis()
            manualOverrideExpiresAtMs = now + MANUAL_CYCLE_TIMEOUT_MS
            scheduleManualOverrideReset()
        }
        viewStack.removeAll { entry ->
            (entry.stackId == STACK_CHARGING_PEEK || entry.stackId == STACK_BATTERY_PEEK) &&
                entry.stackId != overrideId
        }
        if (expandedContent is CapsuleContent.MarketTicker) {
            marketSelectedSymbol = expandedContent.activeSymbol
            marketRotateJob?.cancel()
            marketRotateJob = null
            enterState3Expanded(expandedContent)
            requestKlinesIfNeeded(expandedContent.activeSymbol)
        } else {
            enterState3Expanded(expandedContent)
        }
    }

    private fun handleExpandNowBrief() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        isHoldFromRingActive = false
        clearManualOverride()
        viewStack.removeAll { entry ->
            entry.stackId == STACK_CHARGING_PEEK || entry.stackId == STACK_BATTERY_PEEK
        }
        enterState3Expanded(buildNowBrief())
    }

    private fun handleExpandAppShortcuts() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        isHoldFromRingActive = false
        clearManualOverride()
        viewStack.removeAll { entry ->
            entry.stackId == STACK_CHARGING_PEEK || entry.stackId == STACK_BATTERY_PEEK
        }
        enterState3Expanded(buildAppShortcutsContent())
    }

    private fun handleExpandCustomView() {
        val custom = configuredCustomView ?: return
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        isHoldFromRingActive = false
        clearManualOverride()
        viewStack.removeAll { entry ->
            entry.stackId == STACK_CHARGING_PEEK || entry.stackId == STACK_BATTERY_PEEK
        }
        enterState3Expanded(custom)
    }

    private fun handleExecuteCustomViewAction(action: CustomViewActionButton) {
        collapseToBaseState(dismissShownTransient = true)
        _effects.tryEmit(CapsuleEffect.ExecuteCustomViewAction(action))
    }

    private fun handleOpenAppShortcutsSettings() {
        collapseToBaseState(dismissShownTransient = true)
        _effects.tryEmit(CapsuleEffect.OpenAppShortcutsSettings)
    }

    private fun handleExpandVolumeMixer() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        isHoldFromRingActive = false
        clearManualOverride()
        viewStack.removeAll { entry ->
            entry.stackId == STACK_CHARGING_PEEK || entry.stackId == STACK_BATTERY_PEEK
        }
        enterState3Expanded(latestVolumeSnapshot ?: buildNowBrief().volume)
    }

    private fun handleCycleContent(direction: Int) {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        val dir = if (direction < 0) -1 else 1
        val now = clockMillis()
        pruneExpired(now)

        val wasIdleState1 = _uiState.value.visualState == CapsuleVisualState.STATE1_CUTOUT_ANCHOR
        val rawCarousel = buildCarouselEntries(now)
        val filteredCarousel = if (isFullscreen) {
            rawCarousel.filter { isAllowedInFullscreen(it.content) }
        } else {
            rawCarousel
        }
        if (filteredCarousel.isEmpty()) return

        val carousel = if (wasIdleState1) {
            val batteryId = if (isCharging) STACK_CHARGING_PEEK else STACK_BATTERY_PEEK
            val batteryEntry = filteredCarousel.firstOrNull { it.stackId == batteryId }
            val shortcutsEntry = filteredCarousel.firstOrNull { it.stackId == STACK_APP_SHORTCUTS }
            val remaining = filteredCarousel.filterNot {
                it.stackId == batteryId || it.stackId == STACK_APP_SHORTCUTS
            }
            listOfNotNull(batteryEntry, shortcutsEntry) + remaining
        } else {
            filteredCarousel
        }

        val activeId = currentStackId ?: findMatchingStackId(_uiState.value.content)
        val currentIndex = carousel.indexOfFirst { it.stackId == activeId }
        val targetIndex = if (currentIndex < 0) {
            if (wasIdleState1) 0 else if (dir > 0) 0 else carousel.lastIndex
        } else {
            (currentIndex + dir).mod(carousel.size)
        }
        val targetEntry = carousel[targetIndex]

        if (carousel.size <= 1 || targetEntry.stackId == activeId) {
            swipeJiggleSeq++
            _uiState.update { it.copy(swipeDirection = dir, swipeJiggleSeq = swipeJiggleSeq) }
            return
        }

        val hasPersistentBackground = viewStack.any {
            !it.isTransient &&
                it.stackId != STACK_BATTERY_PEEK &&
                it.stackId != STACK_CHARGING_PEEK &&
                it.stackId != STACK_APP_SHORTCUTS &&
                it.stackId != STACK_CUSTOM_VIEW
        }
        val cycleHoldMs = if (hasPersistentBackground) {
            MANUAL_CYCLE_TIMEOUT_MS
        } else {
            max(MIN_VIEW_DWELL_MS, effectiveAutoCollapseMs())
        }
        manualOverrideStackId = targetEntry.stackId
        manualOverrideExpiresAtMs = now + cycleHoldMs
        scheduleManualOverrideReset()

        // Ensure chosen transient slot stays present & aligned to the active hold timeout
        val existingIdx = viewStack.indexOfFirst { it.stackId == targetEntry.stackId }
        if (targetEntry.isTransient) {
            if (existingIdx < 0) {
                viewStack.add(targetEntry.copy(expiresAtMs = manualOverrideExpiresAtMs))
            } else {
                viewStack[existingIdx] = viewStack[existingIdx].copy(expiresAtMs = manualOverrideExpiresAtMs)
            }
        }

        manualSwipeSeq++
        _uiState.update { it.copy(swipeDirection = dir, manualSwipeSeq = manualSwipeSeq) }
        if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            val resolvedCard = when (targetEntry.content) {
                is CapsuleContent.Charging, is CapsuleContent.BatteryPeek -> buildNowBrief()
                is CapsuleContent.MarketTicker -> buildMarketTickerContent(symbolOverride = targetEntry.content.activeSymbol)
                else -> targetEntry.content
            }
            enterState3Expanded(resolvedCard)
            if (resolvedCard is CapsuleContent.MarketTicker) {
                marketSelectedSymbol = resolvedCard.activeSymbol
                requestKlinesIfNeeded(resolvedCard.activeSymbol)
            }
        } else {
            forceShowStackEntry(targetEntry.stackId, targetEntry.content, withPulse = true)
            scheduleMarketRotationIfNeeded()
        }
    }

    private fun handleTapInteraction() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        val currentState = _uiState.value
        when (currentState.visualState) {
            CapsuleVisualState.HIDDEN_SYSTEM -> Unit
            CapsuleVisualState.STATE1_CUTOUT_ANCHOR -> {
                enterState3Expanded(buildNowBrief())
            }
            CapsuleVisualState.STATE2_HORIZONTAL_PILL -> {
                when (val content = currentState.content) {
                    is CapsuleContent.NotificationAlert -> {
                        if (currentState.preferences.effectiveNotificationRule(content.packageName) ==
                            NotificationRuleMode.COMPACT_ONLY
                        ) {
                            _effects.tryEmit(CapsuleEffect.LaunchApp(packageName = content.packageName, notificationKey = content.key))
                            collapseToBaseState()
                        } else {
                            enterState3Expanded(content)
                        }
                    }
                    is CapsuleContent.MarketTicker -> {
                        val locked = buildMarketTickerContent(symbolOverride = content.activeSymbol)
                        marketSelectedSymbol = locked.activeSymbol
                        marketRotateJob?.cancel()
                        marketRotateJob = null
                        enterState3Expanded(locked)
                        requestKlinesIfNeeded(locked.activeSymbol)
                    }
                    is CapsuleContent.AppShortcuts -> {
                        enterState3Expanded(buildAppShortcutsContent(fallback = content))
                    }
                    is CapsuleContent.CustomView -> {
                        enterState3Expanded(configuredCustomView ?: content)
                    }
                    is CapsuleContent.Media,
                    is CapsuleContent.CallAlert,
                    is CapsuleContent.BluetoothDevice,
                    is CapsuleContent.Hotspot,
                    is CapsuleContent.SystemStatus,
                    is CapsuleContent.Volume,
                    is CapsuleContent.Torch,
                    is CapsuleContent.Alarm,
                    is CapsuleContent.Unlock,
                    -> enterState3Expanded(content)
                    is CapsuleContent.BatteryPeek,
                    is CapsuleContent.Charging,
                    -> enterState3Expanded(buildNowBrief())
                    is CapsuleContent.NotificationSummary -> {
                        _effects.tryEmit(CapsuleEffect.OpenNotificationShade)
                    }
                    is CapsuleContent.LiveActivity -> enterState3Expanded(content)
                    is CapsuleContent.AppUpdateAvailable -> enterState3Expanded(content)
                    is CapsuleContent.NowBrief, CapsuleContent.Idle -> Unit
                }
            }
            CapsuleVisualState.STATE3_FULL_EXPANDED -> {
                when (val content = currentState.content) {
                    // Notification & Call actions live cleanly inside the expanded card (explicit Open button)
                    is CapsuleContent.NotificationAlert,
                    is CapsuleContent.CallAlert,
                    -> handleCardInteraction()
                    is CapsuleContent.Media -> {
                        _effects.tryEmit(CapsuleEffect.LaunchApp(packageName = content.packageName))
                        collapseToBaseState()
                    }
                    is CapsuleContent.LiveActivity -> {
                        content.packageName?.let { pkg ->
                            _effects.tryEmit(CapsuleEffect.LaunchApp(packageName = pkg, notificationKey = content.key))
                        }
                        collapseToBaseState()
                    }
                    else -> handleCardInteraction()
                }
            }
        }
    }

    private fun handleExpandLeftSatellite() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        val satellite = _uiState.value.leftSatellite ?: return
        clearManualOverride()
        isHoldFromRingActive = false
        when (val content = satellite.content) {
            is CapsuleContent.AppUpdateAvailable -> enterState3Expanded(content, fromSatellite = true)
            is CapsuleContent.Torch -> enterState3Expanded(content, fromSatellite = true)
            is CapsuleContent.Hotspot -> enterState3Expanded(content, fromSatellite = true)
            is CapsuleContent.LiveActivity -> enterState3Expanded(content, fromSatellite = true)
            is CapsuleContent.SystemStatus -> enterState3Expanded(content, fromSatellite = true)
            else -> enterState3Expanded(buildNowBrief(), fromSatellite = true)
        }
    }

    private fun handleDoubleTapGesture() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        executeGestureBinding(_uiState.value.resolveEffectiveDoubleTap())
    }

    private fun handleLongHoldGesture() {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        executeGestureBinding(_uiState.value.resolveEffectiveLongHold())
    }

    private fun executeGestureBinding(binding: GestureActionBinding) {
        when (binding.action ?: CapsuleGestureAction.NONE) {
            CapsuleGestureAction.NONE -> Unit
            CapsuleGestureAction.EXPAND_CARD -> handleExpandToFull()
            CapsuleGestureAction.COLLAPSE_CARD -> collapseToBaseState(dismissShownTransient = false)
            CapsuleGestureAction.LOCK_SCREEN -> _effects.tryEmit(CapsuleEffect.LockScreen)
            CapsuleGestureAction.TOGGLE_FLASHLIGHT -> _effects.tryEmit(CapsuleEffect.ToggleTorch)
            CapsuleGestureAction.TOGGLE_MEDIA_PLAY_PAUSE -> _effects.tryEmit(CapsuleEffect.ToggleMediaPlayPause)
            CapsuleGestureAction.PEEK_BATTERY -> {
                if (_uiState.value.visualState == CapsuleVisualState.STATE1_CUTOUT_ANCHOR) {
                    showBatteryPeekPill()
                } else {
                    val (stackId, peekContent) = if (isCharging) {
                        STACK_CHARGING_PEEK to CapsuleContent.Charging(batteryPercent = batteryPercent)
                    } else {
                        STACK_BATTERY_PEEK to CapsuleContent.BatteryPeek(batteryPercent = batteryPercent)
                    }
                    enqueueTransient(
                        stackId = stackId,
                        content = peekContent,
                        priority = PRIORITY_MANUAL_PEEK,
                        durationMs = effectiveAutoCollapseMs(),
                    )
                }
            }
            CapsuleGestureAction.LAUNCH_CUSTOM_APP -> {
                binding.customAppPackage?.takeIf { it.isNotBlank() }?.let { pkg ->
                    _effects.tryEmit(CapsuleEffect.LaunchApp(packageName = pkg))
                }
            }
        }
    }

    private fun satelliteSourceForContent(content: CapsuleContent): SatelliteSource? = when (content) {
        is CapsuleContent.AppUpdateAvailable -> SatelliteSource.APP_UPDATE
        is CapsuleContent.Torch -> SatelliteSource.TORCH
        is CapsuleContent.Hotspot -> SatelliteSource.HOTSPOT
        is CapsuleContent.LiveActivity -> SatelliteSource.LIVE_ACTIVITY
        is CapsuleContent.SystemStatus -> when (content.kind) {
            SystemStatusKind.AIRPLANE_MODE -> SatelliteSource.AIRPLANE_MODE
            SystemStatusKind.DO_NOT_DISTURB -> SatelliteSource.DO_NOT_DISTURB
            SystemStatusKind.BATTERY_SAVER -> SatelliteSource.BATTERY_SAVER
            SystemStatusKind.VPN -> SatelliteSource.VPN
            SystemStatusKind.RINGER_MUTED -> SatelliteSource.RINGER_MUTED
            SystemStatusKind.DATA_SAVER -> SatelliteSource.DATA_SAVER
        }
        else -> null
    }

    private fun handleCycleLeftSatellite(direction: Int) {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        val currentState = _uiState.value
        val prefs = currentState.preferences
        val available = availableSatelliteItems(prefs)
        if (available.isEmpty()) return

        val dir = if (direction < 0) -1 else 1
        val expandedContentSource = if (currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            satelliteSourceForContent(currentState.content)
        } else {
            null
        }
        val isSatelliteExpanded = currentState.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            (currentState.isExpandedFromSatellite || expandedContentSource != null)
        val currentSource = if (isSatelliteExpanded) {
            expandedContentSource ?: currentState.leftSatellite?.source
        } else {
            currentState.leftSatellite?.source
        }
        val curIdx = available.indexOfFirst { it.source == currentSource }
        // Only jiggle when the currently displayed card is the sole active satellite item remaining.
        // If the current item was just deactivated (e.g. Flashlight turned OFF -> curIdx == -1)
        // while another satellite item is still active, allow cycling directly into it.
        if (available.size <= 1 && curIdx >= 0) {
            satelliteJiggleSeq++
            if (isSatelliteExpanded) {
                swipeJiggleSeq++
            }
            _uiState.update { current ->
                current.copy(
                    satelliteSwipeDirection = dir,
                    satelliteJiggleSeq = satelliteJiggleSeq,
                    swipeDirection = if (isSatelliteExpanded) dir else current.swipeDirection,
                    swipeJiggleSeq = if (isSatelliteExpanded) swipeJiggleSeq else current.swipeJiggleSeq,
                )
            }
            return
        }

        val nextIdx = if (curIdx < 0) {
            if (dir > 0) 0 else available.lastIndex
        } else {
            (curIdx + dir).mod(available.size)
        }
        val target = available[nextIdx]
        selectedSatelliteSource = target.source
        satelliteSwipeSeq++
        if (isSatelliteExpanded) {
            manualSwipeSeq++
            _uiState.update { current ->
                current.copy(
                    leftSatellite = target,
                    satelliteSwipeSeq = satelliteSwipeSeq,
                    satelliteSwipeDirection = dir,
                    swipeDirection = dir,
                    manualSwipeSeq = manualSwipeSeq,
                )
            }
            val nextContent = when (val content = target.content) {
                is CapsuleContent.AppUpdateAvailable,
                is CapsuleContent.Torch,
                is CapsuleContent.Hotspot,
                is CapsuleContent.LiveActivity,
                is CapsuleContent.SystemStatus,
                -> content
                else -> buildNowBrief()
            }
            enterState3Expanded(nextContent, fromSatellite = true)
        } else {
            _uiState.update { current ->
                current.copy(
                    leftSatellite = target,
                    satelliteSwipeSeq = satelliteSwipeSeq,
                    satelliteSwipeDirection = dir,
                )
            }
        }
    }

    private fun handleSystemStatusUpdated(status: CapsuleContent.SystemStatus) {
        if (status.isActive) {
            activeSystemStatuses[status.kind] = status
        } else {
            activeSystemStatuses.remove(status.kind)
        }
        if (status.kind == SystemStatusKind.BATTERY_SAVER) {
            _uiState.update { it.copy(isBatterySaverActive = status.isActive) }
        }
        val current = _uiState.value
        if (current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            val expandedStatus = current.content as? CapsuleContent.SystemStatus
            if (expandedStatus?.kind == status.kind) {
                if (status.isActive) {
                    _uiState.update { it.copy(content = status) }
                } else {
                    collapseToBaseState(dismissShownTransient = false)
                }
            }
        }
        refreshLeftSatellite()
    }

    private fun availableSatelliteItems(prefs: CapsulePreferences): List<CapsuleContent.LeftSatelliteItem> {
        if (isHiddenByEnvironment || !prefs.enableLeftSatelliteBubble) return emptyList()
        val raw = buildList {
            availableAppUpdate?.takeIf { prefs.showUpdateInSatellite && activeUpdateLiveActivity == null }?.let { update ->
                add(
                    CapsuleContent.LeftSatelliteItem(
                        source = SatelliteSource.APP_UPDATE,
                        content = CapsuleContent.AppUpdateAvailable(update),
                    ),
                )
            }
            activeTorch?.takeIf { it.isEnabled && prefs.showTorchInSatellite }?.let { torch ->
                add(CapsuleContent.LeftSatelliteItem(source = SatelliteSource.TORCH, content = torch))
            }
            activeHotspot?.takeIf { it.isEnabled && prefs.showHotspotInSatellite }?.let { hotspot ->
                add(CapsuleContent.LeftSatelliteItem(source = SatelliteSource.HOTSPOT, content = hotspot))
            }
            effectiveLiveActivity()?.takeIf {
                prefs.showLiveActivityInSatellite && it.key != STACK_UPDATE_LIVE_KEY
            }?.let { live ->
                add(CapsuleContent.LeftSatelliteItem(source = SatelliteSource.LIVE_ACTIVITY, content = live))
            }
            addSystemSatelliteIfEnabled(
                kind = SystemStatusKind.AIRPLANE_MODE,
                source = SatelliteSource.AIRPLANE_MODE,
                enabled = prefs.showAirplaneInSatellite,
            )
            addSystemSatelliteIfEnabled(
                kind = SystemStatusKind.DO_NOT_DISTURB,
                source = SatelliteSource.DO_NOT_DISTURB,
                enabled = prefs.showDndInSatellite,
            )
            addSystemSatelliteIfEnabled(
                kind = SystemStatusKind.BATTERY_SAVER,
                source = SatelliteSource.BATTERY_SAVER,
                enabled = prefs.showBatterySaverInSatellite,
            )
            addSystemSatelliteIfEnabled(
                kind = SystemStatusKind.VPN,
                source = SatelliteSource.VPN,
                enabled = prefs.showVpnInSatellite,
            )
            addSystemSatelliteIfEnabled(
                kind = SystemStatusKind.RINGER_MUTED,
                source = SatelliteSource.RINGER_MUTED,
                enabled = prefs.showRingerMutedInSatellite,
            )
            addSystemSatelliteIfEnabled(
                kind = SystemStatusKind.DATA_SAVER,
                source = SatelliteSource.DATA_SAVER,
                enabled = prefs.showDataSaverInSatellite,
            )
        }
        val total = raw.size
        return raw.mapIndexed { idx, item ->
            item.copy(activeIndex = idx, totalCount = total)
        }
    }

    private fun MutableList<CapsuleContent.LeftSatelliteItem>.addSystemSatelliteIfEnabled(
        kind: SystemStatusKind,
        source: SatelliteSource,
        enabled: Boolean,
    ) {
        if (!enabled) return
        val active = activeSystemStatuses[kind]?.takeIf { it.isActive } ?: return
        add(CapsuleContent.LeftSatelliteItem(source = source, content = active))
    }

    private fun computeLeftSatellite(prefs: CapsulePreferences): CapsuleContent.LeftSatelliteItem? {
        val available = availableSatelliteItems(prefs)
        if (available.isEmpty()) {
            selectedSatelliteSource = null
            return null
        }
        val selected = selectedSatelliteSource?.let { src -> available.firstOrNull { it.source == src } }
        if (selected != null) return selected
        selectedSatelliteSource = null
        return available.first()
    }

    private fun refreshLeftSatellite() {
        val nextSatellite = if (isHiddenByEnvironment || isRestrictedToRingByQs || isFullscreen) {
            null
        } else {
            computeLeftSatellite(_uiState.value.preferences)
        }
        if (_uiState.value.leftSatellite != nextSatellite) {
            _uiState.update { current -> current.copy(leftSatellite = nextSatellite) }
        }
    }

    private fun reconcileSatelliteAndMainStack(prefs: CapsulePreferences) {
        val torchToSatellite = prefs.enableLeftSatelliteBubble && prefs.showTorchInSatellite
        val hotspotToSatellite = prefs.enableLeftSatelliteBubble && prefs.showHotspotInSatellite
        val liveToSatellite = prefs.enableLeftSatelliteBubble && prefs.showLiveActivityInSatellite

        if (torchToSatellite) {
            viewStack.removeAll { it.stackId == STACK_TORCH }
        } else {
            activeTorch?.takeIf { it.isEnabled }?.let { torch ->
                if (viewStack.none { it.stackId == STACK_TORCH }) {
                    viewStack.add(
                        StackEntry(
                            stackId = STACK_TORCH,
                            content = torch,
                            isTransient = false,
                            expiresAtMs = Long.MAX_VALUE,
                            priority = PRIORITY_TORCH,
                            updatedAtMs = clockMillis(),
                        ),
                    )
                }
            }
        }

        if (hotspotToSatellite) {
            viewStack.removeAll { it.stackId == STACK_HOTSPOT }
        } else {
            activeHotspot?.takeIf { it.isEnabled }?.let { hotspot ->
                if (viewStack.none { it.stackId == STACK_HOTSPOT }) {
                    viewStack.add(
                        StackEntry(
                            stackId = STACK_HOTSPOT,
                            content = hotspot,
                            isTransient = false,
                            expiresAtMs = Long.MAX_VALUE,
                            priority = PRIORITY_HOTSPOT,
                            updatedAtMs = clockMillis(),
                        ),
                    )
                }
            }
        }

        val effectiveLive = effectiveLiveActivity()
        val keepUpdateInMain = effectiveLive?.key == STACK_UPDATE_LIVE_KEY
        if (liveToSatellite && !keepUpdateInMain) {
            viewStack.removeAll { it.stackId.startsWith("live:") }
        } else {
            effectiveLive?.let { live ->
                val stackId = "live:${live.key}"
                if (viewStack.none { it.stackId == stackId }) {
                    viewStack.add(
                        StackEntry(
                            stackId = stackId,
                            content = live,
                            isTransient = false,
                            expiresAtMs = Long.MAX_VALUE,
                            priority = if (keepUpdateInMain) PRIORITY_LIVE_ACTIVITY + 5 else PRIORITY_LIVE_ACTIVITY,
                            updatedAtMs = clockMillis(),
                        ),
                    )
                }
            }
        }

        if (!prefs.enableBluetoothAlerts) {
            viewStack.removeAll { it.stackId == STACK_BLUETOOTH }
        }

        refreshLeftSatellite()
        evaluateViewStack(allowPulse = false)
    }

    private fun handleReplyFocusChanged(isReplying: Boolean) {
        isReplyingInCard = isReplying
        if (isReplying) {
            val now = clockMillis()
            hasInteractedInCurrentState3 = true
            hasInteractedNotificationInCard = true
            state3AutoCollapseJob?.cancel()
            state3AutoCollapseJob = null
            if (manualOverrideStackId != null) {
                manualOverrideExpiresAtMs = now + MANUAL_CYCLE_TIMEOUT_MS
                scheduleManualOverrideReset()
            }
        } else if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            scheduleState3AutoCollapse()
        }
    }

    private fun handleMediaLyricsExpandedChanged(isLyricsVisible: Boolean) {
        isMediaLyricsActive = isLyricsVisible
        if (isLyricsVisible) {
            hasInteractedInCurrentState3 = true
            state3AutoCollapseJob?.cancel()
            state3AutoCollapseJob = null
        } else if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
            scheduleState3AutoCollapse()
        }
    }

    private fun handleCardInteraction() {
        val now = clockMillis()
        hasInteractedInCurrentState3 = true
        if (_uiState.value.content is CapsuleContent.NotificationAlert) {
            hasInteractedNotificationInCard = true
        }
        if (manualOverrideStackId != null) {
            manualOverrideExpiresAtMs = now + MANUAL_CYCLE_TIMEOUT_MS
            scheduleManualOverrideReset()
        }
        if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED && !isReplyingInCard) {
            scheduleState3AutoCollapse()
        }
    }

    private fun enterState3Expanded(
        content: CapsuleContent,
        fromSatellite: Boolean = false,
    ) {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        stackScheduleJob?.cancel()
        stackScheduleJob = null
        collapseWaveJob?.cancel()
        collapseWaveJob = null
        ringGlowJob?.cancel()
        ringGlowJob = null
        currentStackId = null
        hasInteractedInCurrentState3 = false
        hasInteractedNotificationInCard = false
        isReplyingInCard = false
        isMediaLyricsActive = false
        _uiState.update { current ->
            current.copy(
                visualState = CapsuleVisualState.STATE3_FULL_EXPANDED,
                content = content,
                batteryPercent = batteryPercent,
                isCharging = isCharging,
                isNeuralPulseActive = true,
                isCollapseWaveActive = false,
                isRingGlowActive = false,
                isExpandedFromSatellite = fromSatellite,
            )
        }
        syncActiveNotificationsInUiState()
        if (fromSatellite) {
            triggerSatelliteGlowPulse()
        }
        triggerNeuralPulseCooldown()
        scheduleState3AutoCollapse()
    }

    private fun collapseToBaseState(dismissShownTransient: Boolean = true) {
        val wasFromSatellite = _uiState.value.isExpandedFromSatellite
        isHoldFromRingActive = false
        hasInteractedInCurrentState3 = false
        hasInteractedNotificationInCard = false
        isReplyingInCard = false
        isMediaLyricsActive = false
        state3AutoCollapseJob?.cancel()
        state3AutoCollapseJob = null
        neuralPulseJob?.cancel()
        neuralPulseJob = null
        _uiState.update { it.copy(isExpandedFromSatellite = false) }

        val previousVisualState = _uiState.value.visualState
        val wasState3 = previousVisualState == CapsuleVisualState.STATE3_FULL_EXPANDED
        val wasExpandedOrPill = wasState3 || previousVisualState == CapsuleVisualState.STATE2_HORIZONTAL_PILL

        val dismissedId = if (dismissShownTransient && wasState3) {
            transientDismissStackId(_uiState.value.content)
        } else {
            null
        }
        if (dismissedId != null) {
            viewStack.removeAll { it.stackId == dismissedId }
            if (manualOverrideStackId == dismissedId) {
                clearManualOverride()
            }
        }

        if (isHiddenByEnvironment) {
            clearManualOverride()
            viewStack.removeAll { it.stackId == STACK_CHARGING_PEEK || it.stackId == STACK_BATTERY_PEEK }
            currentStackId = null
            _uiState.update {
                it.copy(
                    visualState = CapsuleVisualState.HIDDEN_SYSTEM,
                    isNeuralPulseActive = false,
                    isCollapseWaveActive = false,
                    isRingGlowActive = false,
                )
            }
            return
        }

        val now = clockMillis()
        val activeOverrideId = manualOverrideStackId
        if (activeOverrideId != null) {
            val refreshedExpiry = now + MANUAL_CYCLE_TIMEOUT_MS
            manualOverrideExpiresAtMs = refreshedExpiry
            val overrideIdx = viewStack.indexOfFirst { it.stackId == activeOverrideId }
            if (overrideIdx >= 0 && viewStack[overrideIdx].isTransient) {
                viewStack[overrideIdx] = viewStack[overrideIdx].copy(expiresAtMs = refreshedExpiry)
            }
            scheduleManualOverrideReset()
        }
        viewStack.removeAll { entry ->
            ((entry.stackId == STACK_CHARGING_PEEK && !isCharging) || entry.stackId == STACK_BATTERY_PEEK) &&
                entry.stackId != activeOverrideId
        }

        pruneExpired(now)
        syncActiveNotificationsInUiState()
        val pinnedOverride = activeOverrideId?.let { id ->
            viewStack.firstOrNull { it.stackId == id }
                ?: buildCarouselEntries(now).firstOrNull { it.stackId == id }
        }?.takeIf { !isFullscreen || isAllowedInFullscreen(it.content) }
        val top = pinnedOverride ?: selectTopCandidate(now)
        if (top != null) {
            forceShowStackEntry(top.stackId, top.content, withPulse = false)
            if (wasState3) {
                triggerCollapseWavePulse()
                if (wasFromSatellite) {
                    triggerSatelliteGlowPulse()
                }
            }
        } else {
            clearManualOverride()
            currentStackId = null
            _uiState.update { current ->
                current.copy(
                    visualState = CapsuleVisualState.STATE1_CUTOUT_ANCHOR,
                    content = CapsuleContent.Idle,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    isNeuralPulseActive = false,
                )
            }
            if (wasState3) {
                triggerCollapseWavePulse()
                if (wasFromSatellite) {
                    triggerSatelliteGlowPulse()
                }
            }
            if (wasExpandedOrPill && !wasFromSatellite) {
                triggerRingGlowPulse()
            }
        }
    }

    private fun enqueueTransient(
        stackId: String,
        content: CapsuleContent,
        priority: Int,
        durationMs: Long,
        allowBurst: Boolean = true,
        minDurationMs: Long = MIN_VIEW_DWELL_MS,
    ) {
        val now = clockMillis()
        val effectiveDuration = max(minDurationMs, durationMs)
        val newEntry = StackEntry(
            stackId = stackId,
            content = content,
            isTransient = true,
            expiresAtMs = now + effectiveDuration,
            priority = priority,
            updatedAtMs = now,
            burstUntilMs = if (allowBurst) now + effectiveDuration else 0L,
        )
        val existingIdx = viewStack.indexOfFirst { it.stackId == stackId }
        if (existingIdx >= 0) {
            viewStack[existingIdx] = newEntry
        } else {
            viewStack.add(newEntry)
        }
        evaluateViewStack(allowPulse = true)
    }

    private fun upsertPersistent(
        stackId: String,
        content: CapsuleContent,
        priority: Int,
        burstDurationMs: Long? = null,
        refreshTimestamp: Boolean = true,
    ) {
        val now = clockMillis()
        val existingIdx = viewStack.indexOfFirst { it.stackId == stackId }
        val existing = viewStack.getOrNull(existingIdx)
        val entry = StackEntry(
            stackId = stackId,
            content = content,
            isTransient = false,
            expiresAtMs = Long.MAX_VALUE,
            priority = priority,
            updatedAtMs = if (refreshTimestamp || existing == null) now else existing.updatedAtMs,
            burstUntilMs = when {
                burstDurationMs != null -> now + burstDurationMs
                existing != null && existing.burstUntilMs > now -> existing.burstUntilMs
                else -> 0L
            },
        )
        if (existingIdx >= 0) {
            viewStack[existingIdx] = entry
        } else {
            viewStack.add(entry)
        }
        evaluateViewStack(allowPulse = existingIdx < 0 || refreshTimestamp)
    }

    private inline fun upsertInPlaceIfPresent(
        stackId: String,
        crossinline transform: (StackEntry) -> CapsuleContent,
    ) {
        val idx = viewStack.indexOfFirst { it.stackId == stackId }
        if (idx >= 0) {
            val current = viewStack[idx]
            viewStack[idx] = current.copy(content = transform(current))
        }
    }

    private fun removeStackItem(stackId: String, allowImmediateReplace: Boolean) {
        removeMatchingStackItems(allowImmediateReplace) { it.stackId == stackId }
    }

    private inline fun removeMatchingStackItems(
        allowImmediateReplace: Boolean,
        crossinline predicate: (StackEntry) -> Boolean,
    ) {
        val removedCurrent = currentStackId?.let { active ->
            viewStack.any { it.stackId == active && predicate(it) }
        } ?: false
        val changed = viewStack.removeAll { predicate(it) }
        if (changed) {
            if (removedCurrent && allowImmediateReplace) {
                currentStackId = null
            }
            evaluateViewStack(allowPulse = false)
        }
    }

    private fun evaluateViewStack(allowPulse: Boolean) {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        val state = _uiState.value
        if (state.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) return
        if (isHoldFromRingActive) {
            val heldPeek = viewStack.firstOrNull {
                it.stackId == STACK_CHARGING_PEEK || it.stackId == STACK_BATTERY_PEEK
            }
            if (heldPeek != null) {
                currentStackId = heldPeek.stackId
                applyState2Update(heldPeek.content, withPulse = null)
                return
            }
        }

        val now = clockMillis()
        pruneExpired(now)

        val overrideId = manualOverrideStackId
        if (overrideId != null && now < manualOverrideExpiresAtMs) {
            val pinned = (viewStack.firstOrNull { it.stackId == overrideId }
                ?: buildCarouselEntries(now).firstOrNull { it.stackId == overrideId })
                ?.takeIf { !isFullscreen || isAllowedInFullscreen(it.content) }
            if (pinned != null) {
                applyState2Update(pinned.content, withPulse = null)
                scheduleNextStackTick()
                return
            }
        }

        val activeId = currentStackId
        if (activeId != null) {
            val activeInStack = viewStack.firstOrNull { it.stackId == activeId }
            if (activeInStack == null) {
                // Expired or removed item clears active slot immediately so ring size returns promptly
                currentStackId = null
            }
        }

        val top = selectTopCandidate(now)
        if (top == null) {
            val wasPill = state.visualState == CapsuleVisualState.STATE2_HORIZONTAL_PILL
            currentStackId = null
            _uiState.update { current ->
                current.copy(
                    visualState = CapsuleVisualState.STATE1_CUTOUT_ANCHOR,
                    content = CapsuleContent.Idle,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    isNeuralPulseActive = false,
                )
            }
            if (wasPill) {
                triggerRingGlowPulse()
            }
            return
        }

        if (top.stackId != currentStackId || state.visualState != CapsuleVisualState.STATE2_HORIZONTAL_PILL) {
            forceShowStackEntry(top.stackId, top.content, withPulse = allowPulse)
        } else {
            applyState2Update(top.content, withPulse = null)
            scheduleNextStackTick()
        }
    }

    private fun forceShowStackEntry(stackId: String, content: CapsuleContent, withPulse: Boolean) {
        if (isHiddenByEnvironment || isRestrictedToRingByQs) return
        val now = clockMillis()
        currentStackId = stackId
        currentStackShownAtMs = now
        val effectivePulse = withPulse && !isFullscreen
        applyState2Update(content, withPulse = effectivePulse)
        if (effectivePulse) {
            triggerNeuralPulseCooldown()
        }
        scheduleNextStackTick()
    }

    private fun applyState2Update(
        content: CapsuleContent,
        withPulse: Boolean?,
    ) {
        _uiState.update { current ->
            current.copy(
                visualState = CapsuleVisualState.STATE2_HORIZONTAL_PILL,
                content = content,
                batteryPercent = batteryPercent,
                isCharging = isCharging,
                isNeuralPulseActive = withPulse ?: current.isNeuralPulseActive,
            )
        }
        scheduleMarketRotationIfNeeded()
    }

    private fun buildCarouselEntries(now: Long): List<StackEntry> {
        val items = LinkedHashMap<String, StackEntry>()
        viewStack.forEach { items[it.stackId] = it }

        activeMedia?.let { media ->
            items.putIfAbsent(
                STACK_MEDIA,
                StackEntry(
                    stackId = STACK_MEDIA,
                    content = media,
                    isTransient = !media.isPlaying,
                    expiresAtMs = if (media.isPlaying) Long.MAX_VALUE else now + MANUAL_CYCLE_TIMEOUT_MS,
                    priority = if (media.isPlaying) PRIORITY_MEDIA else PRIORITY_PAUSED_MEDIA,
                    updatedAtMs = now,
                ),
            )
        }

        if (isCharging) {
            items.putIfAbsent(
                STACK_CHARGING_PEEK,
                StackEntry(
                    stackId = STACK_CHARGING_PEEK,
                    content = CapsuleContent.Charging(batteryPercent = batteryPercent),
                    isTransient = true,
                    expiresAtMs = now + MANUAL_CYCLE_TIMEOUT_MS,
                    priority = PRIORITY_CHARGING,
                    updatedAtMs = now,
                ),
            )
        } else {
            items.putIfAbsent(
                STACK_BATTERY_PEEK,
                StackEntry(
                    stackId = STACK_BATTERY_PEEK,
                    content = CapsuleContent.BatteryPeek(batteryPercent = batteryPercent),
                    isTransient = true,
                    expiresAtMs = now + MANUAL_CYCLE_TIMEOUT_MS,
                    priority = PRIORITY_BATTERY_IDLE,
                    updatedAtMs = now,
                ),
            )
        }

        items.putIfAbsent(
            STACK_APP_SHORTCUTS,
            StackEntry(
                stackId = STACK_APP_SHORTCUTS,
                content = buildAppShortcutsContent(),
                isTransient = true,
                expiresAtMs = now + MANUAL_CYCLE_TIMEOUT_MS,
                priority = PRIORITY_APP_SHORTCUTS,
                updatedAtMs = now,
            ),
        )

        configuredCustomView?.let { custom ->
            items.putIfAbsent(
                STACK_CUSTOM_VIEW,
                StackEntry(
                    stackId = STACK_CUSTOM_VIEW,
                    content = custom,
                    isTransient = true,
                    expiresAtMs = now + MANUAL_CYCLE_TIMEOUT_MS,
                    priority = PRIORITY_CUSTOM_VIEW,
                    updatedAtMs = now,
                ),
            )
        }

        val marketPrefs = _uiState.value.preferences
        if (marketPrefs.enableLiveMarketTicker && marketPrefs.selectedMarketSymbols.isNotEmpty()) {
            items.putIfAbsent(
                STACK_MARKET_TICKER,
                StackEntry(
                    stackId = STACK_MARKET_TICKER,
                    content = buildMarketTickerContent(),
                    isTransient = false,
                    expiresAtMs = Long.MAX_VALUE,
                    priority = PRIORITY_MARKET_TICKER,
                    updatedAtMs = now,
                ),
            )
        }

        return items.values.sortedWith(
            compareByDescending<StackEntry> { it.priority }.thenByDescending { it.updatedAtMs },
        )
    }

    private fun findMatchingStackId(content: CapsuleContent): String? = when (content) {
        is CapsuleContent.Media -> STACK_MEDIA
        is CapsuleContent.Charging -> STACK_CHARGING_PEEK
        is CapsuleContent.BatteryPeek -> STACK_BATTERY_PEEK
        is CapsuleContent.Torch -> STACK_TORCH
        is CapsuleContent.Hotspot -> STACK_HOTSPOT
        is CapsuleContent.SystemStatus -> "sys:${content.kind.name}"
        is CapsuleContent.BluetoothDevice -> STACK_BLUETOOTH
        is CapsuleContent.CallAlert -> "call:${content.key}"
        is CapsuleContent.Volume -> STACK_VOLUME
        is CapsuleContent.Alarm -> STACK_ALARM
        is CapsuleContent.Unlock -> STACK_UNLOCK
        is CapsuleContent.NotificationAlert -> "notif:${content.key}"
        is CapsuleContent.NotificationSummary -> STACK_NOTIF_SUMMARY
        is CapsuleContent.LiveActivity -> "live:${content.key}"
        is CapsuleContent.AppUpdateAvailable -> STACK_APP_UPDATE
        is CapsuleContent.MarketTicker -> STACK_MARKET_TICKER
        is CapsuleContent.AppShortcuts -> STACK_APP_SHORTCUTS
        is CapsuleContent.CustomView -> STACK_CUSTOM_VIEW
        is CapsuleContent.NowBrief, CapsuleContent.Idle -> null
    }

    private fun scheduleManualOverrideReset() {
        manualOverrideJob?.cancel()
        val now = clockMillis()
        val waitMs = (manualOverrideExpiresAtMs - now).coerceAtLeast(1L)
        manualOverrideJob = scope.launch {
            delay(waitMs.milliseconds)
            if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
                return@launch
            }
            manualOverrideStackId = null
            manualOverrideExpiresAtMs = 0L
            // Clear transient burst boosts & manual peeks so resting canonical priority wins immediately:
            // Media > LiveActivity > Notification > Other
            viewStack.removeAll {
                it.stackId == STACK_CHARGING_PEEK ||
                    it.stackId == STACK_BATTERY_PEEK ||
                    it.stackId == STACK_APP_SHORTCUTS ||
                    it.stackId == STACK_CUSTOM_VIEW
            }
            viewStack.indices.forEach { idx ->
                if (viewStack[idx].burstUntilMs > 0L) {
                    viewStack[idx] = viewStack[idx].copy(burstUntilMs = 0L)
                }
            }
            evaluateViewStack(allowPulse = true)
        }
    }

    private fun clearManualOverride() {
        manualOverrideJob?.cancel()
        manualOverrideJob = null
        manualOverrideStackId = null
        manualOverrideExpiresAtMs = 0L
    }

    private fun scheduleNextStackTick() {
        stackScheduleJob?.cancel()
        val now = clockMillis()
        val nextWakeMs = buildList {
            viewStack.forEach { entry ->
                if (entry.isTransient && entry.expiresAtMs < Long.MAX_VALUE) {
                    val rem = entry.expiresAtMs - now
                    if (rem > 0L) add(rem)
                }
                if (entry.burstUntilMs > now && entry.burstUntilMs < entry.expiresAtMs) {
                    add(entry.burstUntilMs - now)
                }
            }
        }.minOrNull() ?: return

        stackScheduleJob = scope.launch {
            delay(nextWakeMs.milliseconds)
            evaluateViewStack(allowPulse = true)
        }
    }

    private fun pruneExpired(now: Long) {
        viewStack.removeAll { it.isTransient && it.expiresAtMs <= now }
    }

    private fun transientDismissStackId(content: CapsuleContent): String? = when (content) {
        is CapsuleContent.NotificationAlert -> "notif:${content.key}"
        is CapsuleContent.BluetoothDevice -> STACK_BLUETOOTH
        is CapsuleContent.Volume -> STACK_VOLUME
        is CapsuleContent.Alarm -> STACK_ALARM
        is CapsuleContent.Unlock -> STACK_UNLOCK
        else -> null
    }

    private fun selectTopCandidate(now: Long): StackEntry? {
        val candidates = if (isFullscreen) {
            viewStack.filter { isAllowedInFullscreen(it.content) }
        } else {
            viewStack
        }
        return candidates.maxWithOrNull(stackPriorityComparator(now))
    }

    private fun stackPriorityComparator(now: Long): Comparator<StackEntry> =
        compareBy<StackEntry> { effectivePriority(it, now) }.thenBy { it.updatedAtMs }

    private fun effectivePriority(entry: StackEntry, now: Long): Int = when {
        entry.priority == PRIORITY_CALL -> PRIORITY_FRESH_BURST_BASE + PRIORITY_CALL
        entry.priority == PRIORITY_NOTIFICATION && entry.burstUntilMs > now ->
            PRIORITY_FRESH_BURST_BASE + PRIORITY_NOTIFICATION
        entry.burstUntilMs > now -> PRIORITY_FRESH_BURST_BASE
        else -> entry.priority
    }

    private fun effectiveAutoCollapseMs(): Long =
        _uiState.value.preferences.horizontalAutoCollapseDelayMs.coerceAtLeast(MIN_VIEW_DWELL_MS)

    private fun fastLowPriorityMs(): Long {
        val configured = _uiState.value.preferences.horizontalAutoCollapseDelayMs.coerceAtLeast(MIN_LOW_PRIORITY_COLLAPSE_MS)
        return (configured / 2L).coerceAtLeast(MIN_LOW_PRIORITY_COLLAPSE_MS)
    }

    private fun scheduleState3AutoCollapse() {
        state3AutoCollapseJob?.cancel()
        if (_uiState.value.content is CapsuleContent.CallAlert ||
            isReplyingInCard ||
            (isMediaLyricsActive && _uiState.value.content is CapsuleContent.Media)
        ) {
            state3AutoCollapseJob = null
            return
        }
        val prefs = _uiState.value.preferences
        val rawDelayMs = prefs.autoCollapseDelayMs.coerceAtLeast(1500L)
        val delayMs = when {
            _uiState.value.content is CapsuleContent.Media -> if (prefs.mediaFollowGlobalAutoCollapse) {
                rawDelayMs
            } else {
                prefs.mediaAutoCollapseDelayMs.coerceIn(10_000L, 60_000L)
            }
            _uiState.value.content is CapsuleContent.NotificationAlert ->
                min(rawDelayMs, MAX_NOTIFICATION_AUTO_DISMISS_MS)
            _uiState.value.content is CapsuleContent.MarketTicker ->
                max(rawDelayMs, MARKET_EXPANDED_MIN_COLLAPSE_MS)
            _uiState.value.content is CapsuleContent.Volume && !hasInteractedInCurrentState3 ->
                (rawDelayMs / 2L).coerceAtLeast(MIN_LOW_PRIORITY_COLLAPSE_MS)
            else -> rawDelayMs
        }
        state3AutoCollapseJob = scope.launch {
            delay(delayMs.milliseconds)
            if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
                collapseToBaseState()
            }
        }
    }

    private fun triggerNeuralPulseCooldown() {
        neuralPulseJob?.cancel()
        val holdMs = _uiState.value.preferences.enterAnimationDurationMs.coerceIn(1_000L, 4_000L)
        neuralPulseJob = scope.launch {
            delay(holdMs.milliseconds)
            _uiState.update { current -> current.copy(isNeuralPulseActive = false) }
        }
    }

    private fun triggerCollapseWavePulse() {
        collapseWaveJob?.cancel()
        val holdMs = _uiState.value.preferences.dismissAnimationDurationMs.coerceIn(500L, 2_000L)
        _uiState.update { current -> current.copy(isCollapseWaveActive = true) }
        collapseWaveJob = scope.launch {
            delay(holdMs.milliseconds)
            _uiState.update { current -> current.copy(isCollapseWaveActive = false) }
        }
    }

    private fun triggerRingGlowPulse() {
        ringGlowJob?.cancel()
        val holdMs = _uiState.value.preferences.dismissAnimationDurationMs.coerceIn(500L, 2_000L)
        _uiState.update { current -> current.copy(isRingGlowActive = true) }
        ringGlowJob = scope.launch {
            delay(holdMs.milliseconds)
            _uiState.update { current -> current.copy(isRingGlowActive = false) }
        }
    }

    private fun triggerSatelliteGlowPulse() {
        satelliteGlowJob?.cancel()
        val holdMs = _uiState.value.preferences.dismissAnimationDurationMs.coerceIn(500L, 2_000L)
        _uiState.update { current -> current.copy(isSatelliteGlowActive = true) }
        satelliteGlowJob = scope.launch {
            delay(holdMs.milliseconds)
            _uiState.update { current -> current.copy(isSatelliteGlowActive = false) }
        }
    }

    private fun buildMarketTickerContent(symbolOverride: String? = null): CapsuleContent.MarketTicker {
        val symbols = _uiState.value.preferences.selectedMarketSymbols
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS)
        val activeSymbol = when {
            symbolOverride != null && symbolOverride in symbols -> symbolOverride
            symbols.isNotEmpty() -> symbols[marketRotatingIndex.mod(symbols.size)]
            else -> symbolOverride.orEmpty()
        }
        return CapsuleContent.MarketTicker(
            symbols = symbols,
            activeSymbol = activeSymbol,
            snapshots = marketSnapshots,
            activeKlines = marketKlinesBySymbol[activeSymbol].orEmpty(),
            isKlinesLoading = marketKlinesLoading && _uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED,
            isStreamConnected = marketConnected,
        )
    }

    private fun reconcileMarketTickerStack(prefs: CapsulePreferences) {
        val symbols = prefs.selectedMarketSymbols
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS)
        if (!prefs.enableLiveMarketTicker || symbols.isEmpty()) {
            marketRotateJob?.cancel()
            marketRotateJob = null
            marketPeriodicRollJob?.cancel()
            marketPeriodicRollJob = null
            marketRotatingIndex = 0
            marketSelectedSymbol = null
            if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                _uiState.value.content is CapsuleContent.MarketTicker
            ) {
                collapseToBaseState(dismissShownTransient = false)
            }
            if (manualOverrideStackId == STACK_MARKET_TICKER) {
                clearManualOverride()
            }
            removeStackItem(STACK_MARKET_TICKER, allowImmediateReplace = true)
            return
        }
        marketRotatingIndex = marketRotatingIndex.mod(symbols.size)
        val content = buildMarketTickerContent(
            symbolOverride = if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED) {
                marketSelectedSymbol
            } else {
                null
            },
        )
        if (prefs.marketHorizontalDisplayMode == MarketHorizontalDisplayMode.ALWAYS) {
            marketPeriodicRollJob?.cancel()
            marketPeriodicRollJob = null
            upsertPersistent(
                stackId = STACK_MARKET_TICKER,
                content = content,
                priority = PRIORITY_MARKET_TICKER,
                refreshTimestamp = false,
            )
            if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                _uiState.value.content is CapsuleContent.MarketTicker
            ) {
                _uiState.update { it.copy(content = content) }
            }
            scheduleMarketRotationIfNeeded()
        } else {
            val isActivelyExpanded = _uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                _uiState.value.content is CapsuleContent.MarketTicker
            if (!isActivelyExpanded) {
                val existing = viewStack.firstOrNull { it.stackId == STACK_MARKET_TICKER }
                if (existing != null && !existing.isTransient) {
                    if (manualOverrideStackId == STACK_MARKET_TICKER) {
                        clearManualOverride()
                    }
                    removeStackItem(STACK_MARKET_TICKER, allowImmediateReplace = true)
                }
            } else {
                _uiState.update { it.copy(content = content) }
            }
            marketPeriodicRollJob?.cancel()
            marketPeriodicRollJob = null
            ensureMarketPeriodicRollLoop()
            scheduleMarketRotationIfNeeded()
        }
    }

    private fun handleMarketTickersUpdated(
        snapshots: Map<String, MarketTickerSnapshot>,
        isConnected: Boolean,
    ) {
        marketSnapshots = snapshots
        marketConnected = isConnected
        val prefs = _uiState.value.preferences
        if (!prefs.enableLiveMarketTicker || prefs.selectedMarketSymbols.isEmpty()) return
        val updatedContent = buildMarketTickerContent(
            symbolOverride = if (_uiState.value.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                _uiState.value.content is CapsuleContent.MarketTicker
            ) {
                marketSelectedSymbol
            } else {
                null
            },
        )
        upsertInPlaceIfPresent(STACK_MARKET_TICKER) { updatedContent }
        val current = _uiState.value
        if (current.content is CapsuleContent.MarketTicker) {
            _uiState.update { it.copy(content = updatedContent) }
        }
        scheduleMarketRotationIfNeeded()
    }

    private fun handleMarketKlinesUpdated(
        symbol: String,
        klines: List<MarketKlinePoint>,
        isLoading: Boolean,
    ) {
        val normalized = symbol.trim().uppercase()
        if (klines.isNotEmpty()) {
            marketKlinesBySymbol[normalized] = klines
        }
        if (normalized == marketSelectedSymbol || marketSelectedSymbol == null) {
            marketKlinesLoading = isLoading
        }
        val current = _uiState.value
        if (current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
            current.content is CapsuleContent.MarketTicker &&
            current.content.activeSymbol == normalized
        ) {
            _uiState.update {
                it.copy(content = buildMarketTickerContent(symbolOverride = normalized))
            }
        }
    }

    private fun handleSelectMarketSymbol(symbol: String) {
        val normalized = symbol.trim().uppercase()
        val symbols = _uiState.value.preferences.selectedMarketSymbols.map { it.trim().uppercase() }
        if (normalized !in symbols) return
        marketSelectedSymbol = normalized
        val idx = symbols.indexOf(normalized)
        if (idx >= 0) {
            marketRotatingIndex = idx
        }
        marketKlinesLoading = marketKlinesBySymbol[normalized].isNullOrEmpty()
        val updated = buildMarketTickerContent(symbolOverride = normalized)
        upsertInPlaceIfPresent(STACK_MARKET_TICKER) { updated }
        _uiState.update { it.copy(content = updated) }
        handleCardInteraction()
        requestKlinesIfNeeded(normalized)
    }

    private fun requestKlinesIfNeeded(symbol: String) {
        val normalized = symbol.trim().uppercase()
        if (normalized.isEmpty()) return
        marketKlinesLoading = marketKlinesBySymbol[normalized].isNullOrEmpty()
        _effects.tryEmit(CapsuleEffect.LoadMarketKlines(normalized))
    }

    private fun scheduleMarketRotationIfNeeded() {
        val prefs = _uiState.value.preferences
        val symbols = prefs.selectedMarketSymbols
        val shouldRotate = prefs.enableLiveMarketTicker &&
            symbols.size > 1 &&
            !isHiddenByEnvironment &&
            !isRestrictedToRingByQs &&
            _uiState.value.visualState == CapsuleVisualState.STATE2_HORIZONTAL_PILL &&
            _uiState.value.content is CapsuleContent.MarketTicker
        if (!shouldRotate) {
            marketRotateJob?.cancel()
            marketRotateJob = null
            return
        }
        if (marketRotateJob?.isActive == true) return
        marketRotateJob = scope.launch {
            while (true) {
                delay(MARKET_ROTATE_INTERVAL_MS.milliseconds)
                val latestPrefs = _uiState.value.preferences
                val latestSymbols = latestPrefs.selectedMarketSymbols
                if (!latestPrefs.enableLiveMarketTicker ||
                    latestSymbols.size <= 1 ||
                    _uiState.value.visualState != CapsuleVisualState.STATE2_HORIZONTAL_PILL ||
                    _uiState.value.content !is CapsuleContent.MarketTicker
                ) {
                    break
                }
                marketRotatingIndex = (marketRotatingIndex + 1).mod(latestSymbols.size)
                val rotated = buildMarketTickerContent()
                upsertInPlaceIfPresent(STACK_MARKET_TICKER) { rotated }
                _uiState.update { it.copy(content = rotated) }
            }
        }
    }

    private fun ensureMarketPeriodicRollLoop() {
        val prefs = _uiState.value.preferences
        if (!prefs.enableLiveMarketTicker ||
            prefs.selectedMarketSymbols.isEmpty() ||
            prefs.marketHorizontalDisplayMode == MarketHorizontalDisplayMode.ALWAYS
        ) {
            return
        }
        if (marketPeriodicRollJob?.isActive == true) return
        marketPeriodicRollJob = scope.launch {
            while (true) {
                val currentPrefs = _uiState.value.preferences
                val intervalMs = currentPrefs.marketHorizontalDisplayMode.intervalMs
                if (!currentPrefs.enableLiveMarketTicker ||
                    currentPrefs.selectedMarketSymbols.isEmpty() ||
                    intervalMs <= 0L
                ) {
                    break
                }
                delay(intervalMs.milliseconds)
                val latestPrefs = _uiState.value.preferences
                val latestSymbols = latestPrefs.selectedMarketSymbols
                if (!latestPrefs.enableLiveMarketTicker ||
                    latestSymbols.isEmpty() ||
                    latestPrefs.marketHorizontalDisplayMode == MarketHorizontalDisplayMode.ALWAYS
                ) {
                    break
                }
                val hasHigherPriorityActive = viewStack.any {
                    it.stackId != STACK_MARKET_TICKER && it.priority > PRIORITY_MARKET_TICKER
                }
                val canRollNow = !isHiddenByEnvironment &&
                    !isRestrictedToRingByQs &&
                    !isFullscreen &&
                    !isHoldFromRingActive &&
                    _uiState.value.visualState != CapsuleVisualState.STATE3_FULL_EXPANDED &&
                    !hasHigherPriorityActive
                if (canRollNow) {
                    val rollDurationMs = (latestSymbols.size.coerceIn(1, 4) * MARKET_ROTATE_INTERVAL_MS)
                        .coerceIn(5_000L, 18_000L)
                    marketRotatingIndex = (marketRotatingIndex + 1).mod(latestSymbols.size)
                    enqueueTransient(
                        stackId = STACK_MARKET_TICKER,
                        content = buildMarketTickerContent(),
                        priority = PRIORITY_MARKET_TICKER,
                        durationMs = rollDurationMs,
                        allowBurst = false,
                    )
                    scheduleMarketRotationIfNeeded()
                    delay(rollDurationMs.milliseconds)
                }
            }
        }
    }

    private fun buildAppShortcutsContent(
        fallback: CapsuleContent.AppShortcuts? = null,
    ): CapsuleContent.AppShortcuts {
        val cats = configuredShortcutCategories.ifEmpty { fallback?.categories.orEmpty() }
        val apps = if (cats.isNotEmpty()) {
            cats.first().apps
        } else {
            configuredAppShortcuts.ifEmpty { fallback?.apps.orEmpty() }
        }
        return CapsuleContent.AppShortcuts(apps = apps, categories = cats)
    }

    private fun handleAppShortcutsUpdated(
        apps: List<AppShortcutItem>,
        categories: List<ResolvedAppShortcutCategory> = emptyList(),
    ) {
        val sanitizedCats = categories
            .take(MAX_SHORTCUT_CATEGORIES)
            .map { cat -> cat.copy(apps = cat.apps.take(MAX_SHORTCUT_APPS_PER_CATEGORY)) }
        configuredShortcutCategories = sanitizedCats
        configuredAppShortcuts = if (sanitizedCats.isNotEmpty()) {
            sanitizedCats.first().apps
        } else {
            apps.take(MAX_APP_SHORTCUTS)
        }
        val current = _uiState.value
        val payload = buildAppShortcutsContent()
        if (payload.totalAppCount == 0) {
            val isViewingShortcutsCard = current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                current.content is CapsuleContent.AppShortcuts
            if (!isViewingShortcutsCard) {
                removeStackItem(STACK_APP_SHORTCUTS, allowImmediateReplace = true)
            }
            if (current.content is CapsuleContent.AppShortcuts) {
                _uiState.update { it.copy(content = payload) }
            }
            return
        }
        upsertInPlaceIfPresent(STACK_APP_SHORTCUTS) { payload }
        if (current.content is CapsuleContent.AppShortcuts) {
            _uiState.update { it.copy(content = payload) }
        }
    }

    private fun handleCustomViewUpdated(customView: CapsuleContent.CustomView?) {
        configuredCustomView = customView
        val current = _uiState.value
        if (customView == null) {
            val isViewingCustom = current.visualState == CapsuleVisualState.STATE3_FULL_EXPANDED &&
                current.content is CapsuleContent.CustomView
            if (manualOverrideStackId == STACK_CUSTOM_VIEW) {
                clearManualOverride()
            }
            removeStackItem(STACK_CUSTOM_VIEW, allowImmediateReplace = true)
            if (isViewingCustom) {
                collapseToBaseState(dismissShownTransient = true)
            }
            return
        }
        upsertInPlaceIfPresent(STACK_CUSTOM_VIEW) { customView }
        if (current.content is CapsuleContent.CustomView) {
            _uiState.update { it.copy(content = customView) }
        }
    }

    private fun handleStartSleepTimer(durationMinutes: Int) {
        val safeMinutes = durationMinutes.coerceIn(1, 240)
        sleepTimerJob?.cancel()
        val endsAt = wallClockMillis() + safeMinutes * 60_000L
        val next = SleepTimerState(
            isActive = true,
            endsAtEpochMs = endsAt,
            totalDurationMinutes = safeMinutes,
        )
        _uiState.update { it.copy(sleepTimer = next) }
        sleepTimerJob = scope.launch {
            delay(safeMinutes.minutes)
            _uiState.update { it.copy(sleepTimer = SleepTimerState()) }
            _effects.tryEmit(CapsuleEffect.PauseMediaPlayback)
        }
    }

    private fun handleCancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _uiState.update { it.copy(sleepTimer = SleepTimerState()) }
    }

    private fun handleToggleStopwatch() {
        val nowWallMs = System.currentTimeMillis()
        val current = _uiState.value.stopwatch
        val next = if (current.isRunning) {
            StopwatchState(
                isRunning = false,
                accumulatedMs = current.elapsedMs(nowWallMs),
                startedAtEpochMs = 0L,
            )
        } else {
            StopwatchState(
                isRunning = true,
                accumulatedMs = current.accumulatedMs,
                startedAtEpochMs = nowWallMs,
            )
        }
        _uiState.update { it.copy(stopwatch = next) }
        activeStopwatchLiveActivity = if (next.isRunning) {
            CapsuleContent.LiveActivity(
                key = STACK_STOPWATCH_LIVE_KEY,
                title = "Stopwatch",
                statusText = formatStopwatchElapsed(next.accumulatedMs),
                subtitle = "Running",
                showChronometer = true,
                chronometerBaseEpochMs = nowWallMs - next.accumulatedMs,
                isCountdown = false,
            )
        } else {
            null
        }
        reconcileEffectiveLiveActivity()
    }

    private fun handleResetStopwatch() {
        _uiState.update { it.copy(stopwatch = StopwatchState()) }
        activeStopwatchLiveActivity = null
        reconcileEffectiveLiveActivity()
    }

    private fun formatStopwatchElapsed(elapsedMs: Long): String {
        val totalSec = (elapsedMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        val minStr = minutes.toString().padStart(2, '0')
        val secStr = seconds.toString().padStart(2, '0')
        return if (hours > 0L) "$hours:$minStr:$secStr" else "$minStr:$secStr"
    }

    private fun cancelAllTimers() {
        stackScheduleJob?.cancel()
        stackScheduleJob = null
        manualOverrideJob?.cancel()
        manualOverrideJob = null
        state3AutoCollapseJob?.cancel()
        state3AutoCollapseJob = null
        neuralPulseJob?.cancel()
        satelliteGlowJob?.cancel()
        satelliteGlowJob = null
        neuralPulseJob = null
        collapseWaveJob?.cancel()
        collapseWaveJob = null
        ringGlowJob?.cancel()
        ringGlowJob = null
        marketRotateJob?.cancel()
        marketRotateJob = null
        marketPeriodicRollJob?.cancel()
        marketPeriodicRollJob = null
    }

    companion object {
        const val MIN_VIEW_DWELL_MS = 2_000L
        const val MIN_LOW_PRIORITY_COLLAPSE_MS = 1_000L
        const val NON_ACTION_HORIZONTAL_DISMISS_MS = 1_000L
        const val MIN_NOTIFICATION_STANDALONE_DWELL_MS = 6_000L
        const val MAX_NOTIFICATION_AUTO_DISMISS_MS = 15_000L
        const val MARKET_EXPANDED_MIN_COLLAPSE_MS = 15_000L
        const val MARKET_ROTATE_INTERVAL_MS = 4_500L
        const val NEURAL_DOT_BURST_HOLD_MS = 2_200L
        const val COLLAPSE_WAVE_HOLD_MS = 1_050L
        const val RING_GLOW_HOLD_MS = 1_050L
        const val MANUAL_CYCLE_TIMEOUT_MS = 10_000L
        const val MAX_APP_SHORTCUTS = 10

        const val STACK_UPDATE_LIVE_KEY = "raf_capsule_in_app_update"
        const val STACK_STOPWATCH_LIVE_KEY = "raf_capsule_stopwatch"
        private const val STACK_APP_UPDATE = "app_update"

        private const val STACK_MEDIA = "media"
        private const val STACK_TORCH = "torch"
        private const val STACK_HOTSPOT = "hotspot"
        private const val STACK_BLUETOOTH = "bluetooth"
        private const val STACK_VOLUME = "volume"
        private const val STACK_ALARM = "alarm"
        private const val STACK_UNLOCK = "unlock"
        private const val STACK_CHARGING_PEEK = "charging_peek"
        private const val STACK_BATTERY_PEEK = "battery_peek"
        private const val STACK_NOTIF_SUMMARY = "notif_summary"
        private const val STACK_APP_SHORTCUTS = "app_shortcuts"
        private const val STACK_CUSTOM_VIEW = "custom_view"
        private const val STACK_MARKET_TICKER = "market_ticker"
        private const val NOTIF_SUMMARY_REAPPEAR_INTERVAL_MS = 60_000L
        private const val NOTIF_SUMMARY_VISIBLE_DURATION_MS = 3_000L

        // Resting canonical priority order: Call > Notification > Media > LiveActivity > Bluetooth > Other > Volume > MarketTicker > Battery > AppShortcuts > NotifSummary
        private const val PRIORITY_APP_SHORTCUTS = 14
        private const val PRIORITY_CUSTOM_VIEW = 15
        private const val PRIORITY_BATTERY_IDLE = 16
        private const val PRIORITY_MARKET_TICKER = 18
        private const val PRIORITY_PAUSED_MEDIA = 20
        private const val PRIORITY_NOTIF_SUMMARY = 25
        private const val PRIORITY_VOLUME = 30
        private const val PRIORITY_TORCH = 40
        private const val PRIORITY_HOTSPOT = 45
        private const val PRIORITY_CHARGING = 50
        private const val PRIORITY_ALARM = 60
        private const val PRIORITY_UNLOCK = 70
        private const val PRIORITY_BLUETOOTH = 85
        private const val PRIORITY_LIVE_ACTIVITY = 100
        private const val PRIORITY_MEDIA = 110
        private const val PRIORITY_NOTIFICATION = 130
        private const val PRIORITY_CALL = 150
        private const val PRIORITY_FRESH_BURST_BASE = 200
        private const val PRIORITY_MANUAL_PEEK = 300
    }
}
