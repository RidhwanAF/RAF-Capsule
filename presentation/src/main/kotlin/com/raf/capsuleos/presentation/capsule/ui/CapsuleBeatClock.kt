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

    /** Slow rolling musical mood/tempo score (`0f..1f`, calm ballads `0.0..0.15`, EDM `0.45..0.95`). */
    val moodState = mutableFloatStateOf(0f)

    /** Silky 120 Hz attack/release beat onset pulse (`0f..1f`). */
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
 * Latches discrete beat hits into a silky 42 ms attack ramp to eliminate 20 Hz staircase stepping
 * and stops frame callbacks completely when [!isClockActive] or [isBatterySaverThrottled] is true.
 *
 * @param isClockActive True while any animated shader, aura, or playing media surface is visible.
 * @param isMediaPlaying True while an active media session is currently playing.
 * @param audioBeatState Latest DSP or simulated [AudioBeatState] telemetry.
 * @param isBatterySaverThrottled When true, freezes continuous shader animation to save power.
 * @param speedMultiplier User-configured multiplier (`0.4f..2.0f`) scaling continuous shader flow speed smoothly.
 */
@Composable
fun rememberCapsuleBeatEnvelope(
    isClockActive: Boolean,
    isMediaPlaying: Boolean,
    audioBeatState: AudioBeatState,
    isBatterySaverThrottled: Boolean = false,
    speedMultiplier: Float = 1f,
): CapsuleBeatEnvelopeState {
    val envelope = remember { CapsuleBeatEnvelopeState() }
    val latestBeat by rememberUpdatedState(audioBeatState)
    val latestPlaying by rememberUpdatedState(isMediaPlaying)
    val latestSpeed by rememberUpdatedState(speedMultiplier)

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
        var pendingBeatAttackTarget = 0f
        var beatAttackRemainingSec = 0f
        var lastContinuousRippleSec = -1f

        while (isActive) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val safeSpeed = latestSpeed.coerceIn(0.4f, 2.0f)
                    val beat = latestBeat
                    val playing = latestPlaying
                    val live = beat.isLive && playing
                    envelope.isAudioLive = live

                    val targetBass = if (live) beat.bass.coerceIn(0f, 1f) else 0f
                    val targetMid = if (live) beat.mid.coerceIn(0f, 1f) else 0f
                    val targetHigh = if (live) beat.high.coerceIn(0f, 1f) else 0f
                    val targetMood = if (live) beat.moodIntensity.coerceIn(0f, 1f) else 0f

                    val bass = stepExponential(envelope.bassState.floatValue, targetBass, dtSec, BAND_ATTACK_TAU, BAND_RELEASE_TAU)
                    val mid = stepExponential(envelope.midState.floatValue, targetMid, dtSec, BAND_ATTACK_TAU, BAND_RELEASE_TAU)
                    val high = stepExponential(envelope.highState.floatValue, targetHigh, dtSec, BAND_ATTACK_TAU, BAND_RELEASE_TAU)
                    val mood = stepExponential(envelope.moodState.floatValue, targetMood, dtSec, MOOD_TAU, MOOD_TAU)

                    val continuousPulse = if (live) {
                        (beat.beatPulse * 0.85f + (bass - 0.18f).coerceAtLeast(0f) * 0.42f).coerceIn(0f, 0.85f)
                    } else {
                        0f
                    }

                    // Latch discrete beat hits into a snappy 20 ms attack ramp while also honoring continuous pulse
                    if (live && beat.beatHitSeq != lastSeenHitSeq) {
                        lastSeenHitSeq = beat.beatHitSeq
                        val hitTarget = maxOf(continuousPulse, 0.45f + beat.beatHitStrength * 0.55f).coerceIn(0f, 1f)
                        pendingBeatAttackTarget = hitTarget
                        beatAttackRemainingSec = BEAT_ATTACK_HOLD_SEC
                        val currentRipple = envelope.beatRippleProgressState.floatValue
                        if (beat.beatHitStrength >= RIPPLE_MIN_STRENGTH &&
                            (currentRipple <= 0.001f || currentRipple >= RIPPLE_RETRIGGER_MIN_PROGRESS)
                        ) {
                            envelope.beatRippleProgressState.floatValue = 0.001f
                            envelope.beatRippleStrengthState.floatValue = beat.beatHitStrength.coerceIn(0.42f, 1f)
                            lastContinuousRippleSec = envelope.shaderTimeState.floatValue
                        }
                    } else if (live && beat.beatPulse >= CONTINUOUS_RIPPLE_THRESHOLD) {
                        val currentRipple = envelope.beatRippleProgressState.floatValue
                        val elapsed = envelope.shaderTimeState.floatValue - lastContinuousRippleSec
                        if ((currentRipple <= 0.001f || currentRipple >= RIPPLE_RETRIGGER_MIN_PROGRESS) &&
                            elapsed >= CONTINUOUS_RIPPLE_COOLDOWN_SEC
                        ) {
                            envelope.beatRippleProgressState.floatValue = 0.001f
                            envelope.beatRippleStrengthState.floatValue = beat.beatPulse.coerceIn(0.38f, 0.90f)
                            lastContinuousRippleSec = envelope.shaderTimeState.floatValue
                        }
                    } else if (!live) {
                        lastSeenHitSeq = beat.beatHitSeq
                        pendingBeatAttackTarget = 0f
                        beatAttackRemainingSec = 0f
                    }

                    val nextPulse = if (beatAttackRemainingSec > 0f) {
                        beatAttackRemainingSec = (beatAttackRemainingSec - dtSec).coerceAtLeast(0f)
                        stepExponential(
                            current = envelope.beatPulseState.floatValue,
                            target = maxOf(pendingBeatAttackTarget, continuousPulse),
                            dtSec = dtSec,
                            attackTau = PULSE_ATTACK_TAU,
                            releaseTau = PULSE_RELEASE_TAU,
                        )
                    } else {
                        stepExponential(
                            current = envelope.beatPulseState.floatValue,
                            target = continuousPulse,
                            dtSec = dtSec,
                            attackTau = PULSE_ATTACK_TAU,
                            releaseTau = PULSE_RELEASE_TAU,
                        )
                    }
                    val energy = if (live) {
                        (bass * 0.48f + mid * 0.22f + nextPulse * 0.35f).coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                    envelope.bassState.floatValue = bass
                    envelope.midState.floatValue = mid
                    envelope.highState.floatValue = high
                    envelope.energyState.floatValue = energy
                    envelope.moodState.floatValue = mood
                    envelope.beatPulseState.floatValue = nextPulse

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

                    // Single-source mood-paced clock scaled smoothly by user animation speed
                    envelope.shaderTimeState.floatValue += dtSec * safeSpeed
                    val moodFlowSpeed = when {
                        live -> (0.45f + mood * 0.85f + bass * 0.45f + nextPulse * 0.95f).coerceIn(0.42f, 2.45f)
                        playing -> 0.75f
                        else -> 1.0f
                    }
                    envelope.moodFlowTimeState.floatValue += dtSec * moodFlowSpeed * safeSpeed

                    if (playing) {
                        val cookieSpeed = if (live) 10f + mood * 36f + nextPulse * 62f else 18f
                        val glowSpeed = if (live) 24f + mood * 68f + nextPulse * 42f else 44f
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

private const val BAND_ATTACK_TAU = 0.036f
private const val BAND_RELEASE_TAU = 0.22f
private const val MOOD_TAU = 0.55f
private const val PULSE_ATTACK_TAU = 0.020f
private const val PULSE_RELEASE_TAU = 0.24f
private const val BEAT_ATTACK_HOLD_SEC = 0.045f
private const val RIPPLE_SPEED_PER_SEC = 1.25f
private const val RIPPLE_MIN_STRENGTH = 0.30f
private const val CONTINUOUS_RIPPLE_THRESHOLD = 0.52f
private const val CONTINUOUS_RIPPLE_COOLDOWN_SEC = 0.32f
private const val RIPPLE_RETRIGGER_MIN_PROGRESS = 0.52f
