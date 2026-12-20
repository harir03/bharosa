package app.bharosa.core.entry

import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VoiceLevelTest {
    @Test fun rmsDbMapsToZeroToOne() {
        assertEquals(0f, VoiceLevel.fromRmsDb(-2f))
        assertEquals(1f, VoiceLevel.fromRmsDb(12f))
        assertEquals(0.5f, VoiceLevel.fromRmsDb(5f), 0.001f)
        assertEquals(0f, VoiceLevel.fromRmsDb(Float.NaN))
    }

    @Test fun samplesSilenceSpeechAndShout() {
        assertEquals(0f, VoiceLevel.fromSamples(FloatArray(1600)))
        val speech = FloatArray(1600) { (0.05 * sin(it * 0.3)).toFloat() }
        val l = VoiceLevel.fromSamples(speech)
        assertTrue(l in 0.3f..0.9f, "ordinary speech is in the middle: $l")
        assertEquals(1f, VoiceLevel.fromSamples(FloatArray(1600) { if (it % 2 == 0) 0.9f else -0.9f }))
        assertEquals(0f, VoiceLevel.fromSamples(FloatArray(0)))
    }

    @Test fun pcm16MatchesFloat() {
        val f = FloatArray(800) { (0.05 * sin(it * 0.3)).toFloat() }
        val s = ShortArray(800) { (f[it] * 32768).toInt().toShort() }
        assertEquals(VoiceLevel.fromSamples(f), VoiceLevel.fromPcm16(s), 0.01f)
    }
}

class VoiceBarsTest {
    @Test fun loudVoiceRaisesTheMiddleBarMost() {
        val b = VoiceBars()
        assertTrue(b.level(1f, 0))
        b.advance(400)
        assertTrue(b.heights[2] >= b.heights[0], "middle at least as tall as the edge")
        assertTrue(b.heights.all { it in 0f..1f })
        assertTrue(b.heights[2] > 0.5f)
    }

    @Test fun silenceSettlesToRest() {
        val b = VoiceBars()
        b.level(0.8f, 0); b.advance(300)
        b.level(0f, 300)
        var t = 300L
        while (b.advance(t) && t < 2000) t += 16
        assertTrue(b.heights.all { it == 0f })
        assertFalse(b.advance(t + 100), "at rest: no more frames")
        assertEquals(VoiceBars.MIN_SHARE, b.drawn(2), "bars stay visible at rest")
    }

    @Test fun silenceFromRestNeedsNoFrames() {
        assertFalse(VoiceBars().level(0f, 0))
    }

    @Test fun motionIsSmoothAndIndependentOfFrameRate() {
        fun run(interval: Long): FloatArray {
            val b = VoiceBars()
            b.bands(floatArrayOf(1f, .5f, 0f, .25f, .75f), 0)
            for (ms in 1L..128L) if (ms % interval == 0L) b.advance(ms)
            return b.heights
        }
        val h16 = run(16)
        val h8 = run(8)
        for (i in h16.indices) assertEquals(h16[i], h8[i], 0.001f)
        val b = VoiceBars()
        b.bands(floatArrayOf(0f, 0f, 1f, 0f, 0f), 0)
        var prev = 0f
        for (f in 1..25) { b.advance(f * 17L); assertTrue(abs(b.heights[2] - prev) < .13f); prev = b.heights[2] }
    }

    @Test fun resetStopsAtOnce() {
        val b = VoiceBars(); b.level(1f, 0); b.advance(100); b.reset()
        assertTrue(b.heights.all { it == 0f }); assertFalse(b.advance(200))
    }
}
