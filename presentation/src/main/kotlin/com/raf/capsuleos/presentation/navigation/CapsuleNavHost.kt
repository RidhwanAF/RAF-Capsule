package com.raf.capsuleos.presentation.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.raf.capsuleos.presentation.appsettings.AppSettingsScreen
import com.raf.capsuleos.presentation.customization.AnimationCustomizationScreen
import com.raf.capsuleos.presentation.customization.CustomizationScreen
import com.raf.capsuleos.presentation.permissions.PermissionsScreen
import com.raf.capsuleos.presentation.profeatures.AppShortcutsSettingsScreen
import com.raf.capsuleos.presentation.profeatures.CustomViewSettingsScreen
import com.raf.capsuleos.presentation.profeatures.NotificationHistoryScreen
import com.raf.capsuleos.presentation.profeatures.MarketTickerSettingsScreen
import com.raf.capsuleos.presentation.profeatures.NotificationRulesScreen
import com.raf.capsuleos.presentation.setup.SetupScreen
import com.raf.capsuleos.presentation.simulation.SimulationScreen

/**
 * Top-level Jetpack Navigation 3 host managing [CapsuleRoute.Setup], separate customization screens
 * ([CapsuleRoute.CameraPosition], [CapsuleRoute.BehaviorLayout], [CapsuleRoute.IndicatorsMedia],
 * [CapsuleRoute.GesturesActions], [CapsuleRoute.AnimationStudio]), pro feature destinations,
 * [CapsuleRoute.Simulation], and [CapsuleRoute.AppSettings].
 *
 * @param modifier Applied to the root [SharedTransitionLayout] container.
 * @param pendingRoute Optional deep-link destination pushed directly from an overlay intent.
 * @param onConsumePendingRoute Invoked once [pendingRoute] has been applied to the back stack.
 */
@Composable
fun CapsuleNavHost(
    modifier: Modifier = Modifier,
    pendingRoute: CapsuleRoute? = null,
    onConsumePendingRoute: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(CapsuleRoute.Setup)
    val popBack: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }
    val openAnimationStudio: () -> Unit = {
        if (backStack.lastOrNull() != CapsuleRoute.AnimationStudio) {
            backStack.add(CapsuleRoute.AnimationStudio)
        }
    }

    LaunchedEffect(pendingRoute) {
        val target = pendingRoute ?: return@LaunchedEffect
        while (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
        if (target != CapsuleRoute.Setup) {
            backStack.add(target)
        }
        onConsumePendingRoute()
    }

    SharedTransitionLayout(modifier = modifier) {
        NavDisplay(
            backStack = backStack,
            onBack = popBack,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            transitionSpec = {
                (scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                ) + fadeIn(tween(220))) togetherWith (scaleOut(
                    targetScale = 1.04f,
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                ) + fadeOut(tween(150)))
            },
            popTransitionSpec = {
                (scaleIn(
                    initialScale = 0.95f,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 440f),
                ) + fadeIn(tween(200))) togetherWith (scaleOut(
                    targetScale = 0.90f,
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                ) + fadeOut(tween(160)))
            },
            predictivePopTransitionSpec = {
                (scaleIn(
                    initialScale = 0.95f,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 440f),
                ) + fadeIn(tween(200))) togetherWith (scaleOut(
                    targetScale = 0.90f,
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                ) + fadeOut(tween(160)))
            },
            entryProvider = entryProvider {
                entry<CapsuleRoute.Setup> {
                    SetupScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onOpenCustomizationSection = { section ->
                            val targetRoute = when (section) {
                                CustomizationSection.CAMERA_POSITION -> CapsuleRoute.CameraPosition
                                CustomizationSection.BEHAVIOR_LAYOUT -> CapsuleRoute.BehaviorLayout
                                CustomizationSection.INDICATORS_MEDIA -> CapsuleRoute.IndicatorsMedia
                                CustomizationSection.GESTURES_ACTIONS -> CapsuleRoute.GesturesActions
                            }
                            if (backStack.lastOrNull() != targetRoute) {
                                backStack.add(targetRoute)
                            }
                        },
                        onOpenSimulation = {
                            if (backStack.lastOrNull() != CapsuleRoute.Simulation) {
                                backStack.add(CapsuleRoute.Simulation)
                            }
                        },
                        onOpenPermissions = {
                            if (backStack.lastOrNull() != CapsuleRoute.Permissions) {
                                backStack.add(CapsuleRoute.Permissions)
                            }
                        },
                        onOpenAppSettings = {
                            if (backStack.lastOrNull() != CapsuleRoute.AppSettings) {
                                backStack.add(CapsuleRoute.AppSettings)
                            }
                        },
                        onOpenNotificationRules = {
                            if (backStack.lastOrNull() != CapsuleRoute.NotificationRules) {
                                backStack.add(CapsuleRoute.NotificationRules)
                            }
                        },
                        onOpenMarketTickerSettings = {
                            if (backStack.lastOrNull() != CapsuleRoute.MarketTickerSettings) {
                                backStack.add(CapsuleRoute.MarketTickerSettings)
                            }
                        },
                        onOpenAppShortcutsSettings = {
                            if (backStack.lastOrNull() != CapsuleRoute.AppShortcutsSettings) {
                                backStack.add(CapsuleRoute.AppShortcutsSettings)
                            }
                        },
                        onOpenAnimationStudio = openAnimationStudio,
                        onOpenNotificationHistory = {
                            if (backStack.lastOrNull() != CapsuleRoute.NotificationHistory) {
                                backStack.add(CapsuleRoute.NotificationHistory)
                            }
                        },
                        onOpenCustomViewSettings = {
                            if (backStack.lastOrNull() != CapsuleRoute.CustomViewSettings) {
                                backStack.add(CapsuleRoute.CustomViewSettings)
                            }
                        },
                    )
                }
                entry<CapsuleRoute.CameraPosition> {
                    CustomizationScreen(
                        section = CustomizationSection.CAMERA_POSITION,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onOpenAnimationStudio = openAnimationStudio,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.BehaviorLayout> {
                    CustomizationScreen(
                        section = CustomizationSection.BEHAVIOR_LAYOUT,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onOpenAnimationStudio = openAnimationStudio,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.IndicatorsMedia> {
                    CustomizationScreen(
                        section = CustomizationSection.INDICATORS_MEDIA,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onOpenAnimationStudio = openAnimationStudio,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.GesturesActions> {
                    CustomizationScreen(
                        section = CustomizationSection.GESTURES_ACTIONS,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onOpenAnimationStudio = openAnimationStudio,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.AnimationStudio> {
                    AnimationCustomizationScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.Simulation> {
                    SimulationScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.Permissions> {
                    PermissionsScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.AppSettings> {
                    AppSettingsScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.NotificationRules> {
                    NotificationRulesScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.MarketTickerSettings> {
                    MarketTickerSettingsScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.AppShortcutsSettings> {
                    AppShortcutsSettingsScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.NotificationHistory> {
                    NotificationHistoryScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
                entry<CapsuleRoute.CustomViewSettings> {
                    CustomViewSettingsScreen(
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                        onBack = popBack,
                    )
                }
            },
        )
    }
}
