package com.raf.capsuleos.presentation.setup

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raf.capsuleos.domain.model.AppUpdateInfo
import com.raf.capsuleos.domain.model.AppUpdateState
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.CapsuleAnimationStyle
import com.raf.capsuleos.domain.model.MarketHorizontalDisplayMode
import com.raf.capsuleos.domain.model.NotificationRuleMode
import com.raf.capsuleos.presentation.R
import com.raf.capsuleos.presentation.common.CapsuleTactileButton
import com.raf.capsuleos.presentation.common.CapsuleTactileIconButton
import com.raf.capsuleos.presentation.common.CapsuleTactileTextButton
import com.raf.capsuleos.presentation.common.HelpGuideItem
import com.raf.capsuleos.presentation.common.MenuHelpActionButton
import com.raf.capsuleos.presentation.common.ScrollShadowViewport
import com.raf.capsuleos.presentation.common.rememberIsScrolled
import com.raf.capsuleos.presentation.common.tactilePress
import com.raf.capsuleos.presentation.navigation.CustomizationSection
import com.raf.capsuleos.presentation.setup.components.QuickTestTriggersCard
import com.raf.capsuleos.presentation.setup.components.SetupCategoryCard
import java.util.Locale

private val MAIN_MENU_MAX_WIDTH = 1040.dp

/**
 * Home dashboard separating Setup & Permissions from arrow-only Pro Feature & Capsule Configuration
 * navigation cards (matching the Pro Features design and navigating directly to dedicated
 * detail/preview screens), with a smooth top scroll-edge shadow gradient.
 */
