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
 * Designed to stay accurate under streaming loudness normalization (e.g., `-14 LUFS` on Spotify /
 * YouTube Music) and high-crest acoustic tracks by separating:
 * - **Kick onset band (`30..110 Hz`)** using half-wave rectified log spectral flux with an
 *   adaptive rolling threshold (`mean + k * stdDev`) and a refractory gate (`190 ms`).
 * - **Frequency band shapes (`bass` `20..180 Hz`, `mid` `180..2_200 Hz`, `high` `2_200..10_000 Hz`)**
 *   for smooth EQ and aurora wave motion without polluting [AudioBeatState.beatPulse].
 * - **Slow mood / rhythmic intensity (`moodIntensity`)** computed from a 4-second rolling onset
 *   density and smoothed spectral flux so calm ballads stay meditative while energetic drops surge.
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
     * @return Latest [AudioBeatState] snapshot.
     */
    fun analyze(
        fft: ByteArray,
        samplingRateMilliHz: Int,
        loudnessGain: Float = 1f,
        transientCrest: Float = 0f,
        nowElapsedMs: Long = 0L,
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

            val effectiveMag = (mag - NOISE_FLOOR_MAG).coerceAtLeast(0.0)
            val logMag = ln(1.0 + effectiveMag * FLUX_LOG_SCALE).toFloat()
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

        smoothedBass = smoothAsymmetric(smoothedBass, rawBass, attack = 0.72f, release = 0.28f)
        smoothedMid = smoothAsymmetric(smoothedMid, rawMid, attack = 0.62f, release = 0.26f)
        smoothedHigh = smoothAsymmetric(smoothedHigh, rawHigh, attack = 0.65f, release = 0.28f)
        smoothedEnergy = smoothAsymmetric(smoothedEnergy, rawEnergy, attack = 0.62f, release = 0.24f)

        val kickFlux = if (kickFluxBins > 0) (kickFluxSum / kickFluxBins).toFloat() else 0f
        val percFlux = if (percFluxBins > 0) (percFluxSum / percFluxBins).toFloat() else 0f
        val fullFlux = kickFlux * 0.65f + percFlux * 0.35f

        val (meanFlux, stdFlux) = computeFluxStats()
        val threshold = max(MIN_KICK_FLUX_FLOOR, meanFlux + ADAPTIVE_STD_MULTIPLIER * stdFlux)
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
            // Minor crest accent is gated strictly on confirmed percussive kick hits
            val crestAccent = if (kickFlux > 0.18f) crestFactor * 0.14f else 0f
            val hitStrength = ((baseExcess + crestAccent).coerceIn(0.32f, 1f) * (0.45f + 0.55f * clampedGain))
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
            onsetDensity * 0.54f +
                (emaFullFlux / 0.85f).coerceIn(0f, 1f) * 0.28f +
                (emaPercFlux / 0.70f).coerceIn(0f, 1f) * 0.18f
            ) * (0.30f + 0.70f * clampedGain)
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
        const val KICK_MIN_HZ = 30.0
        const val KICK_MAX_HZ = 110.0
        const val MID_MAX_HZ = 2_200.0
        const val HIGH_MIN_HZ = 2_200.0
        const val HIGH_MAX_HZ = 10_000.0

        const val FLUX_WINDOW_SIZE = 28
        const val MIN_HISTORY_WARMUP_FRAMES = 4
        const val MIN_KICK_FLUX_FLOOR = 0.28f
        const val SILENCE_BREAK_KICK_FLUX = 0.65f
        const val ADAPTIVE_STD_MULTIPLIER = 1.50f
        const val MIN_HIT_GAIN = 0.08f
        const val REFRACTORY_MS = 190L
        const val DEFAULT_FRAME_STEP_MS = 50L
        const val PULSE_DECAY_PER_FRAME = 0.68f

        const val ONSET_WINDOW_MS = 4_000L
        const val FULL_ENERGY_HITS_IN_WINDOW = 8.5f
        const val FLUX_EMA_ALPHA = 0.08f
        const val MOOD_ATTACK_ALPHA = 0.08f
        const val MOOD_RELEASE_ALPHA = 0.035f
    }
}
