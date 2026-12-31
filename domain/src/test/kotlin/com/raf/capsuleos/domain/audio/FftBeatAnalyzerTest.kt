package com.raf.capsuleos.domain.audio

import com.raf.capsuleos.domain.model.AudioBeatState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FftBeatAnalyzerTest {

    @Test
    fun `given silent fft frame, when analyzed, then emits live state with zero energy and pulse`() {
        val analyzer = FftBeatAnalyzer()
        val silentFft = ByteArray(1024)

        val state = analyzer.analyze(silentFft, samplingRateMilliHz = 48_000_000, loudnessGain = 0f)

        assertTrue(state.isLive)
        assertEquals(0f, state.bass, 0.001f)
        assertEquals(0f, state.mid, 0.001f)
        assertEquals(0f, state.high, 0.001f)
        assertEquals(0f, state.energy, 0.001f)
        assertEquals(0f, state.beatPulse, 0.001f)
    }

    @Test
    fun `given quiet relaxing music with low loudnessGain, when analyzed, then stays calm and never hits max`() {
        val analyzer = FftBeatAnalyzer()
        // Normalized FFT has moderate bins, but true track loudnessGain is low (0.24 = relaxing track)
        val normalizedFrame = ByteArray(1024).apply {
            this[2] = 45
            this[3] = 20
            this[4] = 50
            this[5] = 15
            this[20] = 40
            this[21] = 18
        }

        var latest = AudioBeatState.Silent
        repeat(6) {
            latest = analyzer.analyze(normalizedFrame, samplingRateMilliHz = 48_000_000, loudnessGain = 0.24f)
        }

        assertTrue("Quiet bass should stay low (< 0.25) but was ${latest.bass}", latest.bass in 0.05f..0.25f)
        assertTrue("Quiet beatPulse should stay calm (< 0.25) but was ${latest.beatPulse}", latest.beatPulse < 0.25f)
        assertTrue("Quiet energy should stay calm (< 0.25) but was ${latest.energy}", latest.energy < 0.25f)
    }

    @Test
    fun `given strong bass impulse at high loudnessGain, when analyzed, then triggers high beat pulse and decays on silence`() {
        val analyzer = FftBeatAnalyzer()
        val silent = ByteArray(1024)
        repeat(5) { analyzer.analyze(silent, samplingRateMilliHz = 48_000_000, loudnessGain = 0f) }

        val kickFrame = ByteArray(1024).apply {
            this[2] = 105
            this[3] = 60
            this[4] = 115
            this[5] = 55
            this[6] = 95
            this[7] = 45
            this[8] = 80
            this[9] = 40
        }
        val hitState = analyzer.analyze(kickFrame, samplingRateMilliHz = 48_000_000, loudnessGain = 0.95f)
        assertTrue("Expected bass > 0.60 but was ${hitState.bass}", hitState.bass > 0.60f)
        assertTrue("Expected beatPulse > 0.70 but was ${hitState.beatPulse}", hitState.beatPulse > 0.70f)

        val decay1 = analyzer.analyze(silent, samplingRateMilliHz = 48_000_000, loudnessGain = 0f)
        val decay2 = analyzer.analyze(silent, samplingRateMilliHz = 48_000_000, loudnessGain = 0f)
        assertTrue(decay1.beatPulse < hitState.beatPulse)
        assertTrue(decay2.beatPulse < decay1.beatPulse)
    }

    @Test
    fun `given active playback when softRecover runs after HAL reattach, then preserves smoothed bands without spike`() {
        val analyzer = FftBeatAnalyzer()
        val grooveFrame = ByteArray(1024).apply {
            this[2] = 60
            this[3] = 25
            this[4] = 65
            this[5] = 30
            this[18] = 50
            this[19] = 20
        }
        var steady = AudioBeatState.Silent
        repeat(6) {
            steady = analyzer.analyze(grooveFrame, samplingRateMilliHz = 48_000_000, loudnessGain = 0.50f)
        }

        analyzer.softRecover()
        val recovered = analyzer.analyze(grooveFrame, samplingRateMilliHz = 48_000_000, loudnessGain = 0.50f)

        assertEquals(steady.bass, recovered.bass, 0.05f)
        assertTrue("Recovered pulse should not synthetic-spike above steady+0.05", recovered.beatPulse <= steady.beatPulse + 0.05f)
    }

    @Test
    fun `given too small fft buffer, when analyzed, then returns silent safely`() {
        val analyzer = FftBeatAnalyzer()
        assertEquals(AudioBeatState.Silent, analyzer.analyze(ByteArray(4), 48_000_000))
    }

    @Test
    fun `given loud steady mellow harmonic with high crest, when analyzed over 20 frames, then stays calm with zero hits`() {
        val analyzer = FftBeatAnalyzer()
        // Sustained warm bass/mid pad normalized high (-14 LUFS loudness) without sudden kick onset
        val mellowFrame = ByteArray(1024).apply {
            this[2] = 75
            this[3] = 20
            this[4] = 80
            this[5] = 22
            this[16] = 60
            this[17] = 18
        }

        var latest = AudioBeatState.Silent
        repeat(20) { idx ->
            latest = analyzer.analyze(
                fft = mellowFrame,
                samplingRateMilliHz = 48_000_000,
                loudnessGain = 0.85f,
                transientCrest = 0.70f,
                nowElapsedMs = (idx + 1) * 50L,
            )
        }

        assertEquals("Steady mellow track must not emit beat hits", 0, latest.beatHitSeq)
        assertTrue("Expected beatPulse < 0.05 but was ${latest.beatPulse}", latest.beatPulse < 0.05f)
        assertTrue("Expected moodIntensity < 0.15 but was ${latest.moodIntensity}", latest.moodIntensity < 0.15f)
    }

    @Test
    fun `given rhythmic kicks every 450ms, when analyzed, then increments beatHitSeq cleanly and raises moodIntensity`() {
        val analyzer = FftBeatAnalyzer()
        val silent = ByteArray(1024)
        val kick = ByteArray(1024).apply {
            this[2] = 110
            this[3] = 55
            this[4] = 115
            this[5] = 60
        }

        var latest = AudioBeatState.Silent
        var elapsedMs = 0L
        var expectedHits = 0
        repeat(10) {
            repeat(8) {
                elapsedMs += 50L
                latest = analyzer.analyze(silent, 48_000_000, loudnessGain = 0.65f, nowElapsedMs = elapsedMs)
            }
            elapsedMs += 50L
            latest = analyzer.analyze(kick, 48_000_000, loudnessGain = 0.95f, nowElapsedMs = elapsedMs)
            expectedHits++
        }

        assertEquals("Expected one beatHitSeq increment per kick", expectedHits, latest.beatHitSeq)
        assertTrue("Expected moodIntensity > 0.35 but was ${latest.moodIntensity}", latest.moodIntensity > 0.35f)
    }

    @Test
    fun `given rapid second kick within 190ms refractory window, when analyzed, then does not double-trigger`() {
        val analyzer = FftBeatAnalyzer()
        val silent = ByteArray(1024)
        val kick = ByteArray(1024).apply {
            this[2] = 110
            this[3] = 55
            this[4] = 115
            this[5] = 60
        }

        repeat(5) { idx ->
            analyzer.analyze(silent, 48_000_000, loudnessGain = 0.0f, nowElapsedMs = (idx + 1) * 50L)
        }
        val firstHit = analyzer.analyze(kick, 48_000_000, loudnessGain = 0.95f, nowElapsedMs = 300L)
        assertEquals(1, firstHit.beatHitSeq)

        analyzer.analyze(silent, 48_000_000, loudnessGain = 0.0f, nowElapsedMs = 350L)
        val rapidSecond = analyzer.analyze(kick, 48_000_000, loudnessGain = 0.95f, nowElapsedMs = 420L)
        assertEquals("Kick within 190ms refractory window must be ignored", 1, rapidSecond.beatHitSeq)

        analyzer.analyze(silent, 48_000_000, loudnessGain = 0.0f, nowElapsedMs = 470L)
        val validNext = analyzer.analyze(kick, 48_000_000, loudnessGain = 0.95f, nowElapsedMs = 520L)
        assertEquals("Kick after 190ms refractory window should trigger", 2, validNext.beatHitSeq)
    }

    @Test
    fun `given quiet normalized agc pumping, when analyzed, then emits zero beat hits and calm mood`() {
        val analyzer = FftBeatAnalyzer()
        val silent = ByteArray(1024)
        val agcNoisy = ByteArray(1024).apply {
            this[2] = 95
            this[3] = 50
            this[4] = 100
            this[5] = 45
            this[16] = 80
            this[17] = 40
        }

        var latest = AudioBeatState.Silent
        var elapsedMs = 0L
        repeat(12) {
            elapsedMs += 50L
            analyzer.analyze(silent, 48_000_000, loudnessGain = 0.12f, nowElapsedMs = elapsedMs)
            elapsedMs += 50L
            latest = analyzer.analyze(agcNoisy, 48_000_000, loudnessGain = 0.12f, nowElapsedMs = elapsedMs)
        }

        assertEquals("Quiet AGC pumping must not emit beat hits", 0, latest.beatHitSeq)
        assertTrue("Expected calm mood (< 0.10) but was ${latest.moodIntensity}", latest.moodIntensity < 0.10f)
    }

    @Test
    fun `given strong mid and high vocal transient with zero bass, when analyzed, then emits zero kick hits`() {
        val analyzer = FftBeatAnalyzer()
        val silent = ByteArray(1024)
        val vocalFrame = ByteArray(1024).apply {
            // 20 * 46.875Hz = 937.5Hz (mid), 80 * 46.875Hz = 3750Hz (high)
            this[40] = 115
            this[41] = 60
            this[42] = 110
            this[43] = 55
            this[160] = 105
            this[161] = 50
        }

        var latest = AudioBeatState.Silent
        var elapsedMs = 0L
        repeat(8) {
            elapsedMs += 50L
            analyzer.analyze(silent, 48_000_000, loudnessGain = 0.85f, nowElapsedMs = elapsedMs)
            elapsedMs += 50L
            latest = analyzer.analyze(vocalFrame, 48_000_000, loudnessGain = 0.85f, nowElapsedMs = elapsedMs)
        }

        assertEquals("Pure mid/high vocal transient must not trigger kick beat hits", 0, latest.beatHitSeq)
    }

    @Test
    fun `given moderate rhythmic kicks over steady bassline, when analyzed, then emits beat hits and pulse`() {
        val analyzer = FftBeatAnalyzer()
        val basslineFrame = ByteArray(1024).apply {
            // Steady bass bed at bin 2 (~93.75Hz)
            this[4] = 48
            this[5] = 20
        }
        val kickOverBassFrame = ByteArray(1024).apply {
            // Punchy kick + bass spanning bins 1..3 (~47..141Hz) plus steady bed
            this[2] = 65
            this[3] = 28
            this[4] = 98
            this[5] = 45
            this[6] = 68
            this[7] = 30
        }

        var elapsedMs = 0L
        repeat(8) {
            elapsedMs += 50L
            analyzer.analyze(basslineFrame, 48_000_000, loudnessGain = 0.72f, nowElapsedMs = elapsedMs)
        }

        var hitCount = 0
        var maxPulse = 0f
        repeat(6) {
            elapsedMs += 50L
            val kick = analyzer.analyze(kickOverBassFrame, 48_000_000, loudnessGain = 0.72f, nowElapsedMs = elapsedMs)
            hitCount = kick.beatHitSeq
            if (kick.beatPulse > maxPulse) maxPulse = kick.beatPulse
            repeat(8) {
                elapsedMs += 50L
                analyzer.analyze(basslineFrame, 48_000_000, loudnessGain = 0.72f, nowElapsedMs = elapsedMs)
            }
        }

        assertTrue("Expected rhythmic kicks over steady bassline to trigger hits (got $hitCount)", hitCount >= 3)
        assertTrue("Expected beatPulse to rise meaningfully on kicks (got $maxPulse)", maxPulse >= 0.30f)
    }
}
