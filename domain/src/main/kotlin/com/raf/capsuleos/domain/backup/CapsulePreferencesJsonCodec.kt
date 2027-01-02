package com.raf.capsuleos.domain.backup

import com.raf.capsuleos.domain.model.AppShortcutCategoryConfig
import com.raf.capsuleos.domain.model.AppThemeMode
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.CameraAnchorPosition
import com.raf.capsuleos.domain.model.CapsuleAnimationStyle
import com.raf.capsuleos.domain.model.CapsuleGestureAction
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.CardGestureConfig
import com.raf.capsuleos.domain.model.CustomViewActionButton
import com.raf.capsuleos.domain.model.CustomViewActionType
import com.raf.capsuleos.domain.model.CustomViewConfig
import com.raf.capsuleos.domain.model.CustomViewIconKind
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_APPS_PER_CATEGORY
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_CATEGORIES
import com.raf.capsuleos.domain.model.ExpandedMediaGlowEffect
import com.raf.capsuleos.domain.model.GestureActionBinding
import com.raf.capsuleos.domain.model.GestureCardTarget
import com.raf.capsuleos.domain.model.HorizontalMediaGlowStyle
import com.raf.capsuleos.domain.model.MarketHorizontalDisplayMode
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
    const val APP_VERSION = "1.10.0"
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
        showUpdateInSatellite = showUpdateInSatellite,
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
        useThemedAppIcons = useThemedAppIcons,
        enableWavyMediaSeekbar = enableWavyMediaSeekbar,
        bluetoothAudioSyncOffsetMs = bluetoothAudioSyncOffsetMs,
        throttleShadersOnBatterySaver = throttleShadersOnBatterySaver,
        mutedNotificationPackages = mutedNotificationPackages.sorted(),
        notificationAppRules = notificationAppRules.entries.associate { (pkg, rule) -> pkg to rule.name },
        enableLiveMarketTicker = enableLiveMarketTicker,
        marketHorizontalDisplayMode = marketHorizontalDisplayMode.name,
        selectedMarketSymbols = selectedMarketSymbols,
        shortcutAppPackages = shortcutAppPackages,
        shortcutCategories = shortcutCategories.take(MAX_SHORTCUT_CATEGORIES).map { cat ->
            ShortcutCategoryDto(
                id = cat.id,
                name = cat.name,
                appPackages = cat.appPackages.take(MAX_SHORTCUT_APPS_PER_CATEGORY),
            )
        },
        enableNotificationHistory = enableNotificationHistory,
        customView = CustomViewDto(
            enabled = customView.enabled,
            pillIcon = customView.pillIcon.name,
            pillText = customView.pillText,
            expandedTitle = customView.expandedTitle,
            expandedBody = customView.expandedBody,
            imagePath = customView.imagePath,
            actions = customView.actions.take(CustomViewConfig.MAX_ACTION_BUTTONS).map { btn ->
                CustomViewActionDto(
                    id = btn.id,
                    label = btn.label,
                    actionType = btn.actionType.name,
                    targetValue = btn.targetValue,
                )
            },
        ),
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
            .take(MAX_SHORTCUT_APPS_PER_CATEGORY)
        val normalizedCategories = shortcutCategories
            .take(MAX_SHORTCUT_CATEGORIES)
            .mapIndexed { idx, dto ->
                AppShortcutCategoryConfig(
                    id = dto.id.trim().ifEmpty { "cat_${idx + 1}" },
                    name = dto.name.trim().ifEmpty { "Category ${idx + 1}" },
                    appPackages = dto.appPackages
                        .map { it.trim() }
                        .filter(String::isNotEmpty)
                        .distinct()
                        .take(MAX_SHORTCUT_APPS_PER_CATEGORY),
                )
            }
        val normalizedCustomView = CustomViewConfig(
            enabled = customView.enabled,
            pillIcon = enumOrNull<CustomViewIconKind>(customView.pillIcon) ?: CustomViewIconKind.STAR,
            pillText = customView.pillText,
            expandedTitle = customView.expandedTitle,
            expandedBody = customView.expandedBody,
            imagePath = customView.imagePath?.takeIf(String::isNotBlank),
            actions = customView.actions
                .take(CustomViewConfig.MAX_ACTION_BUTTONS)
                .mapIndexed { idx, btn ->
                    CustomViewActionButton(
                        id = btn.id.trim().ifEmpty { "act_${idx + 1}" },
                        label = btn.label,
                        actionType = enumOrNull<CustomViewActionType>(btn.actionType)
                            ?: CustomViewActionType.OPEN_LINK,
                        targetValue = btn.targetValue,
                    )
                },
        )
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
            showUpdateInSatellite = showUpdateInSatellite,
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
            useThemedAppIcons = useThemedAppIcons,
            enableWavyMediaSeekbar = enableWavyMediaSeekbar,
            bluetoothAudioSyncOffsetMs = bluetoothAudioSyncOffsetMs.coerceIn(0, 400),
            throttleShadersOnBatterySaver = throttleShadersOnBatterySaver,
            mutedNotificationPackages = parsedMuted,
            notificationAppRules = parsedRules,
            enableLiveMarketTicker = enableLiveMarketTicker,
            marketHorizontalDisplayMode = enumOrNull<MarketHorizontalDisplayMode>(marketHorizontalDisplayMode) ?: MarketHorizontalDisplayMode.ALWAYS,
            selectedMarketSymbols = normalizedSymbols,
            shortcutAppPackages = normalizedShortcuts,
            shortcutCategories = normalizedCategories,
            enableNotificationHistory = enableNotificationHistory,
            customView = normalizedCustomView,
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
    val showUpdateInSatellite: Boolean = true,
    val enableBluetoothAlerts: Boolean = true,
    val enableCallAutoExpand: Boolean = true,
    val globalDoubleTapAction: String = CapsuleGestureAction.LOCK_SCREEN.name,
    val globalDoubleTapAppPackage: String? = null,
    val globalLongHoldAction: String = CapsuleGestureAction.EXPAND_CARD.name,
    val globalLongHoldAppPackage: String? = null,
    val cardGestures: Map<String, CardGestureDto> = emptyMap(),
    val appThemeMode: String = AppThemeMode.SYSTEM.name,
    val useDynamicColor: Boolean = true,
    val useThemedAppIcons: Boolean = false,
    val enableWavyMediaSeekbar: Boolean = true,
    val bluetoothAudioSyncOffsetMs: Int = 0,
    val throttleShadersOnBatterySaver: Boolean = true,
    val mutedNotificationPackages: List<String> = emptyList(),
    val notificationAppRules: Map<String, String> = emptyMap(),
    val enableLiveMarketTicker: Boolean = false,
    val marketHorizontalDisplayMode: String = MarketHorizontalDisplayMode.ALWAYS.name,
    val selectedMarketSymbols: List<String> = BinancePopularSymbols.DEFAULT_SELECTED_SYMBOLS,
    val shortcutAppPackages: List<String> = emptyList(),
    val shortcutCategories: List<ShortcutCategoryDto> = emptyList(),
    val enableNotificationHistory: Boolean = true,
    val customView: CustomViewDto = CustomViewDto(),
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

@Serializable
private data class ShortcutCategoryDto(
    val id: String = "",
    val name: String = "",
    val appPackages: List<String> = emptyList(),
)

@Serializable
private data class CustomViewActionDto(
    val id: String = "",
    val label: String = "",
    val actionType: String = CustomViewActionType.OPEN_LINK.name,
    val targetValue: String = "",
)

@Serializable
private data class CustomViewDto(
    val enabled: Boolean = false,
    val pillIcon: String = CustomViewIconKind.STAR.name,
    val pillText: String = "",
    val expandedTitle: String = "",
    val expandedBody: String = "",
    val imagePath: String? = null,
    val actions: List<CustomViewActionDto> = emptyList(),
)
