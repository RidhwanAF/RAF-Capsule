package com.raf.capsuleos.domain.backup

import com.raf.capsuleos.domain.model.AppThemeMode
import com.raf.capsuleos.domain.model.CameraAnchorPosition
import com.raf.capsuleos.domain.model.CapsuleGestureAction
import com.raf.capsuleos.domain.model.CapsulePreferences
import com.raf.capsuleos.domain.model.CardGestureConfig
import com.raf.capsuleos.domain.model.GestureActionBinding
import com.raf.capsuleos.domain.model.GestureCardTarget
import com.raf.capsuleos.domain.model.NotificationRuleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapsulePreferencesJsonCodecTest {

    @Test
    fun encodeAndDecode_roundTripsAllCurrentFields() {
        val original = CapsulePreferences(
            cameraPosition = CameraAnchorPosition.LEFT,
            appThemeMode = AppThemeMode.DARK,
            useDynamicColor = false,
            bluetoothAudioSyncOffsetMs = 140,
            notificationAppRules = mapOf(
                "com.chat.vip" to NotificationRuleMode.VIP_AUTO_EXPAND,
                "com.news.app" to NotificationRuleMode.COMPACT_ONLY,
                "com.spam.app" to NotificationRuleMode.MUTED,
            ),
            mutedNotificationPackages = setOf("com.legacy.mute"),
            enableLiveMarketTicker = true,
            selectedMarketSymbols = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT"),
            shortcutAppPackages = listOf("com.app.one", "com.app.two"),
            autoCheckAppUpdates = false,
            cardGestures = mapOf(
                GestureCardTarget.MEDIA to CardGestureConfig(
                    doubleTap = GestureActionBinding(CapsuleGestureAction.TOGGLE_MEDIA_PLAY_PAUSE),
                    longHold = GestureActionBinding(CapsuleGestureAction.LAUNCH_CUSTOM_APP, "com.music.app"),
                ),
            ),
        )

        val encoded = CapsulePreferencesJsonCodec.encode(original, exportedAtEpochMs = 1_700_000_000_000L)
        val decoded = CapsulePreferencesJsonCodec.decode(encoded).getOrThrow()

        assertEquals(original, decoded)
    }

    @Test
    fun decode_clampsSymbolsShortcutsAndAudioOffset() {
        val raw = """
            {
              "schemaVersion": 1,
              "preferences": {
                "bluetoothAudioSyncOffsetMs": 999,
                "selectedMarketSymbols": [
                  "btcusdt", "ethusdt", "solusdt", "bnbusdt", "xrpusdt",
                  "adausdt", "dogeusdt", "avaxusdt", "linkusdt", "dotusdt",
                  "maticusdt", "uniusdt"
                ],
                "shortcutAppPackages": ["a","b","c","d","e","f","g","h","i","j","k","l"]
              }
            }
        """.trimIndent()

        val decoded = CapsulePreferencesJsonCodec.decode(raw).getOrThrow()
        assertEquals(400, decoded.bluetoothAudioSyncOffsetMs)
        assertEquals(10, decoded.selectedMarketSymbols.size)
        assertEquals(
            listOf(
                "BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT",
                "ADAUSDT", "DOGEUSDT", "AVAXUSDT", "LINKUSDT", "DOTUSDT",
            ),
            decoded.selectedMarketSymbols,
        )
        assertEquals(10, decoded.shortcutAppPackages.size)
    }

    @Test
    fun decode_ignoresLegacyRemovedV16AndV17Fields() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "appVersion": "1.7.0",
              "preferences": {
                "glowVisualPreset": "CLASSIC_DOTS",
                "beatSensitivity": 1.4,
                "perDeviceBluetoothSyncOffsetsMs": {"AA:BB": 180},
                "enableDrivingMode": true,
                "drivingModeDeviceAddresses": ["AA:BB"],
                "drivingModeMuteNonVipNotifications": true,
                "bluetoothAudioSyncOffsetMs": 95,
                "enableLiveMarketTicker": true,
                "selectedMarketSymbols": ["GC=F", "SI=F", "BTCUSDT"]
              }
            }
        """.trimIndent()

        val decoded = CapsulePreferencesJsonCodec.decode(legacyJson).getOrThrow()
        assertEquals(95, decoded.bluetoothAudioSyncOffsetMs)
        assertTrue(decoded.enableLiveMarketTicker)
        assertEquals(listOf("GC=F", "SI=F", "BTCUSDT"), decoded.selectedMarketSymbols)
    }

    @Test
    fun decode_rejectsUnsupportedSchemaVersionAndInvalidJson() {
        val badSchema = """{"schemaVersion": 99, "preferences": {}}"""
        assertTrue(CapsulePreferencesJsonCodec.decode(badSchema).isFailure)
        assertTrue(CapsulePreferencesJsonCodec.decode("{not-json").isFailure)
    }

    @Test
    fun defaultPreferences_keepsMarketTickerDisabledWithGoldAndSilverDefaults() {
        val defaults = CapsulePreferences()
        assertFalse(defaults.enableLiveMarketTicker)
        assertTrue("GC=F" in defaults.selectedMarketSymbols)
        assertTrue("SI=F" in defaults.selectedMarketSymbols)
    }

    @Test
    fun encodeAndDecode_roundTripsMultiAssetSymbols() {
        val original = CapsulePreferences(
            selectedMarketSymbols = listOf("GC=F", "SI=F", "AAPL", "^GSPC", "BTCUSDT"),
        )
        val encoded = CapsulePreferencesJsonCodec.encode(original, exportedAtEpochMs = 1_700_000_000_000L)
        val decoded = CapsulePreferencesJsonCodec.decode(encoded).getOrThrow()
        assertEquals(listOf("GC=F", "SI=F", "AAPL", "^GSPC", "BTCUSDT"), decoded.selectedMarketSymbols)
    }
}
