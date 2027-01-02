package com.raf.capsuleos.domain.backup

import com.raf.capsuleos.domain.model.AppThemeMode
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.CameraAnchorPosition
import com.raf.capsuleos.domain.model.CapsuleAnimationStyle
import com.raf.capsuleos.domain.model.CapsuleGestureAction
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.CardGestureConfig
import com.raf.capsuleos.domain.model.ExpandedMediaGlowEffect
import com.raf.capsuleos.domain.model.GestureActionBinding
import com.raf.capsuleos.domain.model.GestureCardTarget
import com.raf.capsuleos.domain.model.HorizontalMediaGlowStyle
import com.raf.capsuleos.domain.model.MediaAnimationColorMode
import com.raf.capsuleos.domain.model.NotificationRuleMode
import com.raf.capsuleos.domain.model.SatellitePosition
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Pure Kotlin JSON backup/restore codec for [CapsulePreferences] used via Android SAF
 * (`CreateDocument` / `OpenDocument`) with zero storage permissions.
 */
object CapsulePreferencesJsonCodec {
    const val CURRENT_SCHEMA_VERSION = 1
    const val APP_VERSION = "1.8.0"
    const val MAX_SHORTCUT_APPS = 10

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Encodes [preferences] into a versioned portable JSON document string. */
    fun encode(
        preferences: CapsulePreferences,
        exportedAtEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val envelope = CapsulePreferencesBackupEnvelope(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            appVersion = APP_VERSION,
            exportedAtEpochMs = exportedAtEpochMs,
            preferences = preferences.toDto(),
        )
        return json.encodeToString(CapsulePreferencesBackupEnvelope.serializer(), envelope)
    }

    /** Decodes and validates a backup JSON string back into [CapsulePreferences]. */
    fun decode(rawJson: String): Result<CapsulePreferences> = runCatching {
        val envelope = json.decodeFromString(CapsulePreferencesBackupEnvelope.serializer(), rawJson)
        require(envelope.schemaVersion in 1..CURRENT_SCHEMA_VERSION) {
            "Unsupported backup schema version: ${envelope.schemaVersion}"
        }
        envelope.preferences.toDomain()
    }

    private fun CapsulePreferences.toDto(): CapsulePreferencesBackupDto = CapsulePreferencesBackupDto(
        belowStatusBar = belowStatusBar,
        cameraPosition = cameraPosition.name,
        paddingWidthDp = paddingWidthDp,
        topOffsetAdjustDp = topOffsetAdjustDp,
        horizontalOffsetDp = horizontalOffsetDp,
        expandedContentPaddingDp = expandedContentPaddingDp,
        expandedCornerRadiusDp = expandedCornerRadiusDp,
        hasAutoDetectedCamera = hasAutoDetectedCamera,
        horizontalAutoCollapseDelayMs = horizontalAutoCollapseDelayMs,
        autoCollapseDelayMs = autoCollapseDelayMs,
        mediaFollowGlobalAutoCollapse = mediaFollowGlobalAutoCollapse,
        mediaAutoCollapseDelayMs = mediaAutoCollapseDelayMs,
        showOnLockScreen = showOnLockScreen,
        enableLandscapeMode = enableLandscapeMode,
        hideOnQsOpen = hideOnQsOpen,
        suppressSystemHeadsUp = suppressSystemHeadsUp,
        enableNeuronGlow = enableNeuronGlow,
        enableOuterNeuronGlow = enableOuterNeuronGlow,
        expandedMediaGlowEffects = expandedMediaGlowEffects.map { it.name }.sorted(),
        horizontalMediaGlowStyle = horizontalMediaGlowStyle.name,
        mediaAnimationColorMode = mediaAnimationColorMode.name,
        keepExpandedMediaGlowAlways = keepExpandedMediaGlowAlways,
        keepOuterMediaGlowAlways = keepOuterMediaGlowAlways,
        showBatteryOnCameraRing = showBatteryOnCameraRing,
        enableLeftSatelliteBubble = enableLeftSatelliteBubble,
        satellitePosition = satellitePosition.name,
        showTorchInSatellite = showTorchInSatellite,
        showHotspotInSatellite = showHotspotInSatellite,
        showLiveActivityInSatellite = showLiveActivityInSatellite,
        showAirplaneInSatellite = showAirplaneInSatellite,
        showDndInSatellite = showDndInSatellite,
        showBatterySaverInSatellite = showBatterySaverInSatellite,
        showVpnInSatellite = showVpnInSatellite,
        showRingerMutedInSatellite = showRingerMutedInSatellite,
        showDataSaverInSatellite = showDataSaverInSatellite,
        enableBluetoothAlerts = enableBluetoothAlerts,
        enableCallAutoExpand = enableCallAutoExpand,
        globalDoubleTapAction = globalDoubleTapAction.name,
        globalDoubleTapAppPackage = globalDoubleTapAppPackage,
        globalLongHoldAction = globalLongHoldAction.name,
        globalLongHoldAppPackage = globalLongHoldAppPackage,
        cardGestures = cardGestures.entries.associate { (target, cfg) ->
            target.name to CardGestureDto(
                doubleTapAction = cfg.doubleTap.action?.name,
                doubleTapAppPackage = cfg.doubleTap.customAppPackage,
                longHoldAction = cfg.longHold.action?.name,
                longHoldAppPackage = cfg.longHold.customAppPackage,
            )
        },
        appThemeMode = appThemeMode.name,
        useDynamicColor = useDynamicColor,
        enableWavyMediaSeekbar = enableWavyMediaSeekbar,
        bluetoothAudioSyncOffsetMs = bluetoothAudioSyncOffsetMs,
        throttleShadersOnBatterySaver = throttleShadersOnBatterySaver,
        mutedNotificationPackages = mutedNotificationPackages.sorted(),
        notificationAppRules = notificationAppRules.entries.associate { (pkg, rule) -> pkg to rule.name },
        enableLiveMarketTicker = enableLiveMarketTicker,
        selectedMarketSymbols = selectedMarketSymbols,
        shortcutAppPackages = shortcutAppPackages,
        autoCheckAppUpdates = autoCheckAppUpdates,
        animationStyle = animationStyle.name,
        animationSpeed = animationSpeed.coerceIn(0.4f, 2.0f),
        innerGlowIntensity = innerGlowIntensity.coerceIn(0.3f, 1.5f),
        outerGlowIntensity = outerGlowIntensity.coerceIn(0.3f, 1.5f),
        outerGlowSpreadDp = outerGlowSpreadDp.coerceIn(40f, 110f),
        dotNeuronDensity = dotNeuronDensity.coerceIn(0f, 1.5f),
        enterAnimationDurationMs = enterAnimationDurationMs.coerceIn(1_000L, 4_000L),
        dismissAnimationDurationMs = dismissAnimationDurationMs.coerceIn(500L, 2_000L),
    )

