package com.raf.capsuleos.presentation.capsule.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import com.raf.capsuleos.domain.model.AudioBeatState
import kotlinx.coroutines.isActive
import kotlin.math.exp

/**
 * Unified, zero-recomposition frame clock and audio attack/release envelope backing all capsule
 * AGSL shaders, spinning album rims, M3 cookie rotation, and wavy seekbars.
 *
 * Consumers MUST read these properties only inside `drawWithCache`/`onDrawBehind`/`drawWithContent`
 * or `graphicsLayer` lambdas so 120 Hz frame ticks trigger **0 recompositions/sec**.
 */
@Stable
class CapsuleBeatEnvelopeState {
    /** Monotonic continuous clock in seconds for smooth ambient shaders and reveal waves. */
    val shaderTimeState = mutableFloatStateOf(0f)

    /** Calm-to-energetic mood-paced clock in seconds (never frantically time-warped on ballads). */
    val moodFlowTimeState = mutableFloatStateOf(0f)

    /** Frame-rate-independent smoothed bass band (`0f..1f`). */
    val bassState = mutableFloatStateOf(0f)

    /** Frame-rate-independent smoothed mid/vocal band (`0f..1f`). */
    val midState = mutableFloatStateOf(0f)

    /** Frame-rate-independent smoothed treble/hi-hat band (`0f..1f`). */
    val highState = mutableFloatStateOf(0f)

    /** Frame-rate-independent smoothed overall energy (`0f..1f`). */
    val energyState = mutableFloatStateOf(0f)

    /** Slow rolling musical mood/tempo score (`0f..1f`, calm ballads `0.05..0.25`, EDM `0.65..1.0`). */
    val moodState = mutableFloatStateOf(0f)

    /** Fast-attack, musical-decay beat onset pulse (`0f..1f`). */
    val beatPulseState = mutableFloatStateOf(0f)

    /** Expanding beat shockwave progress (`0f` = idle, `0.001..0.999` = active expanding wave). */
    val beatRippleProgressState = mutableFloatStateOf(0f)

    /** Latched normalized intensity (`0f..1f`) of the active expanding beat shockwave. */
    val beatRippleStrengthState = mutableFloatStateOf(0f)

    /** Smoothly accumulated M3 play/pause cookie rotation angle in degrees. */
    val cookieAngleDegState = mutableFloatStateOf(0f)

    /** Smoothly accumulated album artwork rim shader rotation angle in degrees. */
    val albumGlowAngleDegState = mutableFloatStateOf(0f)

    /** True while the latest sampled [AudioBeatState] came from a live audio feed. */
    @Volatile
    var isAudioLive: Boolean = false
        internal set

    val shaderTime: Float get() = shaderTimeState.floatValue
    val moodFlowTime: Float get() = moodFlowTimeState.floatValue
    val bass: Float get() = bassState.floatValue
    val mid: Float get() = midState.floatValue
    val high: Float get() = highState.floatValue
    val energy: Float get() = energyState.floatValue
    val mood: Float get() = moodState.floatValue
    val beatPulse: Float get() = beatPulseState.floatValue
    val beatRippleProgress: Float get() = beatRippleProgressState.floatValue
    val beatRippleStrength: Float get() = beatRippleStrengthState.floatValue
    val cookieAngleDeg: Float get() = cookieAngleDegState.floatValue
    val albumGlowAngleDeg: Float get() = albumGlowAngleDegState.floatValue
}

/**
 * Remembers and drives a single unified [CapsuleBeatEnvelopeState] synced to display VSYNC.
 * Halts frame callbacks entirely when [!isClockActive] or [isBatterySaverThrottled] is true so
 * LTPO displays can drop down to idle refresh rates.
 *
 * @param isClockActive True while any animated shader, aura, or playing media surface is visible.
 * @param isMediaPlaying True while an active media session is currently playing.
 * @param audioBeatState Latest DSP or simulated [AudioBeatState] telemetry.
 * @param isBatterySaverThrottled When true, freezes continuous shader animation to save power.
 */
