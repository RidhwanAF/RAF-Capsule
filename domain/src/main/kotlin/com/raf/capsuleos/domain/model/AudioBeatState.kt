package com.raf.capsuleos.domain.model

/**
 * Real-time audio spectrum and beat-reactive telemetry sampled from the global output mix
 * while the expanded media player card is actively playing.
 *
 * @property isLive True while live FFT capture is actively streaming audio frames.
 * @property bass Normalized sub-bass / low-end energy (`0f..1f`).
 * @property mid Normalized vocal / harmonic mid-range energy (`0f..1f`).
 * @property high Normalized hi-hat / treble energy (`0f..1f`).
 * @property energy Perceptual overall loudness energy (`0f..1f`).
 * @property beatPulse Transient beat-onset pulse (`0f..1f`) decaying smoothly after each real kick hit.
 * @property moodIntensity Slow 3-5 second rolling tempo/rhythmic-intensity score (`0f..1f`).
 *   Calm/mellow tracks remain gentle (`0.05..0.25`) while energetic/EDM tracks rise toward `0.65..1.0`.
 * @property beatHitSeq Monotonic sequence counter incremented only on genuine adaptive-threshold beat hits.
 * @property beatHitStrength Normalized strength (`0f..1f`) of the latest discrete beat onset hit.
 */
data class AudioBeatState(
    val isLive: Boolean = false,
    val bass: Float = 0f,
    val mid: Float = 0f,
    val high: Float = 0f,
    val energy: Float = 0f,
    val beatPulse: Float = 0f,
    val moodIntensity: Float = 0f,
    val beatHitSeq: Int = 0,
    val beatHitStrength: Float = 0f,
) {
    companion object {
        val Silent = AudioBeatState()
    }
}