    private fun CapsulePreferencesBackupDto.toDomain(): CapsulePreferences {
        val defaults = CapsulePreferences()
        val parsedRules = notificationAppRules.mapNotNull { (pkg, raw) ->
            val mode = enumOrNull<NotificationRuleMode>(raw)
            if (pkg.isNotBlank() && mode != null) pkg to mode else null
        }.toMap()
        val parsedMuted = mutedNotificationPackages.filter { it.isNotBlank() }.toSet()
        val normalizedSymbols = selectedMarketSymbols
            .map { BinancePopularSymbols.resolveAlias(it) }
            .filter { BinancePopularSymbols.isValidSymbol(it) }
            .distinct()
            .take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS)
        val normalizedShortcuts = shortcutAppPackages
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_SHORTCUT_APPS)
        return CapsulePreferences(
            belowStatusBar = belowStatusBar,
            cameraPosition = enumOrNull<CameraAnchorPosition>(cameraPosition) ?: defaults.cameraPosition,
            paddingWidthDp = paddingWidthDp.coerceIn(0f, 36f),
            topOffsetAdjustDp = topOffsetAdjustDp.coerceIn(-24f, 32f),
            horizontalOffsetDp = horizontalOffsetDp.coerceIn(-120f, 120f),
            expandedContentPaddingDp = expandedContentPaddingDp.coerceIn(10f, 36f),
            expandedCornerRadiusDp = expandedCornerRadiusDp.coerceIn(0f, 56f),
            hasAutoDetectedCamera = hasAutoDetectedCamera,
            horizontalAutoCollapseDelayMs = horizontalAutoCollapseDelayMs.coerceIn(1_500L, 30_000L),
            autoCollapseDelayMs = autoCollapseDelayMs.coerceIn(1_500L, 30_000L),
            mediaFollowGlobalAutoCollapse = mediaFollowGlobalAutoCollapse,
            mediaAutoCollapseDelayMs = mediaAutoCollapseDelayMs.coerceIn(10_000L, 60_000L),
            showOnLockScreen = showOnLockScreen,
            enableLandscapeMode = enableLandscapeMode,
            hideOnQsOpen = hideOnQsOpen,
            suppressSystemHeadsUp = suppressSystemHeadsUp,
            enableNeuronGlow = enableNeuronGlow,
            enableOuterNeuronGlow = enableOuterNeuronGlow,
            expandedMediaGlowEffects = expandedMediaGlowEffects
                .mapNotNull { enumOrNull<ExpandedMediaGlowEffect>(it) }
                .toSet(),
            horizontalMediaGlowStyle = enumOrNull<HorizontalMediaGlowStyle>(horizontalMediaGlowStyle)
                ?: defaults.horizontalMediaGlowStyle,
            mediaAnimationColorMode = enumOrNull<MediaAnimationColorMode>(mediaAnimationColorMode)
                ?: defaults.mediaAnimationColorMode,
            keepExpandedMediaGlowAlways = keepExpandedMediaGlowAlways,
            keepOuterMediaGlowAlways = keepOuterMediaGlowAlways,
            showBatteryOnCameraRing = showBatteryOnCameraRing,
            enableLeftSatelliteBubble = enableLeftSatelliteBubble,
            satellitePosition = enumOrNull<SatellitePosition>(satellitePosition) ?: defaults.satellitePosition,
            showTorchInSatellite = showTorchInSatellite,
            showHotspotInSatellite = showHotspotInSatellite,
            showLiveActivityInSatellite = showLiveActivityInSatellite,
            showAirplaneInSatellite = showAirplaneInSatellite,
            showDndInSatellite = showDndInSatellite,
            showBatterySaverInSatellite = showBatterySaverInSatellite,
            showVpnInSatellite = showVpnInSatellite,
            showRingerMutedInSatellite = showRingerMutedInSatellite,
            showDataSaverInSatellite = showDataSaverInSatellite,
            enableBluetoothAlerts = enableBluetoothAlerts,
            enableCallAutoExpand = enableCallAutoExpand,
            globalDoubleTapAction = enumOrNull<CapsuleGestureAction>(globalDoubleTapAction)
                ?: defaults.globalDoubleTapAction,
            globalDoubleTapAppPackage = globalDoubleTapAppPackage?.takeIf { it.isNotBlank() },
            globalLongHoldAction = enumOrNull<CapsuleGestureAction>(globalLongHoldAction)
                ?: defaults.globalLongHoldAction,
            globalLongHoldAppPackage = globalLongHoldAppPackage?.takeIf { it.isNotBlank() },
            cardGestures = cardGestures.mapNotNull { (rawTarget, dto) ->
                val target = enumOrNull<GestureCardTarget>(rawTarget) ?: return@mapNotNull null
                target to CardGestureConfig(
                    doubleTap = GestureActionBinding(
                        action = dto.doubleTapAction?.let { enumOrNull<CapsuleGestureAction>(it) },
                        customAppPackage = dto.doubleTapAppPackage?.takeIf { it.isNotBlank() },
                    ),
                    longHold = GestureActionBinding(
                        action = dto.longHoldAction?.let { enumOrNull<CapsuleGestureAction>(it) },
                        customAppPackage = dto.longHoldAppPackage?.takeIf { it.isNotBlank() },
                    ),
                )
            }.toMap(),
            appThemeMode = enumOrNull<AppThemeMode>(appThemeMode) ?: defaults.appThemeMode,
            useDynamicColor = useDynamicColor,
            enableWavyMediaSeekbar = enableWavyMediaSeekbar,
            bluetoothAudioSyncOffsetMs = bluetoothAudioSyncOffsetMs.coerceIn(0, 400),
            throttleShadersOnBatterySaver = throttleShadersOnBatterySaver,
            mutedNotificationPackages = parsedMuted,
            notificationAppRules = parsedRules,
            enableLiveMarketTicker = enableLiveMarketTicker,
            selectedMarketSymbols = normalizedSymbols,
            shortcutAppPackages = normalizedShortcuts,
            autoCheckAppUpdates = autoCheckAppUpdates,
            animationStyle = enumOrNull<CapsuleAnimationStyle>(animationStyle) ?: defaults.animationStyle,
            animationSpeed = animationSpeed.coerceIn(0.4f, 2.0f),
            innerGlowIntensity = innerGlowIntensity.coerceIn(0.3f, 1.5f),
            outerGlowIntensity = outerGlowIntensity.coerceIn(0.3f, 1.5f),
            outerGlowSpreadDp = outerGlowSpreadDp.coerceIn(40f, 110f),
            dotNeuronDensity = dotNeuronDensity.coerceIn(0f, 1.5f),
            enterAnimationDurationMs = enterAnimationDurationMs.coerceIn(1_000L, 4_000L),
            dismissAnimationDurationMs = dismissAnimationDurationMs.coerceIn(500L, 2_000L),
        )
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
        enumValues<T>().firstOrNull { it.name == name }
}

