package com.raf.capsuleos.presentation.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Distinct customization domains that can be expanded inline or opened in their own separate screen.
 */
@Serializable
enum class CustomizationSection {
    CAMERA_POSITION,
    BEHAVIOR_LAYOUT,
    INDICATORS_MEDIA,
    GESTURES_ACTIONS,
}

/**
 * Type-safe Navigation 3 destination keys for RAF Capsule OS.
 */
@Serializable
sealed interface CapsuleRoute : NavKey {

    /** Home dashboard with Setup card, separated expandable Capsule Configuration categories, and quick tests. */
    @Serializable
    data object Setup : CapsuleRoute

    /** Dedicated Camera Position & Cutout calibration screen. */
    @Serializable
    data object CameraPosition : CapsuleRoute

    /** Dedicated Capsule Behavior & Layout screen. */
    @Serializable
    data object BehaviorLayout : CapsuleRoute

    /** Dedicated Indicators, Left Status Bubble & Media Glow screen. */
    @Serializable
    data object IndicatorsMedia : CapsuleRoute

    /** Dedicated Global & Per-Card Gestures and Actions screen. */
    @Serializable
    data object GesturesActions : CapsuleRoute

    /** Isolated interactive sandbox screen for testing all capsule gestures and cards safely. */
    @Serializable
    data object Simulation : CapsuleRoute

    /** Dedicated full-screen Permissions, Shizuku, ADB & OEM Compatibility setup hub. */
    @Serializable
    data object Permissions : CapsuleRoute

    /** App-level Theme (System/Light/Dark, Dynamic Color / M3 Expressive Monochrome) and System-Synced Language screen. */
    @Serializable
    data object AppSettings : CapsuleRoute

    /** Dedicated Per-App Notification Auto-Expand, Compact-Only, and Mute rules screen. */
    @Serializable
    data object NotificationRules : CapsuleRoute

    /** Dedicated Live Binance Market Ticker configuration screen (default OFF, max 10 symbols). */
    @Serializable
    data object MarketTickerSettings : CapsuleRoute

    /** Dedicated App Shortcuts customization screen (max 10 apps rendered in 2 rows). */
    @Serializable
    data object AppShortcutsSettings : CapsuleRoute

    /** Dedicated Animation Studio screen for entering/dismissing neuron & outer aura customization. */
    @Serializable
    data object AnimationStudio : CapsuleRoute

    /** Dedicated 24-hour searchable local Notification History screen. */
    @Serializable
    data object NotificationHistory : CapsuleRoute

    /** Dedicated single-slot Custom View customization screen (pill icon/text, banner, body, actions). */
    @Serializable
    data object CustomViewSettings : CapsuleRoute
}

/** Intent extra key carrying a deep-link destination key for [CapsuleNavHost]. */
const val CAPSULE_EXTRA_START_ROUTE = "com.raf.capsuleos.extra.START_ROUTE"

/** Deep-link destination key opening [CapsuleRoute.AppShortcutsSettings]. */
const val CAPSULE_ROUTE_APP_SHORTCUTS = "app_shortcuts_settings"

/** Resolves an intent extra route key into its typed [CapsuleRoute], or null if unknown. */
fun resolveStartCapsuleRoute(routeKey: String?): CapsuleRoute? = when (routeKey) {
    CAPSULE_ROUTE_APP_SHORTCUTS -> CapsuleRoute.AppShortcutsSettings
    else -> null
}
