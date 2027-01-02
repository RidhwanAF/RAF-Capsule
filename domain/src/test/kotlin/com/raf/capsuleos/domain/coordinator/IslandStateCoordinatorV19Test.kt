package com.raf.capsuleos.domain.coordinator

import app.cash.turbine.test
import com.raf.capsuleos.domain.model.AppShortcutItem
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CapsuleEffect
import com.raf.capsuleos.domain.model.CapsuleEvent
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.CapsuleVisualState
import com.raf.capsuleos.domain.model.CustomViewActionButton
import com.raf.capsuleos.domain.model.CustomViewActionType
import com.raf.capsuleos.domain.model.CustomViewIconKind
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_APPS_PER_CATEGORY
import com.raf.capsuleos.domain.model.MAX_SHORTCUT_CATEGORIES
import com.raf.capsuleos.domain.model.MarketHorizontalDisplayMode
import com.raf.capsuleos.domain.model.ResolvedAppShortcutCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IslandStateCoordinatorV19Test {

    @Test
    fun appShortcuts_preservesMultiCategoryOrderClampsLimitsAndExpands() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val categories = (1..10).map { catIdx ->
            ResolvedAppShortcutCategory(
                id = "cat_$catIdx",
                name = "Group $catIdx",
                apps = (1..12).map { appIdx ->
                    AppShortcutItem("com.g$catIdx.a$appIdx", "App $catIdx-$appIdx")
                },
            )
        }

        coordinator.onEvent(
            CapsuleEvent.AppShortcutsUpdated(
                apps = categories.first().apps,
                categories = categories,
            ),
        )
        coordinator.onEvent(CapsuleEvent.ExpandAppShortcuts)
        runCurrent()

        assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)
        val content = coordinator.uiState.value.content as CapsuleContent.AppShortcuts
        assertEquals(MAX_SHORTCUT_CATEGORIES, content.categories.size)
        assertEquals(MAX_SHORTCUT_CATEGORIES, content.effectiveCategories.size)
        assertEquals(
            (1..MAX_SHORTCUT_CATEGORIES).map { "Group $it" },
            content.categories.map { it.name },
        )
        assertTrue(content.categories.all { it.apps.size == MAX_SHORTCUT_APPS_PER_CATEGORY })
        assertEquals(MAX_SHORTCUT_CATEGORIES * MAX_SHORTCUT_APPS_PER_CATEGORY, content.totalAppCount)
    }

    @Test
    fun customView_cyclesInCarouselExpandsEmitsActionEffectAndCollapsesWhenCleared() = runTest {
        val coordinator = IslandStateCoordinator(
            scope = backgroundScope,
            clockMillis = { testScheduler.currentTime },
        )
        val action = CustomViewActionButton(
            id = "act_1",
            label = "Open Docs",
            actionType = CustomViewActionType.OPEN_LINK,
            targetValue = "https://example.com",
        )
        val customView = CapsuleContent.CustomView(
            pillIcon = CustomViewIconKind.ROCKET,
            pillText = "Launch",
            expandedTitle = "Daily Brief",
            expandedBody = "Quick access card",
            actions = listOf(action),
        )

        coordinator.updatePreferences(CapsulePreferences(horizontalAutoCollapseDelayMs = 3_500L))
        coordinator.onEvent(CapsuleEvent.BatteryUpdated(percent = 75, isCharging = false))
        coordinator.onEvent(CapsuleEvent.CustomViewUpdated(customView))
        runCurrent()

        // Swipe carousel: Battery -> CustomView -> AppShortcuts
        var foundCustomView = false
        repeat(4) {
            coordinator.onEvent(CapsuleEvent.CycleContent(1))
            runCurrent()
            if (coordinator.uiState.value.content is CapsuleContent.CustomView) {
                foundCustomView = true
            }
        }
        assertTrue(foundCustomView)

        advanceTimeBy(3_600L)
        runCurrent()
        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)

        coordinator.onEvent(CapsuleEvent.ExpandCustomView)
        runCurrent()
        assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)
        assertEquals(customView, coordinator.uiState.value.content)

        coordinator.effects.test {
            coordinator.onEvent(CapsuleEvent.ExecuteCustomViewAction(action))
            runCurrent()
            assertEquals(CapsuleEffect.ExecuteCustomViewAction(action), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        coordinator.onEvent(CapsuleEvent.CustomViewUpdated(null))
        runCurrent()
        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)
    }

    @Test
    fun marketTicker_periodicModeStaysIdleRollsAtIntervalAndAutoDismisses() = runTest {
        val coordinator = IslandStateCoordinator(
            scope = backgroundScope,
            clockMillis = { testScheduler.currentTime },
        )
        val symbols = listOf("BTCUSDT", "ETHUSDT")
        coordinator.updatePreferences(
            CapsulePreferences(
                enableLiveMarketTicker = true,
                selectedMarketSymbols = symbols,
                marketHorizontalDisplayMode = MarketHorizontalDisplayMode.EVERY_10_SECONDS,
            ),
        )
        runCurrent()

        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)

        advanceTimeBy(9_900L)
        runCurrent()
        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)

        advanceTimeBy(200L)
        runCurrent()
        assertEquals(CapsuleVisualState.STATE2_HORIZONTAL_PILL, coordinator.uiState.value.visualState)
        assertTrue(coordinator.uiState.value.content is CapsuleContent.MarketTicker)

        val rollDurationMs = (symbols.size.coerceIn(1, 4) * IslandStateCoordinator.MARKET_ROTATE_INTERVAL_MS)
            .coerceIn(5_000L, 18_000L)
        advanceTimeBy(rollDurationMs + 200L)
        runCurrent()
        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)
    }
}
