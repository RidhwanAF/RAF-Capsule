package com.raf.capsuleos.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
import com.raf.capsuleos.domain.repository.CapsuleSettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

private val Context.capsuleDataStore: DataStore<Preferences> by preferencesDataStore(name = "capsule_settings")

/**
 * DataStore-backed implementation of [CapsuleSettingsRepository].
 */
@Singleton
class CapsuleSettingsRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : CapsuleSettingsRepository {

    private val settingsJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override fun observePreferences(): Flow<CapsulePreferences> =
        context.capsuleDataStore.data.map(::readPreferences)

    override suspend fun updatePreferences(transform: (CapsulePreferences) -> CapsulePreferences) {
        context.capsuleDataStore.edit { prefs ->
            val current = readPreferences(prefs)
            val existingCategoriesRaw = prefs[KEY_SHORTCUT_CATEGORIES]
            val existingCategoriesParsed = existingCategoriesRaw?.let(::decodeShortcutCategoriesOrNull)
            val existingCategoriesUnreadable = !existingCategoriesRaw.isNullOrBlank() && existingCategoriesParsed == null
            val updated = transform(current)
            prefs[KEY_BELOW_STATUS_BAR] = updated.belowStatusBar
            prefs[KEY_CAMERA_POSITION] = updated.cameraPosition.name
            prefs[KEY_PADDING_WIDTH_DP] = updated.paddingWidthDp
            prefs[KEY_TOP_ADJUST_DP] = updated.topOffsetAdjustDp
            prefs[KEY_HORIZONTAL_OFFSET_DP] = updated.horizontalOffsetDp
            prefs[KEY_EXPANDED_CONTENT_PADDING_DP] = updated.expandedContentPaddingDp
            prefs[KEY_EXPANDED_CORNER_RADIUS_DP] = updated.expandedCornerRadiusDp
            prefs[KEY_CAMERA_AUTO_DETECTED] = updated.hasAutoDetectedCamera
            prefs[KEY_HORIZONTAL_AUTO_COLLAPSE_MS] = updated.horizontalAutoCollapseDelayMs
            prefs[KEY_AUTO_COLLAPSE_MS] = updated.autoCollapseDelayMs
            prefs[KEY_MEDIA_FOLLOW_GLOBAL_AUTO_COLLAPSE] = updated.mediaFollowGlobalAutoCollapse
            prefs[KEY_MEDIA_AUTO_COLLAPSE_MS] = updated.mediaAutoCollapseDelayMs
            prefs[KEY_SHOW_ON_LOCK_SCREEN] = updated.showOnLockScreen
            prefs[KEY_ENABLE_LANDSCAPE_MODE] = updated.enableLandscapeMode
            prefs[KEY_HIDE_ON_QS_OPEN] = updated.hideOnQsOpen
            prefs[KEY_SUPPRESS_HEADS_UP] = updated.suppressSystemHeadsUp
            prefs[KEY_ENABLE_NEURON_GLOW] = updated.enableNeuronGlow
            prefs[KEY_ENABLE_OUTER_NEURON_GLOW] = updated.enableOuterNeuronGlow
            prefs[KEY_EXPANDED_MEDIA_GLOW_EFFECTS] = updated.expandedMediaGlowEffects
                .joinToString(separator = ",") { it.name }
            prefs[KEY_HORIZONTAL_MEDIA_GLOW_STYLE] = updated.horizontalMediaGlowStyle.name
            prefs[KEY_MEDIA_ANIMATION_COLOR_MODE] = updated.mediaAnimationColorMode.name
            prefs[KEY_KEEP_EXPANDED_MEDIA_GLOW_ALWAYS] = updated.keepExpandedMediaGlowAlways
            prefs[KEY_KEEP_OUTER_MEDIA_GLOW_ALWAYS] = updated.keepOuterMediaGlowAlways
            prefs[KEY_SHOW_BATTERY_ON_RING] = updated.showBatteryOnCameraRing
            prefs[KEY_ENABLE_LEFT_SATELLITE] = updated.enableLeftSatelliteBubble
            prefs[KEY_SATELLITE_POSITION] = updated.satellitePosition.name
            prefs[KEY_SHOW_TORCH_SATELLITE] = updated.showTorchInSatellite
            prefs[KEY_SHOW_HOTSPOT_SATELLITE] = updated.showHotspotInSatellite
            prefs[KEY_SHOW_LIVE_SATELLITE] = updated.showLiveActivityInSatellite
            prefs[KEY_SHOW_AIRPLANE_SATELLITE] = updated.showAirplaneInSatellite
            prefs[KEY_SHOW_DND_SATELLITE] = updated.showDndInSatellite
            prefs[KEY_SHOW_BATTERY_SAVER_SATELLITE] = updated.showBatterySaverInSatellite
            prefs[KEY_SHOW_VPN_SATELLITE] = updated.showVpnInSatellite
            prefs[KEY_SHOW_RINGER_MUTED_SATELLITE] = updated.showRingerMutedInSatellite
            prefs[KEY_SHOW_DATA_SAVER_SATELLITE] = updated.showDataSaverInSatellite
            prefs[KEY_SHOW_UPDATE_SATELLITE] = updated.showUpdateInSatellite
            prefs[KEY_ENABLE_BLUETOOTH_ALERTS] = updated.enableBluetoothAlerts
            prefs[KEY_ENABLE_CALL_AUTO_EXPAND] = updated.enableCallAutoExpand
            prefs[KEY_GLOBAL_DOUBLE_TAP_ACTION] = updated.globalDoubleTapAction.name
            val dtPkg = updated.globalDoubleTapAppPackage
            if (dtPkg.isNullOrBlank()) prefs.remove(KEY_GLOBAL_DOUBLE_TAP_APP) else prefs[KEY_GLOBAL_DOUBLE_TAP_APP] = dtPkg
            prefs[KEY_GLOBAL_LONG_HOLD_ACTION] = updated.globalLongHoldAction.name
            val lhPkg = updated.globalLongHoldAppPackage
            if (lhPkg.isNullOrBlank()) prefs.remove(KEY_GLOBAL_LONG_HOLD_APP) else prefs[KEY_GLOBAL_LONG_HOLD_APP] = lhPkg
            prefs[KEY_CARD_GESTURES] = encodeCardGestures(updated.cardGestures)
            prefs[KEY_APP_THEME_MODE] = updated.appThemeMode.name
            prefs[KEY_USE_DYNAMIC_COLOR] = updated.useDynamicColor
            prefs[KEY_USE_THEMED_APP_ICONS] = updated.useThemedAppIcons
            prefs[KEY_ENABLE_WAVY_MEDIA_SEEKBAR] = updated.enableWavyMediaSeekbar
            prefs[KEY_BT_AUDIO_SYNC_OFFSET_MS] = updated.bluetoothAudioSyncOffsetMs.coerceIn(0, 400)
            prefs[KEY_THROTTLE_SHADERS_BATTERY_SAVER] = updated.throttleShadersOnBatterySaver
            prefs[KEY_MUTED_NOTIFICATION_PACKAGES] = updated.mutedNotificationPackages
                .filter(String::isNotBlank)
                .sorted()
                .joinToString(separator = ",")
            prefs[KEY_NOTIFICATION_APP_RULES] = encodeNotificationRules(updated.notificationAppRules)
            prefs[KEY_ENABLE_LIVE_MARKET_TICKER] = updated.enableLiveMarketTicker
            prefs[KEY_MARKET_HORIZONTAL_DISPLAY_MODE] = updated.marketHorizontalDisplayMode.name
            prefs[KEY_SELECTED_MARKET_SYMBOLS] = updated.selectedMarketSymbols
                .map { BinancePopularSymbols.resolveAlias(it) }
                .filter { BinancePopularSymbols.isValidSymbol(it) }
                .distinct()
                .take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS)
                .joinToString(separator = ",")
            val normalizedCats = updated.shortcutCategories
                .take(MAX_SHORTCUT_CATEGORIES)
                .mapIndexed { idx, cat ->
                    cat.copy(
                        id = cat.id.trim().ifEmpty { "cat_${idx + 1}" },
                        name = cat.name.trim().ifEmpty { "Category ${idx + 1}" },
                        appPackages = cat.appPackages
                            .map { it.trim() }
                            .filter(String::isNotEmpty)
                            .distinct()
                            .take(MAX_SHORTCUT_APPS_PER_CATEGORY),
                    )
                }
            val legacySynced = if (normalizedCats.isNotEmpty()) {
                normalizedCats.first().appPackages
            } else {
                updated.shortcutAppPackages
                    .map { it.trim() }
                    .filter(String::isNotEmpty)
                    .distinct()
                    .take(MAX_SHORTCUT_APPS_PER_CATEGORY)
            }
            prefs[KEY_SHORTCUT_APP_PACKAGES] = legacySynced.joinToString(separator = ",")
            if (normalizedCats.isNotEmpty()) {
                prefs[KEY_SHORTCUT_CATEGORIES] = encodeShortcutCategories(normalizedCats)
            } else if (!existingCategoriesUnreadable) {
                prefs.remove(KEY_SHORTCUT_CATEGORIES)
            }
            prefs[KEY_ENABLE_NOTIFICATION_HISTORY] = updated.enableNotificationHistory
            prefs[KEY_CUSTOM_VIEW_JSON] = encodeCustomView(updated.customView)
            prefs[KEY_AUTO_CHECK_APP_UPDATES] = updated.autoCheckAppUpdates
            prefs[KEY_ANIMATION_STYLE] = updated.animationStyle.name
            prefs[KEY_ANIMATION_SPEED] = updated.animationSpeed.coerceIn(0.4f, 2.0f)
            prefs[KEY_INNER_GLOW_INTENSITY] = updated.innerGlowIntensity.coerceIn(0.3f, 1.5f)
            prefs[KEY_OUTER_GLOW_INTENSITY] = updated.outerGlowIntensity.coerceIn(0.3f, 1.5f)
            prefs[KEY_OUTER_GLOW_SPREAD_DP] = updated.outerGlowSpreadDp.coerceIn(40f, 110f)
            prefs[KEY_DOT_NEURON_DENSITY] = updated.dotNeuronDensity.coerceIn(0f, 1.5f)
            prefs[KEY_ENTER_ANIM_DURATION_MS] = updated.enterAnimationDurationMs.coerceIn(1_000L, 4_000L)
            prefs[KEY_DISMISS_ANIM_DURATION_MS] = updated.dismissAnimationDurationMs.coerceIn(500L, 2_000L)
        }
    }

    private fun readPreferences(prefs: Preferences): CapsulePreferences = CapsulePreferences(
        belowStatusBar = prefs[KEY_BELOW_STATUS_BAR] ?: DEFAULT_PREFS.belowStatusBar,
        cameraPosition = prefs[KEY_CAMERA_POSITION]
            ?.let { raw -> runCatching { CameraAnchorPosition.valueOf(raw) }.getOrNull() }
            ?: DEFAULT_PREFS.cameraPosition,
        paddingWidthDp = prefs[KEY_PADDING_WIDTH_DP] ?: DEFAULT_PREFS.paddingWidthDp,
        topOffsetAdjustDp = prefs[KEY_TOP_ADJUST_DP] ?: DEFAULT_PREFS.topOffsetAdjustDp,
        horizontalOffsetDp = prefs[KEY_HORIZONTAL_OFFSET_DP] ?: DEFAULT_PREFS.horizontalOffsetDp,
        expandedContentPaddingDp = prefs[KEY_EXPANDED_CONTENT_PADDING_DP]
            ?: DEFAULT_PREFS.expandedContentPaddingDp,
        expandedCornerRadiusDp = prefs[KEY_EXPANDED_CORNER_RADIUS_DP]
            ?: DEFAULT_PREFS.expandedCornerRadiusDp,
        hasAutoDetectedCamera = prefs[KEY_CAMERA_AUTO_DETECTED] ?: DEFAULT_PREFS.hasAutoDetectedCamera,
        horizontalAutoCollapseDelayMs = prefs[KEY_HORIZONTAL_AUTO_COLLAPSE_MS]
            ?: DEFAULT_PREFS.horizontalAutoCollapseDelayMs,
        autoCollapseDelayMs = prefs[KEY_AUTO_COLLAPSE_MS] ?: DEFAULT_PREFS.autoCollapseDelayMs,
        mediaFollowGlobalAutoCollapse = prefs[KEY_MEDIA_FOLLOW_GLOBAL_AUTO_COLLAPSE]
            ?: DEFAULT_PREFS.mediaFollowGlobalAutoCollapse,
        mediaAutoCollapseDelayMs = (prefs[KEY_MEDIA_AUTO_COLLAPSE_MS]
            ?: DEFAULT_PREFS.mediaAutoCollapseDelayMs).coerceIn(10_000L, 60_000L),
        showOnLockScreen = prefs[KEY_SHOW_ON_LOCK_SCREEN] ?: DEFAULT_PREFS.showOnLockScreen,
        enableLandscapeMode = prefs[KEY_ENABLE_LANDSCAPE_MODE] ?: DEFAULT_PREFS.enableLandscapeMode,
        hideOnQsOpen = prefs[KEY_HIDE_ON_QS_OPEN] ?: DEFAULT_PREFS.hideOnQsOpen,
        suppressSystemHeadsUp = prefs[KEY_SUPPRESS_HEADS_UP] ?: DEFAULT_PREFS.suppressSystemHeadsUp,
        enableNeuronGlow = prefs[KEY_ENABLE_NEURON_GLOW] ?: DEFAULT_PREFS.enableNeuronGlow,
        enableOuterNeuronGlow = prefs[KEY_ENABLE_OUTER_NEURON_GLOW] ?: DEFAULT_PREFS.enableOuterNeuronGlow,
        expandedMediaGlowEffects = prefs[KEY_EXPANDED_MEDIA_GLOW_EFFECTS]
            ?.let(::decodeExpandedMediaEffects)
            ?: DEFAULT_PREFS.expandedMediaGlowEffects,
        horizontalMediaGlowStyle = prefs[KEY_HORIZONTAL_MEDIA_GLOW_STYLE]
            ?.let { raw -> runCatching { HorizontalMediaGlowStyle.valueOf(raw) }.getOrNull() }
            ?: migrateLegacyHorizontalGlow(prefs[KEY_MEDIA_GLOW_STYLE]),
        mediaAnimationColorMode = prefs[KEY_MEDIA_ANIMATION_COLOR_MODE]
            ?.let { raw -> runCatching { MediaAnimationColorMode.valueOf(raw) }.getOrNull() }
            ?: DEFAULT_PREFS.mediaAnimationColorMode,
        keepExpandedMediaGlowAlways = prefs[KEY_KEEP_EXPANDED_MEDIA_GLOW_ALWAYS]
            ?: DEFAULT_PREFS.keepExpandedMediaGlowAlways,
        keepOuterMediaGlowAlways = prefs[KEY_KEEP_OUTER_MEDIA_GLOW_ALWAYS]
            ?: DEFAULT_PREFS.keepOuterMediaGlowAlways,
        showBatteryOnCameraRing = prefs[KEY_SHOW_BATTERY_ON_RING] ?: DEFAULT_PREFS.showBatteryOnCameraRing,
        enableLeftSatelliteBubble = prefs[KEY_ENABLE_LEFT_SATELLITE] ?: DEFAULT_PREFS.enableLeftSatelliteBubble,
        satellitePosition = prefs[KEY_SATELLITE_POSITION]
            ?.let { raw -> runCatching { SatellitePosition.valueOf(raw) }.getOrNull() }
            ?: DEFAULT_PREFS.satellitePosition,
        showTorchInSatellite = prefs[KEY_SHOW_TORCH_SATELLITE] ?: DEFAULT_PREFS.showTorchInSatellite,
        showHotspotInSatellite = prefs[KEY_SHOW_HOTSPOT_SATELLITE] ?: DEFAULT_PREFS.showHotspotInSatellite,
        showLiveActivityInSatellite = prefs[KEY_SHOW_LIVE_SATELLITE] ?: DEFAULT_PREFS.showLiveActivityInSatellite,
        showAirplaneInSatellite = prefs[KEY_SHOW_AIRPLANE_SATELLITE] ?: DEFAULT_PREFS.showAirplaneInSatellite,
        showDndInSatellite = prefs[KEY_SHOW_DND_SATELLITE] ?: DEFAULT_PREFS.showDndInSatellite,
        showBatterySaverInSatellite = prefs[KEY_SHOW_BATTERY_SAVER_SATELLITE] ?: DEFAULT_PREFS.showBatterySaverInSatellite,
        showVpnInSatellite = prefs[KEY_SHOW_VPN_SATELLITE] ?: DEFAULT_PREFS.showVpnInSatellite,
        showRingerMutedInSatellite = prefs[KEY_SHOW_RINGER_MUTED_SATELLITE] ?: DEFAULT_PREFS.showRingerMutedInSatellite,
        showDataSaverInSatellite = prefs[KEY_SHOW_DATA_SAVER_SATELLITE] ?: DEFAULT_PREFS.showDataSaverInSatellite,
        showUpdateInSatellite = prefs[KEY_SHOW_UPDATE_SATELLITE] ?: DEFAULT_PREFS.showUpdateInSatellite,
        enableBluetoothAlerts = prefs[KEY_ENABLE_BLUETOOTH_ALERTS] ?: DEFAULT_PREFS.enableBluetoothAlerts,
        enableCallAutoExpand = prefs[KEY_ENABLE_CALL_AUTO_EXPAND] ?: DEFAULT_PREFS.enableCallAutoExpand,
        globalDoubleTapAction = prefs[KEY_GLOBAL_DOUBLE_TAP_ACTION]
            ?.let { raw -> runCatching { CapsuleGestureAction.valueOf(raw) }.getOrNull() }
            ?: DEFAULT_PREFS.globalDoubleTapAction,
        globalDoubleTapAppPackage = prefs[KEY_GLOBAL_DOUBLE_TAP_APP],
        globalLongHoldAction = prefs[KEY_GLOBAL_LONG_HOLD_ACTION]
            ?.let { raw -> runCatching { CapsuleGestureAction.valueOf(raw) }.getOrNull() }
            ?: DEFAULT_PREFS.globalLongHoldAction,
        globalLongHoldAppPackage = prefs[KEY_GLOBAL_LONG_HOLD_APP],
        cardGestures = prefs[KEY_CARD_GESTURES]?.let(::decodeCardGestures).orEmpty(),
        appThemeMode = prefs[KEY_APP_THEME_MODE]
            ?.let { raw -> runCatching { AppThemeMode.valueOf(raw) }.getOrNull() }
            ?: DEFAULT_PREFS.appThemeMode,
        useDynamicColor = prefs[KEY_USE_DYNAMIC_COLOR] ?: DEFAULT_PREFS.useDynamicColor,
        useThemedAppIcons = prefs[KEY_USE_THEMED_APP_ICONS] ?: DEFAULT_PREFS.useThemedAppIcons,
        enableWavyMediaSeekbar = prefs[KEY_ENABLE_WAVY_MEDIA_SEEKBAR] ?: DEFAULT_PREFS.enableWavyMediaSeekbar,
        bluetoothAudioSyncOffsetMs = (prefs[KEY_BT_AUDIO_SYNC_OFFSET_MS]
            ?: DEFAULT_PREFS.bluetoothAudioSyncOffsetMs).coerceIn(0, 400),
        throttleShadersOnBatterySaver = prefs[KEY_THROTTLE_SHADERS_BATTERY_SAVER]
            ?: DEFAULT_PREFS.throttleShadersOnBatterySaver,
        mutedNotificationPackages = prefs[KEY_MUTED_NOTIFICATION_PACKAGES]
            ?.split(",")
            ?.mapNotNull { pkg -> pkg.trim().takeIf(String::isNotEmpty) }
            ?.toSet()
            ?: DEFAULT_PREFS.mutedNotificationPackages,
        notificationAppRules = prefs[KEY_NOTIFICATION_APP_RULES]?.let(::decodeNotificationRules).orEmpty(),
        enableLiveMarketTicker = prefs[KEY_ENABLE_LIVE_MARKET_TICKER] ?: DEFAULT_PREFS.enableLiveMarketTicker,
        marketHorizontalDisplayMode = prefs[KEY_MARKET_HORIZONTAL_DISPLAY_MODE]
            ?.let { raw -> runCatching { MarketHorizontalDisplayMode.valueOf(raw) }.getOrNull() }
            ?: DEFAULT_PREFS.marketHorizontalDisplayMode,
        selectedMarketSymbols = prefs[KEY_SELECTED_MARKET_SYMBOLS]
            ?.split(",")
            ?.mapNotNull { sym ->
                BinancePopularSymbols.resolveAlias(sym).takeIf(BinancePopularSymbols::isValidSymbol)
            }
            ?.distinct()
            ?.take(BinancePopularSymbols.MAX_SELECTED_SYMBOLS)
            ?: DEFAULT_PREFS.selectedMarketSymbols,
        shortcutAppPackages = prefs[KEY_SHORTCUT_APP_PACKAGES]
            ?.split(",")
            ?.mapNotNull { pkg -> pkg.trim().takeIf(String::isNotEmpty) }
            ?.distinct()
            ?.take(MAX_SHORTCUT_APPS_PER_CATEGORY)
            ?: DEFAULT_PREFS.shortcutAppPackages,
        shortcutCategories = prefs[KEY_SHORTCUT_CATEGORIES]
            ?.let(::decodeShortcutCategoriesOrNull)
            .orEmpty(),
        enableNotificationHistory = prefs[KEY_ENABLE_NOTIFICATION_HISTORY]
            ?: DEFAULT_PREFS.enableNotificationHistory,
        customView = prefs[KEY_CUSTOM_VIEW_JSON]
            ?.let(::decodeCustomView)
            ?: DEFAULT_PREFS.customView,
        autoCheckAppUpdates = prefs[KEY_AUTO_CHECK_APP_UPDATES] ?: DEFAULT_PREFS.autoCheckAppUpdates,
        animationStyle = prefs[KEY_ANIMATION_STYLE]
            ?.let { raw -> runCatching { CapsuleAnimationStyle.valueOf(raw) }.getOrNull() }
            ?: DEFAULT_PREFS.animationStyle,
        animationSpeed = (prefs[KEY_ANIMATION_SPEED] ?: DEFAULT_PREFS.animationSpeed).coerceIn(0.4f, 2.0f),
        innerGlowIntensity = (prefs[KEY_INNER_GLOW_INTENSITY] ?: DEFAULT_PREFS.innerGlowIntensity).coerceIn(0.3f, 1.5f),
        outerGlowIntensity = (prefs[KEY_OUTER_GLOW_INTENSITY] ?: DEFAULT_PREFS.outerGlowIntensity).coerceIn(0.3f, 1.5f),
        outerGlowSpreadDp = (prefs[KEY_OUTER_GLOW_SPREAD_DP] ?: DEFAULT_PREFS.outerGlowSpreadDp).coerceIn(40f, 110f),
        dotNeuronDensity = (prefs[KEY_DOT_NEURON_DENSITY] ?: DEFAULT_PREFS.dotNeuronDensity).coerceIn(0f, 1.5f),
        enterAnimationDurationMs = (prefs[KEY_ENTER_ANIM_DURATION_MS] ?: DEFAULT_PREFS.enterAnimationDurationMs)
            .coerceIn(1_000L, 4_000L),
        dismissAnimationDurationMs = (prefs[KEY_DISMISS_ANIM_DURATION_MS] ?: DEFAULT_PREFS.dismissAnimationDurationMs)
            .coerceIn(500L, 2_000L),
    )

    private fun encodeNotificationRules(map: Map<String, NotificationRuleMode>): String =
        map.entries
            .filter { it.key.isNotBlank() && it.value != NotificationRuleMode.DEFAULT }
            .joinToString(separator = ";") { (pkg, mode) -> "$pkg=${mode.name}" }

    private fun decodeNotificationRules(raw: String): Map<String, NotificationRuleMode> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val idx = entry.lastIndexOf('=')
            if (idx <= 0) return@mapNotNull null
            val pkg = entry.substring(0, idx).trim()
            val mode = runCatching { NotificationRuleMode.valueOf(entry.substring(idx + 1).trim()) }.getOrNull()
                ?: return@mapNotNull null
            if (pkg.isEmpty()) null else pkg to mode
        }.toMap()
    }

    private fun encodeCardGestures(map: Map<GestureCardTarget, CardGestureConfig>): String =
        map.entries.joinToString(separator = ";") { (target, config) ->
            listOf(
                target.name,
                config.doubleTap.action?.name.orEmpty(),
                config.doubleTap.customAppPackage.orEmpty(),
                config.longHold.action?.name.orEmpty(),
                config.longHold.customAppPackage.orEmpty(),
            ).joinToString(separator = ",")
        }

    private fun decodeCardGestures(raw: String): Map<GestureCardTarget, CardGestureConfig> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split(",")
            if (parts.size < 5) return@mapNotNull null
            val target = runCatching { GestureCardTarget.valueOf(parts[0]) }.getOrNull() ?: return@mapNotNull null
            val dtAction = parts[1].takeIf { it.isNotBlank() }?.let { runCatching { CapsuleGestureAction.valueOf(it) }.getOrNull() }
            val dtPkg = parts[2].takeIf { it.isNotBlank() }
            val lhAction = parts[3].takeIf { it.isNotBlank() }?.let { runCatching { CapsuleGestureAction.valueOf(it) }.getOrNull() }
            val lhPkg = parts[4].takeIf { it.isNotBlank() }
            target to CardGestureConfig(
                doubleTap = GestureActionBinding(action = dtAction, customAppPackage = dtPkg),
                longHold = GestureActionBinding(action = lhAction, customAppPackage = lhPkg),
            )
        }.toMap()
    }

    private fun encodeShortcutCategories(categories: List<AppShortcutCategoryConfig>): String =
        buildJsonArray {
            categories.forEach { cat ->
                add(
                    buildJsonObject {
                        put("id", cat.id)
                        put("name", cat.name)
                        put(
                            "appPackages",
                            buildJsonArray {
                                cat.appPackages.forEach { pkg -> add(JsonPrimitive(pkg)) }
                            },
                        )
                    },
                )
            }
        }.toString()

    private fun decodeShortcutCategoriesOrNull(raw: String): List<AppShortcutCategoryConfig>? {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = settingsJson.parseToJsonElement(raw).jsonArray
            array.take(MAX_SHORTCUT_CATEGORIES).mapIndexedNotNull { idx, elem ->
                val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
                val rawId = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                val rawName = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                val packages = (obj["appPackages"] as? JsonArray)
                    ?.mapNotNull { item -> item.jsonPrimitive.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
                    ?.distinct()
                    ?.take(MAX_SHORTCUT_APPS_PER_CATEGORY)
                    .orEmpty()
                AppShortcutCategoryConfig(
                    id = rawId.ifEmpty { "cat_${idx + 1}" },
                    name = rawName.ifEmpty { "Category ${idx + 1}" },
                    appPackages = packages,
                )
            }
        }.getOrNull()
    }

    private fun encodeCustomView(config: CustomViewConfig): String =
        buildJsonObject {
            put("enabled", config.enabled)
            put("pillIcon", config.pillIcon.name)
            put("pillText", config.pillText)
            put("expandedTitle", config.expandedTitle)
            put("expandedBody", config.expandedBody)
            if (!config.imagePath.isNullOrBlank()) {
                put("imagePath", config.imagePath)
            }
            put(
                "actions",
                buildJsonArray {
                    config.actions.take(CustomViewConfig.MAX_ACTION_BUTTONS).forEach { btn ->
                        add(
                            buildJsonObject {
                                put("id", btn.id)
                                put("label", btn.label)
                                put("actionType", btn.actionType.name)
                                put("targetValue", btn.targetValue)
                            },
                        )
                    }
                },
            )
        }.toString()

    private fun decodeCustomView(raw: String): CustomViewConfig {
        if (raw.isBlank()) return CustomViewConfig()
        return runCatching {
            val obj = settingsJson.parseToJsonElement(raw).jsonObject
            val iconRaw = obj["pillIcon"]?.jsonPrimitive?.contentOrNull
            val actions = (obj["actions"] as? JsonArray)
                ?.take(CustomViewConfig.MAX_ACTION_BUTTONS)
                ?.mapIndexedNotNull { idx, elem ->
                    val btnObj = elem as? JsonObject ?: return@mapIndexedNotNull null
                    val id = btnObj["id"]?.jsonPrimitive?.contentOrNull.orEmpty().trim().ifEmpty { "act_${idx + 1}" }
                    val label = btnObj["label"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val actionTypeRaw = btnObj["actionType"]?.jsonPrimitive?.contentOrNull
                    val targetValue = btnObj["targetValue"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    CustomViewActionButton(
                        id = id,
                        label = label,
                        actionType = actionTypeRaw?.let { runCatching { CustomViewActionType.valueOf(it) }.getOrNull() }
                            ?: CustomViewActionType.OPEN_LINK,
                        targetValue = targetValue,
                    )
                }.orEmpty()
            CustomViewConfig(
                enabled = obj["enabled"]?.jsonPrimitive?.booleanOrNull ?: false,
                pillIcon = iconRaw?.let { runCatching { CustomViewIconKind.valueOf(it) }.getOrNull() }
                    ?: CustomViewIconKind.STAR,
                pillText = obj["pillText"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                expandedTitle = obj["expandedTitle"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                expandedBody = obj["expandedBody"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                imagePath = obj["imagePath"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank),
                actions = actions,
            )
        }.getOrDefault(CustomViewConfig())
    }

    private fun decodeExpandedMediaEffects(raw: String): Set<ExpandedMediaGlowEffect> {
        if (raw.isBlank()) return emptySet()
        return raw.split(",")
            .mapNotNull { token ->
                token.trim().takeIf(String::isNotEmpty)?.let { name ->
                    runCatching { ExpandedMediaGlowEffect.valueOf(name) }.getOrNull()
                }
            }
            .toSet()
    }

    private fun migrateLegacyHorizontalGlow(legacyRaw: String?): HorizontalMediaGlowStyle = when (legacyRaw) {
        "HORIZONTAL_PILL" -> HorizontalMediaGlowStyle.HORIZONTAL_PILL
        "CAMERA_RING" -> HorizontalMediaGlowStyle.CAMERA_RING
        "ALBUM_ART_CARD" -> HorizontalMediaGlowStyle.ALBUM_ART_RING
        else -> DEFAULT_PREFS.horizontalMediaGlowStyle
    }

    private companion object {
        val DEFAULT_PREFS = CapsulePreferences()
        val KEY_BELOW_STATUS_BAR = booleanPreferencesKey("v4_below_status_bar_anchor")
        val KEY_CAMERA_POSITION = stringPreferencesKey("v4_camera_anchor_position")
        val KEY_PADDING_WIDTH_DP = floatPreferencesKey("v4_cutout_padding_width_dp")
        val KEY_TOP_ADJUST_DP = floatPreferencesKey("v4_cutout_top_adjust_dp")
        val KEY_HORIZONTAL_OFFSET_DP = floatPreferencesKey("v4_cutout_horizontal_offset_dp")
        val KEY_EXPANDED_CONTENT_PADDING_DP = floatPreferencesKey("v4_expanded_content_padding_dp")
        val KEY_EXPANDED_CORNER_RADIUS_DP = floatPreferencesKey("v18_expanded_corner_radius_dp")
        val KEY_CAMERA_AUTO_DETECTED = booleanPreferencesKey("v4_camera_auto_detected")
        val KEY_HORIZONTAL_AUTO_COLLAPSE_MS = longPreferencesKey("v10_horizontal_auto_collapse_ms")
        val KEY_AUTO_COLLAPSE_MS = longPreferencesKey("v4_auto_collapse_ms")
        val KEY_MEDIA_FOLLOW_GLOBAL_AUTO_COLLAPSE = booleanPreferencesKey("v11_media_follow_global_auto_collapse")
        val KEY_MEDIA_AUTO_COLLAPSE_MS = longPreferencesKey("v11_media_auto_collapse_ms")
        val KEY_SHOW_ON_LOCK_SCREEN = booleanPreferencesKey("v13_show_on_lock_screen")
        val KEY_ENABLE_LANDSCAPE_MODE = booleanPreferencesKey("v17_enable_landscape_mode")
        val KEY_HIDE_ON_QS_OPEN = booleanPreferencesKey("v9_hide_on_qs_open")
        val KEY_SUPPRESS_HEADS_UP = booleanPreferencesKey("v4_suppress_system_heads_up")
        val KEY_ENABLE_NEURON_GLOW = booleanPreferencesKey("v5_enable_neuron_glow")
        val KEY_ENABLE_OUTER_NEURON_GLOW = booleanPreferencesKey("v11_enable_outer_neuron_glow")
        val KEY_MEDIA_GLOW_STYLE = stringPreferencesKey("v5_media_glow_style")
        val KEY_EXPANDED_MEDIA_GLOW_EFFECTS = stringPreferencesKey("v11_expanded_media_glow_effects")
        val KEY_HORIZONTAL_MEDIA_GLOW_STYLE = stringPreferencesKey("v11_horizontal_media_glow_style")
        val KEY_MEDIA_ANIMATION_COLOR_MODE = stringPreferencesKey("v16_media_animation_color_mode")
        val KEY_KEEP_EXPANDED_MEDIA_GLOW_ALWAYS = booleanPreferencesKey("v7_keep_expanded_media_glow_always")
        val KEY_KEEP_OUTER_MEDIA_GLOW_ALWAYS = booleanPreferencesKey("v12_keep_outer_media_glow_always")
        val KEY_SHOW_BATTERY_ON_RING = booleanPreferencesKey("v5_show_battery_on_ring")
        val KEY_ENABLE_LEFT_SATELLITE = booleanPreferencesKey("v5_enable_left_satellite")
        val KEY_SATELLITE_POSITION = stringPreferencesKey("v15_satellite_position")
        val KEY_SHOW_TORCH_SATELLITE = booleanPreferencesKey("v5_show_torch_satellite")
        val KEY_SHOW_HOTSPOT_SATELLITE = booleanPreferencesKey("v5_show_hotspot_satellite")
        val KEY_SHOW_LIVE_SATELLITE = booleanPreferencesKey("v5_show_live_satellite")
        val KEY_SHOW_AIRPLANE_SATELLITE = booleanPreferencesKey("v12_show_airplane_satellite")
        val KEY_SHOW_DND_SATELLITE = booleanPreferencesKey("v12_show_dnd_satellite")
        val KEY_SHOW_BATTERY_SAVER_SATELLITE = booleanPreferencesKey("v12_show_battery_saver_satellite")
        val KEY_SHOW_VPN_SATELLITE = booleanPreferencesKey("v12_show_vpn_satellite")
        val KEY_SHOW_RINGER_MUTED_SATELLITE = booleanPreferencesKey("v12_show_ringer_muted_satellite")
        val KEY_SHOW_DATA_SAVER_SATELLITE = booleanPreferencesKey("v12_show_data_saver_satellite")
        val KEY_SHOW_UPDATE_SATELLITE = booleanPreferencesKey("v23_show_update_satellite")
        val KEY_ENABLE_BLUETOOTH_ALERTS = booleanPreferencesKey("v5_enable_bluetooth_alerts")
        val KEY_ENABLE_CALL_AUTO_EXPAND = booleanPreferencesKey("v5_enable_call_auto_expand")
        val KEY_GLOBAL_DOUBLE_TAP_ACTION = stringPreferencesKey("v5_global_double_tap_action")
        val KEY_GLOBAL_DOUBLE_TAP_APP = stringPreferencesKey("v5_global_double_tap_app")
        val KEY_GLOBAL_LONG_HOLD_ACTION = stringPreferencesKey("v5_global_long_hold_action")
        val KEY_GLOBAL_LONG_HOLD_APP = stringPreferencesKey("v5_global_long_hold_app")
        val KEY_CARD_GESTURES = stringPreferencesKey("v5_card_gestures")
        val KEY_APP_THEME_MODE = stringPreferencesKey("v6_app_theme_mode")
        val KEY_USE_DYNAMIC_COLOR = booleanPreferencesKey("v6_use_dynamic_color")
        val KEY_USE_THEMED_APP_ICONS = booleanPreferencesKey("v23_use_themed_app_icons")
        val KEY_ENABLE_WAVY_MEDIA_SEEKBAR = booleanPreferencesKey("v19_enable_wavy_media_seekbar")
        val KEY_BT_AUDIO_SYNC_OFFSET_MS = intPreferencesKey("v19_bt_audio_sync_offset_ms")
        val KEY_THROTTLE_SHADERS_BATTERY_SAVER = booleanPreferencesKey("v19_throttle_shaders_battery_saver")
        val KEY_MUTED_NOTIFICATION_PACKAGES = stringPreferencesKey("v19_muted_notification_packages")
        val KEY_NOTIFICATION_APP_RULES = stringPreferencesKey("v20_notification_app_rules")
        val KEY_ENABLE_LIVE_MARKET_TICKER = booleanPreferencesKey("v20_enable_live_market_ticker")
        val KEY_MARKET_HORIZONTAL_DISPLAY_MODE = stringPreferencesKey("v22_market_horizontal_display_mode")
        val KEY_SELECTED_MARKET_SYMBOLS = stringPreferencesKey("v20_selected_market_symbols")
        val KEY_SHORTCUT_APP_PACKAGES = stringPreferencesKey("v20_shortcut_app_packages")
        val KEY_AUTO_CHECK_APP_UPDATES = booleanPreferencesKey("v20_auto_check_app_updates")
        val KEY_ANIMATION_STYLE = stringPreferencesKey("v21_animation_style")
        val KEY_ANIMATION_SPEED = floatPreferencesKey("v21_animation_speed")
        val KEY_INNER_GLOW_INTENSITY = floatPreferencesKey("v21_inner_glow_intensity")
        val KEY_OUTER_GLOW_INTENSITY = floatPreferencesKey("v21_outer_glow_intensity")
        val KEY_OUTER_GLOW_SPREAD_DP = floatPreferencesKey("v21_outer_glow_spread_dp")
        val KEY_DOT_NEURON_DENSITY = floatPreferencesKey("v21_dot_neuron_density")
        val KEY_ENTER_ANIM_DURATION_MS = longPreferencesKey("v21_enter_anim_duration_ms")
        val KEY_DISMISS_ANIM_DURATION_MS = longPreferencesKey("v21_dismiss_anim_duration_ms")
        val KEY_SHORTCUT_CATEGORIES = stringPreferencesKey("v22_shortcut_categories_json")
        val KEY_ENABLE_NOTIFICATION_HISTORY = booleanPreferencesKey("v22_enable_notification_history")
        val KEY_CUSTOM_VIEW_JSON = stringPreferencesKey("v22_custom_view_json")
    }
}