@Composable
fun SetupContent(
    modifier: Modifier = Modifier,
    uiState: SetupUiState,
    updateState: AppUpdateState = AppUpdateState.Idle,
    notificationHistoryCount: Int = 0,
    adbCommand: String,
    snackbarHostState: SnackbarHostState,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onGrantAccessibility: () -> Unit,
    onGrantNotificationListener: () -> Unit,
    onGrantWriteSettings: () -> Unit,
    onGrantDndPolicyAccess: () -> Unit,
    onGrantBluetoothPermission: () -> Unit = {},
    onGrantLocationPermission: () -> Unit = {},
    onCopyAdbCommand: () -> Unit,
    onToggleStartPause: () -> Unit,
    onOpenCustomizationSection: (CustomizationSection) -> Unit,
    onOpenSimulation: () -> Unit,
    onOpenPermissions: () -> Unit = {},
    onOpenAppSettings: () -> Unit,
    onOpenNotificationRules: () -> Unit = {},
    onOpenMarketTickerSettings: () -> Unit = {},
    onOpenAppShortcutsSettings: () -> Unit = {},
    onOpenAnimationStudio: () -> Unit = {},
    onOpenNotificationHistory: () -> Unit = {},
    onOpenCustomViewSettings: () -> Unit = {},
    onStartUpdateDownload: (AppUpdateInfo) -> Unit = {},
    onInstallUpdate: (String) -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    onTestVolume: () -> Unit,
    onTestAlarm: () -> Unit,
    onTestUnlock: () -> Unit,
    onTestNotification: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val scrollState = rememberScrollState()
    val sharedSettingsModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = "nav_app_settings_container"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
            )
        }
    } else {
        Modifier
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stringResource(R.string.title_setup_screen),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.msg_setup_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    MenuHelpActionButton(
                        title = stringResource(R.string.title_setup_screen),
                        summary = stringResource(R.string.help_setup_summary),
                        items = listOf(
                            HelpGuideItem(
                                title = stringResource(R.string.help_setup_item_overlay_title),
                                description = stringResource(R.string.help_setup_item_overlay_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_setup_item_pro_title),
                                description = stringResource(R.string.help_setup_item_pro_desc),
                            ),
                            HelpGuideItem(
                                title = stringResource(R.string.help_setup_item_config_title),
                                description = stringResource(R.string.help_setup_item_config_desc),
                            ),
                        ),
                    )
                    CapsuleTactileIconButton(
                        onClick = onOpenAppSettings,
                        modifier = sharedSettingsModifier,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.desc_open_app_settings),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        val mainCardModifier = Modifier
            .widthIn(max = MAIN_MENU_MAX_WIDTH)
            .fillMaxWidth()

        ScrollShadowViewport(
            isScrolled = rememberIsScrolled(scrollState),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(
                        start = innerPadding.calculateStartPadding(layoutDirection) + 20.dp,
                        end = innerPadding.calculateEndPadding(layoutDirection) + 20.dp,
                        top = 12.dp,
                        bottom = innerPadding.calculateBottomPadding() + 20.dp,
                    ),
            ) {
                if (updateState is AppUpdateState.Available || updateState is AppUpdateState.ReadyToInstall) {
                    val versionName = when (updateState) {
                        is AppUpdateState.Available -> updateState.info.versionName
                        is AppUpdateState.ReadyToInstall -> updateState.info.versionName
                    }
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = mainCardModifier,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.title_update_available, versionName),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = if (updateState is AppUpdateState.ReadyToInstall) {
                                        stringResource(R.string.msg_update_ready_install)
                                    } else {
                                        stringResource(R.string.msg_update_overlay_download_note)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            CapsuleTactileTextButton(onClick = onDismissUpdate) {
                                Text(stringResource(R.string.action_dismiss))
                            }
                            CapsuleTactileButton(onClick = {
                                if (updateState is AppUpdateState.Available) {
                                    onStartUpdateDownload(updateState.info)
                                } else if (updateState is AppUpdateState.ReadyToInstall) {
                                    onInstallUpdate(updateState.apkFilePath)
                                }
                            }) {
                                Text(
                                    text = stringResource(
                                        if (updateState is AppUpdateState.ReadyToInstall) {
                                            R.string.action_install
                                        } else {
                                            R.string.action_download
                                        },
                                    ),
                                )
                            }
                        }
                    }
                }

                SetupCategoryCard(
                    uiState = uiState,
                    adbCommand = adbCommand,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    onGrantAccessibility = onGrantAccessibility,
                    onGrantNotificationListener = onGrantNotificationListener,
                    onGrantWriteSettings = onGrantWriteSettings,
                    onGrantDndPolicyAccess = onGrantDndPolicyAccess,
                    onGrantBluetoothPermission = onGrantBluetoothPermission,
                    onGrantLocationPermission = onGrantLocationPermission,
                    onCopyAdbCommand = onCopyAdbCommand,
                    onToggleStartPause = onToggleStartPause,
                    onOpenSimulation = onOpenSimulation,
                    onOpenPermissions = onOpenPermissions,
                    modifier = mainCardModifier,
                )

                Text(
                    text = stringResource(R.string.title_pro_features_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = mainCardModifier.padding(start = 4.dp, top = 4.dp),
                )

                val prefs = uiState.preferences
                val vipCount = prefs.notificationAppRules.values.count { it == NotificationRuleMode.VIP_AUTO_EXPAND }
                val mutedCount = (prefs.notificationAppRules.filterValues { it == NotificationRuleMode.MUTED }.keys +
                    prefs.mutedNotificationPackages).size
                val marketBadge = if (prefs.enableLiveMarketTicker) {
                    val countPart = "${prefs.selectedMarketSymbols.size}/${BinancePopularSymbols.MAX_SELECTED_SYMBOLS}"
                    val schedulePart = when (prefs.marketHorizontalDisplayMode) {
                        MarketHorizontalDisplayMode.ALWAYS -> null
                        MarketHorizontalDisplayMode.EVERY_10_SECONDS -> "10s"
                        MarketHorizontalDisplayMode.EVERY_15_SECONDS -> "15s"
                        MarketHorizontalDisplayMode.EVERY_30_SECONDS -> "30s"
                        MarketHorizontalDisplayMode.EVERY_1_MINUTE -> "1m"
                    }
                    if (schedulePart != null) "$countPart · $schedulePart" else countPart
                } else {
                    stringResource(R.string.label_off)
                }

                val defaultCatLabel = stringResource(R.string.label_shortcut_category_default, 1)
                val effectiveShortcutCats = prefs.effectiveShortcutCategories(defaultCatLabel)
                val totalShortcutApps = effectiveShortcutCats.sumOf { it.appPackages.size }
                val shortcutsBadge = if (effectiveShortcutCats.size > 1) {
                    "$totalShortcutApps · ${effectiveShortcutCats.size}"
                } else {
                    "$totalShortcutApps/10"
                }

                val historyBadge = if (prefs.enableNotificationHistory) {
                    "24h · $notificationHistoryCount"
                } else {
                    stringResource(R.string.label_off)
                }
                val customViewBadge = if (prefs.customView.enabled) {
                    prefs.customView.pillText.ifBlank { stringResource(R.string.label_active) }
                } else {
                    stringResource(R.string.label_off)
                }

                HomeNavCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.title_notification_rules),
                    subtitle = stringResource(R.string.msg_notification_rules_desc),
                    badge = "$vipCount VIP · $mutedCount",
                    onClick = onOpenNotificationRules,
                    modifier = mainCardModifier.sharedKeyModifier(
                        key = "nav_pro_notification_rules",
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )
                HomeNavCard(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.title_notification_history),
                    subtitle = stringResource(R.string.msg_history_short_desc),
                    badge = historyBadge,
                    onClick = onOpenNotificationHistory,
                    modifier = mainCardModifier.sharedKeyModifier(
                        key = "nav_pro_notification_history",
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )
                HomeNavCard(
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    title = stringResource(R.string.title_market_ticker),
                    subtitle = stringResource(R.string.msg_market_ws_short),
                    badge = marketBadge,
                    onClick = onOpenMarketTickerSettings,
                    modifier = mainCardModifier.sharedKeyModifier(
                        key = "nav_pro_market_ticker",
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )
                HomeNavCard(
                    icon = Icons.Rounded.Apps,
                    title = stringResource(R.string.title_app_shortcuts_settings),
                    subtitle = stringResource(R.string.msg_shortcuts_short_desc),
                    badge = shortcutsBadge,
                    onClick = onOpenAppShortcutsSettings,
                    modifier = mainCardModifier.sharedKeyModifier(
                        key = "nav_pro_app_shortcuts",
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )
                HomeNavCard(
                    icon = Icons.Rounded.DashboardCustomize,
                    title = stringResource(R.string.title_custom_view),
                    subtitle = stringResource(R.string.msg_custom_view_short_desc),
                    badge = customViewBadge,
                    onClick = onOpenCustomViewSettings,
                    modifier = mainCardModifier.sharedKeyModifier(
                        key = "nav_pro_custom_view",
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )

                val animStyleLabel = when (prefs.animationStyle) {
                    CapsuleAnimationStyle.GEMINI_FLOW -> stringResource(R.string.label_anim_style_gemini_short)
                    CapsuleAnimationStyle.AURORA_SOFT -> stringResource(R.string.label_anim_style_aurora_short)
                    CapsuleAnimationStyle.STARLIGHT_DOTS -> stringResource(R.string.label_anim_style_starlight_short)
                    CapsuleAnimationStyle.MINIMAL_EDGE -> stringResource(R.string.label_anim_style_minimal_short)
                }
                val animBadge = "$animStyleLabel · ${String.format(Locale.US, "%.1f×", prefs.animationSpeed)}"
                HomeNavCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = stringResource(R.string.title_animation_studio),
                    subtitle = stringResource(R.string.msg_animation_studio_short_desc),
                    badge = animBadge,
                    onClick = onOpenAnimationStudio,
                    modifier = mainCardModifier.sharedKeyModifier(
                        key = "nav_animation_studio",
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )

                Text(
                    text = stringResource(R.string.title_capsule_config_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = mainCardModifier.padding(start = 4.dp, top = 4.dp),
                )

                HomeNavCard(
                    icon = Icons.Rounded.MyLocation,
                    title = stringResource(R.string.title_camera_position_category),
                    subtitle = stringResource(R.string.msg_customization_subtitle),
                    badge = null,
                    onClick = { onOpenCustomizationSection(CustomizationSection.CAMERA_POSITION) },
                    modifier = mainCardModifier.sectionSharedModifier(
                        section = CustomizationSection.CAMERA_POSITION,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )
                HomeNavCard(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.title_behavior_category),
                    subtitle = stringResource(R.string.msg_behavior_subtitle),
                    badge = null,
                    onClick = { onOpenCustomizationSection(CustomizationSection.BEHAVIOR_LAYOUT) },
                    modifier = mainCardModifier.sectionSharedModifier(
                        section = CustomizationSection.BEHAVIOR_LAYOUT,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )
                HomeNavCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = stringResource(R.string.title_indicators_media_category),
                    subtitle = stringResource(R.string.msg_indicators_subtitle),
                    badge = null,
                    onClick = { onOpenCustomizationSection(CustomizationSection.INDICATORS_MEDIA) },
                    modifier = mainCardModifier.sectionSharedModifier(
                        section = CustomizationSection.INDICATORS_MEDIA,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )
                HomeNavCard(
                    icon = Icons.Rounded.Gesture,
                    title = stringResource(R.string.title_gestures_category),
                    subtitle = stringResource(R.string.msg_gestures_subtitle),
                    badge = null,
                    onClick = { onOpenCustomizationSection(CustomizationSection.GESTURES_ACTIONS) },
                    modifier = mainCardModifier.sectionSharedModifier(
                        section = CustomizationSection.GESTURES_ACTIONS,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    ),
                )

                QuickTestTriggersCard(
                    isServiceRunning = uiState.isCapsuleRunning,
                    onTestVolume = onTestVolume,
                    onTestAlarm = onTestAlarm,
                    onTestUnlock = onTestUnlock,
                    onTestNotification = onTestNotification,
                    modifier = mainCardModifier,
                )
            }
        }
    }
}

@Composable
private fun HomeNavCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.98f,
            )
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!badge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Modifier.sharedKeyModifier(
    key: String,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
): Modifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
    with(sharedTransitionScope) {
        this@sharedKeyModifier.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.84f, stiffness = 360f) },
        )
    }
} else {
    this
}

@Composable
private fun Modifier.sectionSharedModifier(
    section: CustomizationSection,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
): Modifier = sharedKeyModifier(
    key = "nav_section_${section.name}",
    sharedTransitionScope = sharedTransitionScope,
    animatedVisibilityScope = animatedVisibilityScope,
)