@Composable
fun rememberCapsuleBeatEnvelope(
    isClockActive: Boolean,
    isMediaPlaying: Boolean,
    audioBeatState: AudioBeatState,
    isBatterySaverThrottled: Boolean = false,
): CapsuleBeatEnvelopeState {
    val envelope = remember { CapsuleBeatEnvelopeState() }
    val latestBeat by rememberUpdatedState(audioBeatState)
    val latestPlaying by rememberUpdatedState(isMediaPlaying)

    val shouldRun = isClockActive && !isBatterySaverThrottled
    LaunchedEffect(shouldRun) {
        if (!shouldRun) {
            envelope.isAudioLive = false
            envelope.beatPulseState.floatValue = 0f
            envelope.beatRippleProgressState.floatValue = 0f
            envelope.beatRippleStrengthState.floatValue = 0f
            return@LaunchedEffect
        }

        var lastNanos = 0L
        var lastSeenHitSeq = latestBeat.beatHitSeq

        while (isActive) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val beat = latestBeat
                    val playing = latestPlaying
                    val live = beat.isLive && playing
                    envelope.isAudioLive = live

                    val targetBass = if (live) beat.bass else 0f
                    val targetMid = if (live) beat.mid else 0f
                    val targetHigh = if (live) beat.high else 0f
                    val targetEnergy = if (live) beat.energy else 0f
                    val targetMood = if (live) beat.moodIntensity else 0f
                    val targetPulse = if (live) beat.beatPulse else 0f

                    val bass = stepExponential(envelope.bassState.floatValue, targetBass, dtSec, BAND_ATTACK_TAU, BAND_RELEASE_TAU)
                    val mid = stepExponential(envelope.midState.floatValue, targetMid, dtSec, BAND_ATTACK_TAU, BAND_RELEASE_TAU)
                    val high = stepExponential(envelope.highState.floatValue, targetHigh, dtSec, BAND_ATTACK_TAU, BAND_RELEASE_TAU)
                    val energy = stepExponential(envelope.energyState.floatValue, targetEnergy, dtSec, BAND_ATTACK_TAU, BAND_RELEASE_TAU)
                    val mood = stepExponential(envelope.moodState.floatValue, targetMood, dtSec, MOOD_TAU, MOOD_TAU)
                    val pulse = stepExponential(envelope.beatPulseState.floatValue, targetPulse, dtSec, PULSE_ATTACK_TAU, PULSE_RELEASE_TAU)

                    envelope.bassState.floatValue = bass
                    envelope.midState.floatValue = mid
                    envelope.highState.floatValue = high
                    envelope.energyState.floatValue = energy
                    envelope.moodState.floatValue = mood
                    envelope.beatPulseState.floatValue = pulse

                    // Detect genuine discrete beat onset hits to spawn expanding AGSL shockwaves
                    if (live && beat.beatHitSeq != lastSeenHitSeq) {
                        lastSeenHitSeq = beat.beatHitSeq
                        envelope.beatRippleProgressState.floatValue = 0.001f
                        envelope.beatRippleStrengthState.floatValue = beat.beatHitStrength.coerceIn(0.25f, 1f)
                    } else if (!live) {
                        lastSeenHitSeq = beat.beatHitSeq
                    }

                    val ripple = envelope.beatRippleProgressState.floatValue
                    if (ripple > 0f) {
                        val nextRipple = ripple + dtSec * RIPPLE_SPEED_PER_SEC
                        if (nextRipple >= 1f) {
                            envelope.beatRippleProgressState.floatValue = 0f
                            envelope.beatRippleStrengthState.floatValue = 0f
                        } else {
                            envelope.beatRippleProgressState.floatValue = nextRipple
                        }
                    }

                    // Decoupled calm vs. energetic drift speed — zero frantic 5x-8x time-warping
                    envelope.shaderTimeState.floatValue += dtSec
                    val moodFlowSpeed = if (live) {
                        0.24f + mood * 0.96f
                    } else if (playing) {
                        0.68f
                    } else {
                        0.22f
                    }
                    envelope.moodFlowTimeState.floatValue += dtSec * moodFlowSpeed

                    if (playing) {
                        val cookieSpeed = if (live) 7f + mood * 36f else 22f
                        val glowSpeed = if (live) 22f + mood * 78f else 68f
                        envelope.cookieAngleDegState.floatValue =
                            (envelope.cookieAngleDegState.floatValue + dtSec * cookieSpeed) % 360f
                        envelope.albumGlowAngleDegState.floatValue =
                            (envelope.albumGlowAngleDegState.floatValue + dtSec * glowSpeed) % 360f
                    }
                }
                lastNanos = nowNanos
            }
        }
    }

    return envelope
}

private fun stepExponential(
    current: Float,
    target: Float,
    dtSec: Float,
    attackTau: Float,
    releaseTau: Float,
): Float {
    val tau = if (target >= current) attackTau else releaseTau
    val alpha = 1f - exp(-dtSec / tau)
    return (current + (target - current) * alpha).coerceIn(0f, 1f)
}

private const val BAND_ATTACK_TAU = 0.025f
private const val BAND_RELEASE_TAU = 0.14f
private const val MOOD_TAU = 0.45f
private const val PULSE_ATTACK_TAU = 0.014f
private const val PULSE_RELEASE_TAU = 0.20f
private const val RIPPLE_SPEED_PER_SEC = 1.85f
