package com.raf.capsuleos.domain.audio

import com.raf.capsuleos.domain.model.AudioBeatState
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure Kotlin FFT spectrum, adaptive onset detector, and slow musical mood/tempo analyzer.
 *
 * Designed to stay accurate under streaming loudness normalization (`-14 LUFS` on Spotify /
 * YouTube Music) and Android `Visualizer.SCALING_MODE_NORMALIZED` AGC pumping by:
 * - Weighting each FFT bin by true track loudness (`loudnessGain`) **before** log spectral flux.
 * - Tracking the 3-bin kick+punch onset band (`35..165 Hz` at 48 kHz / 1024 FFT) with a bass
 *   dominance gate so pure vocal/hi-hat transients never trigger false kick pulses.
 * - Incorporating optional hardware `loudnessJumpDb` deltas from `MeasurementPeakRms` and a
 *   `215 ms` refractory gate to eliminate kick-tail double triggers.
 */
class FftBeatAnalyzer {

    private var smoothedBass = 0f
    private var smoothedMid = 0f
    private var smoothedHigh = 0f
    private var smoothedEnergy = 0f
    private var currentBeatPulse = 0f
    private var lastBeatHitStrength = 0f
    private var beatHitSeq = 0
    private var moodIntensity = 0f

    private var prevLogMags = FloatArray(0)
    private var hasPrevFrame = false
    private var prevKickFlux = 0f

    private val kickFluxHistory = FloatArray(FLUX_WINDOW_SIZE)
    private var fluxHistoryCount = 0
    private var fluxHistoryIndex = 0

    private val onsetTimestampsMs = ArrayDeque<Long>()
    private var emaFullFlux = 0f
    private var emaPercFlux = 0f
    private var lastBeatHitMs = -REFRACTORY_MS
    private var syntheticClockMs = 0L

    /** Resets all running averages, spectral history, onset ring buffers, and envelope state. */
    fun reset() {
        smoothedBass = 0f
        smoothedMid = 0f
        smoothedHigh = 0f
        smoothedEnergy = 0f
        currentBeatPulse = 0f
        lastBeatHitStrength = 0f
        beatHitSeq = 0
        moodIntensity = 0f
        prevLogMags.fill(0f)
        hasPrevFrame = false
        prevKickFlux = 0f
        kickFluxHistory.fill(0f)
        fluxHistoryCount = 0
        fluxHistoryIndex = 0
        onsetTimestampsMs.clear()
        emaFullFlux = 0f
        emaPercFlux = 0f
        lastBeatHitMs = -REFRACTORY_MS
        syntheticClockMs = 0L
    }

    /**
     * Preserves smoothed bands, mood intensity, hit sequence, and onset history across seamless
     * Audio HAL re-attachments while resetting only the previous FFT frame so recovery produces
     * zero synthetic flux spike.
     */
    fun softRecover() {
        hasPrevFrame = false
        prevKickFlux = 0f
    }

