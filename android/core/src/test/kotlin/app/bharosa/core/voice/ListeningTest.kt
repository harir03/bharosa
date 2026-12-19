package app.bharosa.core.voice

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListeningTest {

    private val limits = ListenLimits()
    private val chunk = 512 // 32 ms at 16 kHz, Silero's window

    /** Feeds [ms] of speech or silence; returns the first verdict that is not CONTINUE, or CONTINUE. */
    private fun Endpointer.run(ms: Int, speech: Boolean): Verdict {
        var left = limits.samples(ms)
        while (left > 0) {
            val n = minOf(chunk, left)
            left -= n
            val v = feed(n, speech)
            if (v != Verdict.CONTINUE) return v
        }
        return Verdict.CONTINUE
    }

    @Test fun endsAfterSilenceFollowingSpeech() {
        val e = Endpointer(limits)
        assertEquals(Verdict.CONTINUE, e.run(400, false))
        assertEquals(Verdict.CONTINUE, e.run(1500, true))
        assertEquals(Verdict.CONTINUE, e.run(1000, false)) // a pause, not the end
        assertEquals(Verdict.END_OF_SPEECH, e.run(300, false))
        val r = e.range()!!
        // Starts 500 ms before the first speech chunk, ends 300 ms after the last.
        assertEquals(0, r.first) // only 400 ms of lead-in were recorded, so clipped at 0
        assertEquals(e.lastSpeech!! + limits.samples(300), r.last + 1)
    }

    @Test fun pauseThenMoreSpeechKeepsListening() {
        val e = Endpointer(limits)
        e.run(1000, true)
        assertEquals(Verdict.CONTINUE, e.run(1100, false))
        assertEquals(Verdict.CONTINUE, e.run(800, true))
        assertEquals(Verdict.END_OF_SPEECH, e.run(1300, false))
    }

    @Test fun nobodySpeaks() {
        val e = Endpointer(limits)
        assertEquals(Verdict.NO_SPEECH, e.run(7000, false))
        assertNull(e.range())
    }

    @Test fun aClickIsNotSpeech() {
        val e = Endpointer(limits)
        e.run(1000, false)
        e.feed(chunk, true) // 32 ms blip
        assertEquals(Verdict.NO_SPEECH, e.run(6000, false))
        assertNull(e.range())
    }

    @Test fun capsAtTenSeconds() {
        val e = Endpointer(limits)
        assertEquals(Verdict.CAPPED, e.run(12_000, true))
        assertTrue(e.total <= limits.maxSamples + chunk)
        assertEquals(limits.maxSamples, 160_000)
        assertTrue(e.range()!!.last < e.total)
    }

    @Test fun energyGate() {
        assertFalse(isLoud(FloatArray(512)))
        assertTrue(isLoud(FloatArray(512) { if (it % 2 == 0) 0.1f else -0.1f }))
        assertEquals(0.5f, rms(floatArrayOf(0.5f, -0.5f)), 1e-6f)
        assertEquals(0f, rms(FloatArray(0)))
    }

    private val found = AsrLookup.Found("hi", File("/x/asr-hi"), AsrFiles(AsrKind.NEMO_CTC, "tokens.txt", model = "m.onnx"), "asr-hi/m.onnx")

    @Test fun engineChoice() {
        assertEquals(Engine.SHERPA, chooseEngine(found, nativeLibsPresent = true).engine)
        val noModel = chooseEngine(AsrLookup.Missing("no models/asr-te folder"), nativeLibsPresent = true)
        assertEquals(Engine.ANDROID, noModel.engine)
        assertTrue("asr-te" in noModel.why)
        assertEquals(Engine.ANDROID, chooseEngine(found, nativeLibsPresent = false).engine)
        val crashed = chooseEngine(found, nativeLibsPresent = true, lastLoadCrashed = true)
        assertEquals(Engine.ANDROID, crashed.engine)
        assertTrue(ModelLayout.LOADING_MARKER in crashed.why)
        assertEquals(Engine.ANDROID, chooseEngine(found, true, lastLoadError = "bad file").engine)
    }

    @Test fun readoutLine() {
        val t = ListenTiming(Engine.SHERPA, totalMs = 3400, afterSpeechMs = 1450, loadMs = 900, audioMs = 2100, decodeMs = 250)
        assertEquals("Speech to text (sherpa-onnx): 1450 ms after speech ended, 3400 ms from mic open " +
            "(audio 2100 ms, decode 250 ms, model load 900 ms)", t.line())
        assertEquals("Speech to text (Android SpeechRecognizer): 800 ms from mic open", ListenTiming(Engine.ANDROID, 800).line())
    }
}
