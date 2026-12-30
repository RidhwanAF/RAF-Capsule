package com.raf.capsuleos.presentation.simulation

import androidx.compose.runtime.Immutable
import com.raf.capsuleos.domain.model.AudioBeatState
import com.raf.capsuleos.domain.model.CapsuleUiState

/** Synthetic audio beat mood presets for testing music-synced shaders and seekbars in Sandbox. */
enum class SimulationAudioMood {
    OFF,
    CALM_LOFI,
    ACOUSTIC_VOCAL,
    HEAVY_EDM,
}

/**
 * Immutable UI state for the isolated Navigation 3 interactive Capsule Simulation screen.
 */
@Immutable
data class SimulationUiState(
    val capsuleUiState: CapsuleUiState = CapsuleUiState(),
    val isMediaPlaying: Boolean = false,
    val isTorchOn: Boolean = false,
    val isCharging: Boolean = false,
    val isScreenLocked: Boolean = false,
    val simulatedBrightnessPercent: Int = 72,
    val isAutoBrightness: Boolean = true,
    val audioMood: SimulationAudioMood = SimulationAudioMood.CALM_LOFI,
    val simulatedAudioBeat: AudioBeatState = AudioBeatState.Silent,
    val latestActionLog: String? = null,
)