    /**
     * Processes one FFT capture frame fused with hardware Peak/RMS amplitude loudness.
     *
     * @param fft Packed FFT bytes returned by `Visualizer.OnDataCaptureListener.onFftDataCapture`.
     * @param samplingRateMilliHz Sampling rate reported in milliHertz (e.g., `48_000_000` for 48 kHz).
     * @param loudnessGain True track loudness factor (`0f..1f`) from `MeasurementPeakRms` + volume dB.
     * @param transientCrest Retained for signature compatibility; time-domain crest no longer inflates
     *   steady acoustic/ballad beat pulses.
     * @param nowElapsedMs Monotonic elapsed timestamp in milliseconds. When `<= 0L`, advances an
     *   internal 50 ms clock for deterministic unit testing.
     * @param loudnessJumpDb Frame-over-EMA hardware source loudness delta in dB (optional).
     * @return Latest [AudioBeatState] snapshot.
     */
    fun analyze(
        fft: ByteArray,
        samplingRateMilliHz: Int,
        loudnessGain: Float = 1f,
        transientCrest: Float = 0f,
        nowElapsedMs: Long = 0L,
        loudnessJumpDb: Float = 0f,
    ): AudioBeatState {
        val binCount = fft.size / 2
        if (binCount < 4) return AudioBeatState.Silent

        val effectiveNowMs = if (nowElapsedMs > 0L) {
            nowElapsedMs
        } else {
            syntheticClockMs += DEFAULT_FRAME_STEP_MS
            syntheticClockMs
        }
        val clampedGain = loudnessGain.coerceIn(0f, 1f)
        val crestFactor = transientCrest.coerceIn(0f, 1f)
        val fluxGainWeight = 0.12 + 0.88 * clampedGain
        val sampleRateHz = (samplingRateMilliHz / 1000.0).coerceAtLeast(8_000.0)
        val hzPerBin = sampleRateHz / fft.size.toDouble()

        if (prevLogMags.size != binCount) {
            prevLogMags = FloatArray(binCount)
            hasPrevFrame = false
        }

        var bassSum = 0.0
        var bassMax = 0.0
        var bassBins = 0
        var midSum = 0.0
        var midMax = 0.0
        var midBins = 0
        var highSum = 0.0
        var highMax = 0.0
        var highBins = 0

        var kickFluxSum = 0.0
        var kickFluxBins = 0
        var percFluxSum = 0.0
        var percFluxBins = 0

        (1 until binCount).forEach { k ->
            val re = fft[2 * k].toDouble()
            val im = fft[2 * k + 1].toDouble()
            val mag = hypot(re, im)
            val freqHz = k * hzPerBin

            // Pre-weight by true loudness before log flux so SCALING_MODE_NORMALIZED AGC noise never spikes
            val effectiveMag = (mag - NOISE_FLOOR_MAG).coerceAtLeast(0.0)
            val scaledMag = effectiveMag * fluxGainWeight
            val logMag = ln(1.0 + scaledMag * FLUX_LOG_SCALE).toFloat()
            val binFlux = if (hasPrevFrame) (logMag - prevLogMags[k]).coerceAtLeast(0f) else 0f
            prevLogMags[k] = logMag

            if (freqHz in KICK_MIN_HZ..KICK_MAX_HZ) {
                kickFluxSum += binFlux
                kickFluxBins++
            }
            if (freqHz in HIGH_MIN_HZ..HIGH_MAX_HZ) {
                percFluxSum += binFlux
                percFluxBins++
            }

            when {
                freqHz < BASS_MIN_HZ -> Unit
                freqHz <= BASS_MAX_HZ -> {
                    bassSum += mag
                    if (mag > bassMax) bassMax = mag
                    bassBins++
                }
                freqHz <= MID_MAX_HZ -> {
                    midSum += mag
                    if (mag > midMax) midMax = mag
                    midBins++
                }
                freqHz <= HIGH_MAX_HZ -> {
                    highSum += mag
                    if (mag > highMax) highMax = mag
                    highBins++
                }
            }
        }
        hasPrevFrame = true

        val rawBass = mapMagnitudeToLevel(blendMeanAndPeak(bassSum, bassBins, bassMax), exponent = 1.45) * clampedGain
        val rawMid = mapMagnitudeToLevel(blendMeanAndPeak(midSum, midBins, midMax), exponent = 1.50) * clampedGain
        val rawHigh = mapMagnitudeToLevel(blendMeanAndPeak(highSum, highBins, highMax), exponent = 1.55) * clampedGain
        val rawEnergy = (rawBass * 0.50f + rawMid * 0.32f + rawHigh * 0.18f).coerceIn(0f, 1f)

        smoothedBass = smoothAsymmetric(smoothedBass, rawBass, attack = 0.68f, release = BAND_RELEASE_ALPHA)
        smoothedMid = smoothAsymmetric(smoothedMid, rawMid, attack = 0.58f, release = BAND_RELEASE_ALPHA)
        smoothedHigh = smoothAsymmetric(smoothedHigh, rawHigh, attack = 0.60f, release = BAND_RELEASE_ALPHA)
        smoothedEnergy = smoothAsymmetric(smoothedEnergy, rawEnergy, attack = 0.58f, release = 0.20f)

        val kickFlux = if (kickFluxBins > 0) (kickFluxSum / kickFluxBins).toFloat() else 0f
        val percFlux = if (percFluxBins > 0) (percFluxSum / percFluxBins).toFloat() else 0f
        val fullFlux = kickFlux * 0.65f + percFlux * 0.35f

        val (meanFlux, stdFlux) = computeFluxStats()
        val baseThreshold = max(MIN_KICK_FLUX_FLOOR, meanFlux + ADAPTIVE_STD_MULTIPLIER * stdFlux)
        val bassDominance = rawBass / (rawBass + rawMid * 0.85f + rawHigh * 0.65f + 0.05f)
        val dominanceMultiplier = if (bassDominance < BASS_DOMINANCE_FLOOR) 1.45f else 1.0f
        val fallingTailMultiplier = if (loudnessJumpDb < -0.8f) 1.25f else 1.0f
        val threshold = baseThreshold * dominanceMultiplier * fallingTailMultiplier

        val hasWarmHistory = fluxHistoryCount >= MIN_HISTORY_WARMUP_FRAMES
        val isSilenceBreakImpulse = kickFlux >= SILENCE_BREAK_KICK_FLUX && meanFlux < 0.08f
        val canTriggerByHistory = hasWarmHistory || isSilenceBreakImpulse
        val isRisingOrCrest = kickFlux >= prevKickFlux * 0.92f
        val refractoryElapsed = (effectiveNowMs - lastBeatHitMs) >= REFRACTORY_MS

        var hitThisFrame = false
        if (clampedGain > MIN_HIT_GAIN &&
            canTriggerByHistory &&
            kickFlux > threshold &&
            isRisingOrCrest &&
            refractoryElapsed
        ) {
            hitThisFrame = true
            lastBeatHitMs = effectiveNowMs
            beatHitSeq++
            val baseExcess = ((kickFlux - threshold) / (threshold * 1.15f + 0.18f)).coerceIn(0.32f, 1f)
            val jumpBoost = if (loudnessJumpDb > 0f) (loudnessJumpDb / 8f).coerceIn(0f, 0.16f) else 0f
            val crestAccent = if (kickFlux > 0.24f) crestFactor * 0.12f else 0f
            val hitStrength = ((baseExcess + jumpBoost + crestAccent).coerceIn(0.32f, 1f) * (0.45f + 0.55f * clampedGain))
                .coerceIn(0f, 1f)
            lastBeatHitStrength = hitStrength
            currentBeatPulse = max(currentBeatPulse, hitStrength)
            onsetTimestampsMs.addLast(effectiveNowMs)
        } else {
            currentBeatPulse = (currentBeatPulse * PULSE_DECAY_PER_FRAME)
                .let { if (it < 0.008f) 0f else it }
        }

        // Record history after evaluating the current frame so sudden kicks aren't masked by themselves
        recordKickFlux(if (hitThisFrame) threshold else kickFlux)
        prevKickFlux = kickFlux

        // Prune onset timestamps outside the 4-second rolling tempo window
        val windowStartMs = effectiveNowMs - ONSET_WINDOW_MS
        while (onsetTimestampsMs.isNotEmpty() && onsetTimestampsMs.first() < windowStartMs) {
            onsetTimestampsMs.removeFirst()
        }
        val onsetDensity = (onsetTimestampsMs.size / FULL_ENERGY_HITS_IN_WINDOW).coerceIn(0f, 1f)
        emaFullFlux = emaFullFlux * (1f - FLUX_EMA_ALPHA) + fullFlux * FLUX_EMA_ALPHA
        emaPercFlux = emaPercFlux * (1f - FLUX_EMA_ALPHA) + percFlux * FLUX_EMA_ALPHA

        val rawMood = (
            onsetDensity * 0.58f +
                (emaFullFlux / 0.95f).coerceIn(0f, 1f) * 0.26f +
                (emaPercFlux / 0.80f).coerceIn(0f, 1f) * 0.16f
            ) * (0.20f + 0.80f * clampedGain)
        moodIntensity = smoothAsymmetric(
            previous = moodIntensity,
            target = rawMood.coerceIn(0f, 1f),
            attack = MOOD_ATTACK_ALPHA,
            release = MOOD_RELEASE_ALPHA,
        )

        return AudioBeatState(
            isLive = true,
            bass = smoothedBass,
            mid = smoothedMid,
            high = smoothedHigh,
            energy = smoothedEnergy,
            beatPulse = currentBeatPulse,
            moodIntensity = moodIntensity,
            beatHitSeq = beatHitSeq,
            beatHitStrength = lastBeatHitStrength,
        )
    }

