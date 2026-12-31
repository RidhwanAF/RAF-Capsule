package com.raf.capsuleos.domain.coordinator

import app.cash.turbine.test
import com.raf.capsuleos.domain.model.AppShortcutItem
import com.raf.capsuleos.domain.model.AudioStreamType
import com.raf.capsuleos.domain.model.BinancePopularSymbols
import com.raf.capsuleos.domain.model.BluetoothDeviceCategory
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CapsuleEffect
import com.raf.capsuleos.domain.model.CapsuleEvent
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.CapsuleVisualState
import com.raf.capsuleos.domain.model.MarketDataProvider
import com.raf.capsuleos.domain.model.MarketTickerSnapshot
import com.raf.capsuleos.domain.model.NotificationRuleMode
import com.raf.capsuleos.domain.model.StreamVolumeInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IslandStateCoordinatorV16Test {

    @Test
    fun notificationRules_vipAutoExpandsCompactLaunchesAndMutedDrops() = runTest {
        var nowMs = 1_000L
        val coordinator = IslandStateCoordinator(scope = backgroundScope, clockMillis = { nowMs })
        coordinator.updatePreferences(
            CapsulePreferences(
                notificationAppRules = mapOf(
                    "com.vip" to NotificationRuleMode.VIP_AUTO_EXPAND,
                    "com.compact" to NotificationRuleMode.COMPACT_ONLY,
                    "com.muted" to NotificationRuleMode.MUTED,
                ),
            ),
        )

        coordinator.onEvent(
            CapsuleEvent.NotificationPosted(sampleNotification("k_muted", "com.muted")),
        )
        runCurrent()
        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)

        coordinator.effects.test {
            coordinator.onEvent(
                CapsuleEvent.NotificationPosted(sampleNotification("k_compact", "com.compact")),
            )
            runCurrent()
            assertEquals(CapsuleVisualState.STATE2_HORIZONTAL_PILL, coordinator.uiState.value.visualState)
            coordinator.onEvent(CapsuleEvent.TapCapsule)
            runCurrent()
            assertEquals(
                CapsuleEffect.LaunchApp(packageName = "com.compact", notificationKey = "k_compact"),
                awaitItem(),
            )
            cancelAndIgnoreRemainingEvents()
        }

        coordinator.onEvent(
            CapsuleEvent.NotificationPosted(sampleNotification("k_vip", "com.vip")),
        )
        runCurrent()
        assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)
        assertEquals("k_vip", (coordinator.uiState.value.content as CapsuleContent.NotificationAlert).key)
    }

    @Test
    fun drivingMode_activatesForConfiguredBluetoothAndMutesNonVipNotifications() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        coordinator.updatePreferences(
            CapsulePreferences(
                enableDrivingMode = true,
                drivingModeDeviceAddresses = setOf("CAR:01"),
                drivingModeMuteNonVipNotifications = true,
                notificationAppRules = mapOf("com.vip" to NotificationRuleMode.VIP_AUTO_EXPAND),
            ),
        )

        coordinator.onEvent(
            CapsuleEvent.BluetoothDeviceUpdated(
                CapsuleContent.BluetoothDevice(
                    name = "Car Audio",
                    address = "CAR:01",
                    category = BluetoothDeviceCategory.CAR,
                    isConnected = true,
                ),
            ),
        )
        runCurrent()
        assertTrue(coordinator.uiState.value.isDrivingModeActive)

        coordinator.onEvent(
            CapsuleEvent.NotificationPosted(sampleNotification("k_regular", "com.regular")),
        )
        runCurrent()
        assertTrue(coordinator.uiState.value.activeNotifications.isEmpty())

        coordinator.onEvent(
            CapsuleEvent.NotificationPosted(sampleNotification("k_vip", "com.vip")),
        )
        runCurrent()
        assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)

        coordinator.onEvent(
            CapsuleEvent.BluetoothDeviceUpdated(
                CapsuleContent.BluetoothDevice(
                    name = "Car Audio",
                    address = "CAR:01",
                    category = BluetoothDeviceCategory.CAR,
                    isConnected = false,
                ),
            ),
        )
        runCurrent()
        assertFalse(coordinator.uiState.value.isDrivingModeActive)
    }

    @Test
    fun marketTicker_rotatesInState2LocksActiveSymbolOnExpandAndRequestsKlines() = runTest {
        var nowMs = 5_000L
        val coordinator = IslandStateCoordinator(scope = backgroundScope, clockMillis = { nowMs })
        coordinator.updatePreferences(
            CapsulePreferences(
                enableLiveMarketTicker = true,
                selectedMarketSymbols = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT"),
            ),
        )
        runCurrent()

        coordinator.onEvent(
            CapsuleEvent.MarketTickersUpdated(
                snapshots = mapOf(
                    "BTCUSDT" to sampleTicker("BTCUSDT", 98_000.0),
                    "ETHUSDT" to sampleTicker("ETHUSDT", 3_500.0),
                    "SOLUSDT" to sampleTicker("SOLUSDT", 210.0),
                ),
                isConnected = true,
            ),
        )
        runCurrent()

        val initialTicker = coordinator.uiState.value.content as CapsuleContent.MarketTicker
        assertEquals("BTCUSDT", initialTicker.activeSymbol)

        nowMs += IslandStateCoordinator.MARKET_ROTATE_INTERVAL_MS
        advanceTimeBy(IslandStateCoordinator.MARKET_ROTATE_INTERVAL_MS)
        runCurrent()
        val rotatedTicker = coordinator.uiState.value.content as CapsuleContent.MarketTicker
        assertEquals("ETHUSDT", rotatedTicker.activeSymbol)

        coordinator.effects.test {
            coordinator.onEvent(CapsuleEvent.TapCapsule)
            runCurrent()
            assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)
            assertEquals("ETHUSDT", (coordinator.uiState.value.content as CapsuleContent.MarketTicker).activeSymbol)
            assertEquals(CapsuleEffect.LoadMarketKlines("ETHUSDT"), awaitItem())

            coordinator.onEvent(CapsuleEvent.SelectMarketSymbol("SOLUSDT"))
            runCurrent()
            assertEquals("SOLUSDT", (coordinator.uiState.value.content as CapsuleContent.MarketTicker).activeSymbol)
            assertEquals(CapsuleEffect.LoadMarketKlines("SOLUSDT"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        coordinator.updatePreferences(CapsulePreferences(enableLiveMarketTicker = false))
        runCurrent()
        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)
    }

    @Test
    fun appShortcuts_appearsInCarouselAndExpandsFromHorizontalPill() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val shortcuts = listOf(
            AppShortcutItem("com.maps", "Maps"),
            AppShortcutItem("com.spotify", "Spotify"),
        )
        coordinator.onEvent(CapsuleEvent.AppShortcutsUpdated(shortcuts))
        runCurrent()

        coordinator.onEvent(CapsuleEvent.CycleContent(1))
        runCurrent()
        assertEquals(CapsuleVisualState.STATE2_HORIZONTAL_PILL, coordinator.uiState.value.visualState)
        assertTrue(coordinator.uiState.value.content is CapsuleContent.AppShortcuts)

        coordinator.onEvent(CapsuleEvent.TapCapsule)
        runCurrent()
        assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)
        assertEquals(shortcuts, (coordinator.uiState.value.content as CapsuleContent.AppShortcuts).apps)
    }

    @Test
    fun sleepTimer_emitsPauseMediaAfterDurationAndUpdateLiveActivitySurvivesListenerClear() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val updateLive = CapsuleContent.LiveActivity(
            key = IslandStateCoordinator.STACK_UPDATE_LIVE_KEY,
            title = "Updating",
            statusText = "42%",
            progress = 42,
            progressMax = 100,
        )
        coordinator.onEvent(CapsuleEvent.AppUpdateLiveActivityUpdated(updateLive))
        coordinator.onEvent(CapsuleEvent.LiveActivityUpdated(null))
        runCurrent()
        assertEquals(updateLive, coordinator.uiState.value.content)

        coordinator.effects.test {
            coordinator.onEvent(CapsuleEvent.StartSleepTimer(durationMinutes = 1))
            runCurrent()
            assertTrue(coordinator.uiState.value.sleepTimer.isActive)
            advanceTimeBy(60_000L)
            runCurrent()
            assertFalse(coordinator.uiState.value.sleepTimer.isActive)
            assertEquals(CapsuleEffect.PauseMediaPlayback, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun stopwatch_toggleAndResetControlsLiveActivity() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        coordinator.onEvent(CapsuleEvent.ToggleStopwatch)
        runCurrent()
        assertTrue(coordinator.uiState.value.stopwatch.isRunning)
        assertEquals(
            IslandStateCoordinator.STACK_STOPWATCH_LIVE_KEY,
            coordinator.uiState.value.leftSatellite?.content?.let { (it as? CapsuleContent.LiveActivity)?.key },
        )

        coordinator.onEvent(CapsuleEvent.ResetStopwatch)
        runCurrent()
        assertFalse(coordinator.uiState.value.stopwatch.isRunning)
        assertEquals(null, coordinator.uiState.value.leftSatellite)
    }

    @Test
    fun expandAppShortcutsAndVolumeMixer_openDirectlyFromNowBrief() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val shortcuts = listOf(AppShortcutItem("com.maps", "Maps"))
        coordinator.onEvent(CapsuleEvent.AppShortcutsUpdated(shortcuts))
        coordinator.onEvent(
            CapsuleEvent.VolumeChanged(
                CapsuleContent.Volume(
                    activeStream = AudioStreamType.MEDIA,
                    streams = listOf(
                        StreamVolumeInfo(
                            streamType = AudioStreamType.MEDIA,
                            current = 6,
                            max = 15,
                        ),
                    ),
                ),
            ),
        )
        runCurrent()

        coordinator.onEvent(CapsuleEvent.ExpandAppShortcuts)
        runCurrent()
        assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)
        assertEquals(shortcuts, (coordinator.uiState.value.content as CapsuleContent.AppShortcuts).apps)

        coordinator.onEvent(CapsuleEvent.ExpandVolumeMixer)
        runCurrent()
        assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)
        val vol = coordinator.uiState.value.content as CapsuleContent.Volume
        assertEquals(6, vol.streams.first().current)
    }

    @Test
    fun sleepTimer_usesWallClockEpochMsEvenWhenMonotonicClockDiffers() = runTest {
        val coordinator = IslandStateCoordinator(
            scope = backgroundScope,
            clockMillis = { 10_000L },
            wallClockMillis = { 1_700_000_000_000L },
        )
        coordinator.onEvent(CapsuleEvent.StartSleepTimer(durationMinutes = 15))
        runCurrent()
        assertEquals(1_700_000_000_000L + 15 * 60_000L, coordinator.uiState.value.sleepTimer.endsAtEpochMs)
        assertEquals(15, coordinator.uiState.value.sleepTimer.totalDurationMinutes)
    }

    @Test
    fun marketCatalog_resolvesAliasesProvidersAndMultiAssetSymbols() {
        assertEquals("GC=F", BinancePopularSymbols.resolveAlias("gold"))
        assertEquals("SI=F", BinancePopularSymbols.resolveAlias("XAGUSD"))
        assertEquals("^GSPC", BinancePopularSymbols.resolveAlias("SPX"))
        assertEquals("GOLD", BinancePopularSymbols.displayShortLabel("GC=F"))
        assertEquals("SILVER", BinancePopularSymbols.displayShortLabel("SI=F"))
        assertEquals("BTC", BinancePopularSymbols.displayShortLabel("BTCUSDT"))
        assertEquals(MarketDataProvider.YAHOO, BinancePopularSymbols.resolveProvider("GC=F"))
        assertEquals(MarketDataProvider.YAHOO, BinancePopularSymbols.resolveProvider("AAPL"))
        assertEquals(MarketDataProvider.BINANCE, BinancePopularSymbols.resolveProvider("BTCUSDT"))
        assertTrue(BinancePopularSymbols.isValidSymbol("GC=F"))
        assertTrue(BinancePopularSymbols.isValidSymbol("SI=F"))
        assertTrue(BinancePopularSymbols.isValidSymbol("AAPL"))
        assertTrue(BinancePopularSymbols.isValidSymbol("^GSPC"))
        assertTrue(BinancePopularSymbols.isValidSymbol("EURUSD=X"))
    }

    private fun sampleNotification(key: String, pkg: String) = CapsuleContent.NotificationAlert(
        key = key,
        packageName = pkg,
        appName = pkg,
        title = "Title $key",
        text = "Body $key",
        iconBytes = null,
        timestampMs = 1_000L,
    )

    private fun sampleTicker(symbol: String, price: Double) = MarketTickerSnapshot(
        symbol = symbol,
        baseAsset = symbol.removeSuffix("USDT"),
        quoteAsset = "USDT",
        lastPrice = price,
        openPrice24h = price * 0.98,
        highPrice24h = price * 1.02,
        lowPrice24h = price * 0.97,
        volume24h = 1000.0,
        changePercent24h = 2.04,
        updatedAtEpochMs = 1_000L,
    )
}