@Serializable
private data class CapsulePreferencesBackupEnvelope(
    val schemaVersion: Int = CapsulePreferencesJsonCodec.CURRENT_SCHEMA_VERSION,
    val appVersion: String = CapsulePreferencesJsonCodec.APP_VERSION,
    val exportedAtEpochMs: Long = 0L,
    val preferences: CapsulePreferencesBackupDto = CapsulePreferencesBackupDto(),
)

@Serializable
private data class CardGestureDto(
    val doubleTapAction: String? = null,
    val doubleTapAppPackage: String? = null,
    val longHoldAction: String? = null,
    val longHoldAppPackage: String? = null,
)

@Serializable
private data class CapsulePreferencesBackupDto(
    val belowStatusBar: Boolean = false,
    val cameraPosition: String = CameraAnchorPosition.CENTER.name,
    val paddingWidthDp: Float = 12f,
    val topOffsetAdjustDp: Float = 0f,
    val horizontalOffsetDp: Float = 0f,
    val expandedContentPaddingDp: Float = 18f,
    val expandedCornerRadiusDp: Float = 0f,
    val hasAutoDetectedCamera: Boolean = false,
    val horizontalAutoCollapseDelayMs: Long = 6000L,
    val autoCollapseDelayMs: Long = 4000L,
    val mediaFollowGlobalAutoCollapse: Boolean = true,
    val mediaAutoCollapseDelayMs: Long = 15000L,
    val showOnLockScreen: Boolean = true,
    val enableLandscapeMode: Boolean = true,
    val hideOnQsOpen: Boolean = true,
    val suppressSystemHeadsUp: Boolean = true,
    val enableNeuronGlow: Boolean = true,
    val enableOuterNeuronGlow: Boolean = true,
    val expandedMediaGlowEffects: List<String> = emptyList(),
    val horizontalMediaGlowStyle: String = HorizontalMediaGlowStyle.OFF.name,
    val mediaAnimationColorMode: String = MediaAnimationColorMode.ALBUM_COLOR.name,
    val keepExpandedMediaGlowAlways: Boolean = true,
    val keepOuterMediaGlowAlways: Boolean = true,
    val showBatteryOnCameraRing: Boolean = true,
    val enableLeftSatelliteBubble: Boolean = true,
    val satellitePosition: String = SatellitePosition.LEFT.name,
    val showTorchInSatellite: Boolean = true,
    val showHotspotInSatellite: Boolean = true,
    val showLiveActivityInSatellite: Boolean = true,
    val showAirplaneInSatellite: Boolean = true,
    val showDndInSatellite: Boolean = true,
    val showBatterySaverInSatellite: Boolean = true,
    val showVpnInSatellite: Boolean = true,
    val showRingerMutedInSatellite: Boolean = true,
    val showDataSaverInSatellite: Boolean = true,
    val enableBluetoothAlerts: Boolean = true,
    val enableCallAutoExpand: Boolean = true,
    val globalDoubleTapAction: String = CapsuleGestureAction.LOCK_SCREEN.name,
    val globalDoubleTapAppPackage: String? = null,
    val globalLongHoldAction: String = CapsuleGestureAction.EXPAND_CARD.name,
    val globalLongHoldAppPackage: String? = null,
    val cardGestures: Map<String, CardGestureDto> = emptyMap(),
    val appThemeMode: String = AppThemeMode.SYSTEM.name,
    val useDynamicColor: Boolean = true,
    val enableWavyMediaSeekbar: Boolean = true,
    val bluetoothAudioSyncOffsetMs: Int = 0,
    val throttleShadersOnBatterySaver: Boolean = true,
    val mutedNotificationPackages: List<String> = emptyList(),
    val notificationAppRules: Map<String, String> = emptyMap(),
    val enableLiveMarketTicker: Boolean = false,
    val selectedMarketSymbols: List<String> = BinancePopularSymbols.DEFAULT_SELECTED_SYMBOLS,
    val shortcutAppPackages: List<String> = emptyList(),
    val autoCheckAppUpdates: Boolean = true,
    val animationStyle: String = CapsuleAnimationStyle.GEMINI_FLOW.name,
    val animationSpeed: Float = 1.0f,
    val innerGlowIntensity: Float = 1.0f,
    val outerGlowIntensity: Float = 1.0f,
    val outerGlowSpreadDp: Float = 72f,
    val dotNeuronDensity: Float = 1.0f,
    val enterAnimationDurationMs: Long = 2_200L,
    val dismissAnimationDurationMs: Long = 1_050L,
)