    private fun recordKickFlux(value: Float) {
        kickFluxHistory[fluxHistoryIndex] = value
        fluxHistoryIndex = (fluxHistoryIndex + 1) % FLUX_WINDOW_SIZE
        if (fluxHistoryCount < FLUX_WINDOW_SIZE) {
            fluxHistoryCount++
        }
    }

    private fun computeFluxStats(): Pair<Float, Float> {
        if (fluxHistoryCount <= 0) return 0f to 0f
        var sum = 0.0
        (0 until fluxHistoryCount).forEach { i ->
            sum += kickFluxHistory[i]
        }
        val mean = (sum / fluxHistoryCount).toFloat()
        var varianceSum = 0.0
        (0 until fluxHistoryCount).forEach { i ->
            val diff = kickFluxHistory[i] - mean
            varianceSum += diff * diff
        }
        val stdDev = sqrt(varianceSum / fluxHistoryCount).toFloat()
        return mean to stdDev
    }

    private fun blendMeanAndPeak(sum: Double, count: Int, peak: Double): Double {
        if (count <= 0) return 0.0
        val mean = sum / count
        return mean * 0.45 + peak * 0.55
    }

    private fun mapMagnitudeToLevel(magnitude: Double, exponent: Double): Float {
        if (magnitude <= NOISE_FLOOR_MAG) return 0f
        val effectiveMag = (magnitude - NOISE_FLOOR_MAG).coerceAtLeast(0.0)
        val logNorm = (ln(1.0 + effectiveMag * LOG_SCALE) / LOG_DENOM).coerceIn(0.0, 1.0)
        return logNorm.pow(exponent).toFloat().coerceIn(0f, 1f)
    }

