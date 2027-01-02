package com.raf.capsuleos.domain.coordinator

import app.cash.turbine.test
import com.raf.capsuleos.domain.model.AppUpdateInfo
import com.raf.capsuleos.domain.model.CapsuleContent
import com.raf.capsuleos.domain.model.CapsuleEffect
import com.raf.capsuleos.domain.model.CapsuleEvent
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.CapsuleVisualState
import com.raf.capsuleos.domain.model.SatelliteSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IslandStateCoordinatorV110Test {

    private fun sampleUpdate(versionCode: Long = 18L, versionName: String = "1.10.0") = AppUpdateInfo(
        versionCode = versionCode,
        versionName = versionName,
        minSdk = 33,
        apkFileName = "raf-capsule-$versionName.apk",
        apkUrl = "https://github.com/RidhwanAF/RAF-Capsule/releases/download/v$versionName/raf-capsule-$versionName.apk",
        sha256 = "0".repeat(64),
        sizeBytes = 12_500_000L,
        releaseNotes = "Themed icons and slider sync fixes",
    )

    @Test
    fun appUpdateAvailable_surfacesTopPrioritySatelliteBubbleWhenEnabled() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val info = sampleUpdate()

        coordinator.onEvent(
            CapsuleEvent.TorchUpdated(
                CapsuleContent.Torch(isEnabled = true, strengthLevel = 3, maxStrengthLevel = 5),
            ),
        )
        coordinator.onEvent(CapsuleEvent.AppUpdateAvailableUpdated(info))
        runCurrent()

        val satellite = coordinator.uiState.value.leftSatellite
        assertEquals(SatelliteSource.APP_UPDATE, satellite?.source)
        assertEquals(0, satellite?.activeIndex)
        assertEquals(2, satellite?.totalCount)
        assertEquals(CapsuleContent.AppUpdateAvailable(info), satellite?.content)
    }

    @Test
    fun expandLeftSatellite_opensState3AppUpdateCard() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val info = sampleUpdate()

        coordinator.onEvent(CapsuleEvent.AppUpdateAvailableUpdated(info))
        coordinator.onEvent(CapsuleEvent.ExpandLeftSatellite)
        runCurrent()

        assertEquals(CapsuleVisualState.STATE3_FULL_EXPANDED, coordinator.uiState.value.visualState)
        assertEquals(CapsuleContent.AppUpdateAvailable(info), coordinator.uiState.value.content)
        assertTrue(coordinator.uiState.value.isExpandedFromSatellite)
    }

    @Test
    fun startAppUpdateDownload_emitsEffectClearsBubbleAndCollapsesState3() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val info = sampleUpdate()

        coordinator.onEvent(CapsuleEvent.AppUpdateAvailableUpdated(info))
        coordinator.onEvent(CapsuleEvent.ExpandLeftSatellite)
        runCurrent()

        coordinator.effects.test {
            coordinator.onEvent(CapsuleEvent.StartAppUpdateDownload(info))
            runCurrent()
            assertEquals(CapsuleEffect.StartAppUpdateDownload(info), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        assertNull(coordinator.uiState.value.leftSatellite)
        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)
    }

    @Test
    fun dismissAppUpdateAvailable_emitsEffectClearsBubbleAndCollapsesState3() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val info = sampleUpdate()

        coordinator.onEvent(CapsuleEvent.AppUpdateAvailableUpdated(info))
        coordinator.onEvent(CapsuleEvent.ExpandLeftSatellite)
        runCurrent()

        coordinator.effects.test {
            coordinator.onEvent(CapsuleEvent.DismissAppUpdateAvailable)
            runCurrent()
            assertEquals(CapsuleEffect.DismissAppUpdateAvailable, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        assertNull(coordinator.uiState.value.leftSatellite)
        assertEquals(CapsuleVisualState.STATE1_CUTOUT_ANCHOR, coordinator.uiState.value.visualState)
    }

    @Test
    fun showUpdateInSatelliteDisabled_suppressesUpdateBubbleImmediately() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val info = sampleUpdate()

        coordinator.onEvent(CapsuleEvent.AppUpdateAvailableUpdated(info))
        runCurrent()
        assertEquals(SatelliteSource.APP_UPDATE, coordinator.uiState.value.leftSatellite?.source)

        coordinator.updatePreferences(CapsulePreferences(showUpdateInSatellite = false))
        runCurrent()
        assertNull(coordinator.uiState.value.leftSatellite)
    }

    @Test
    fun activeLiveActivity_suppressesUpdateAvailableSatelliteBubble() = runTest {
        val coordinator = IslandStateCoordinator(scope = backgroundScope)
        val info = sampleUpdate()
        val downloadLiveActivity = CapsuleContent.LiveActivity(
            key = "app_update_download",
            title = "Downloading update",
            statusText = "42%",
            progress = 42,
            progressMax = 100,
        )

        coordinator.onEvent(CapsuleEvent.AppUpdateAvailableUpdated(info))
        runCurrent()
        assertEquals(SatelliteSource.APP_UPDATE, coordinator.uiState.value.leftSatellite?.source)

        coordinator.onEvent(CapsuleEvent.AppUpdateLiveActivityUpdated(downloadLiveActivity))
        runCurrent()
        assertEquals(SatelliteSource.LIVE_ACTIVITY, coordinator.uiState.value.leftSatellite?.source)
    }
}