    private fun smoothAsymmetric(previous: Float, target: Float, attack: Float, release: Float): Float {
        val alpha = if (target >= previous) attack else release
        return (previous + (target - previous) * alpha).coerceIn(0f, 1f)
    }

    private companion object {
        const val NOISE_FLOOR_MAG = 1.0
        const val LOG_SCALE = 0.55
        const val FLUX_LOG_SCALE = 0.25
        val LOG_DENOM = ln(1.0 + 110.0 * LOG_SCALE)

        const val BASS_MIN_HZ = 20.0
        const val BASS_MAX_HZ = 180.0
        const val KICK_MIN_HZ = 35.0
        const val KICK_MAX_HZ = 195.0
        const val MID_MAX_HZ = 2_200.0
        const val HIGH_MIN_HZ = 2_200.0
        const val HIGH_MAX_HZ = 10_000.0

        const val BAND_RELEASE_ALPHA = 0.22f
        const val BASS_DOMINANCE_FLOOR = 0.24f

        const val FLUX_WINDOW_SIZE = 28
        const val MIN_HISTORY_WARMUP_FRAMES = 4
        const val MIN_KICK_FLUX_FLOOR = 0.24f
        const val SILENCE_BREAK_KICK_FLUX = 0.65f
        const val ADAPTIVE_STD_MULTIPLIER = 1.35f
        const val MIN_HIT_GAIN = 0.14f
        const val REFRACTORY_MS = 200L
        const val DEFAULT_FRAME_STEP_MS = 50L
        const val PULSE_DECAY_PER_FRAME = 0.68f

        const val ONSET_WINDOW_MS = 4_000L
        const val FULL_ENERGY_HITS_IN_WINDOW = 8.5f
        const val FLUX_EMA_ALPHA = 0.08f
        const val MOOD_ATTACK_ALPHA = 0.07f
        const val MOOD_RELEASE_ALPHA = 0.032f
    }
}
