package app.bharosa.core.voice

import app.bharosa.core.voice.HoldToTalk.Act as A
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StopWordsTest {
    @Test fun stopInThreeLanguages() {
        for (s in listOf("stop", "Stop!", "please stop", "stop talking", "be quiet", "enough", "stop it Bharosa",
                "ruko", "bas", "bas karo", "ruk jao", "chup", "band karo", "रुको", "बस करो", "बस", "रुक जाइए", "चुप हो जाओ",
                "aapu", "aagu", "aapandi", "chaalu", "ఆపు", "ఆపండి", "ఆగండి", "చాలు", "ఇక చాలు", "ippudu aapu"))
            assertTrue(StopWords.isStop(s), s)
    }

    @Test fun requestsThatHoldAStopWordAreNotStops() {
        for (s in listOf("stop the torch", "calls stop ho gaye", "torch aapu", "torch band karo", "bus kab aayegi",
                "WhatsApp messages stopped coming", "ఫోన్ ఆగిపోయింది", "alarm band karo", "", "  ", "haan"))
            assertFalse(StopWords.isStop(s), s)
        assertFalse(StopWords.isStop(null))
    }

    @Test fun longSentencesAreNotStops() {
        assertFalse(StopWords.isStop("stop stop stop stop stop stop"))
    }
}

class HoldToTalkTest {
    @Test fun shortTapStartsAndKeepsListening() {
        val h = HoldToTalk()
        assertEquals(listOf(A.START), h.down(1000, listening = false, speaking = false))
        assertEquals(A.KEEP, h.up(1200))
    }

    @Test fun holdSendsOnRelease() {
        val h = HoldToTalk()
        h.down(1000, listening = false, speaking = false)
        assertFalse(h.holding(1300))
        assertTrue(h.holding(1000 + HoldToTalk.HOLD_MS))
        assertEquals(A.SEND, h.up(2500))
    }

    @Test fun tapWhileListeningStops() {
        val h = HoldToTalk()
        assertEquals(emptyList(), h.down(1000, listening = true, speaking = false))
        assertEquals(A.STOP, h.up(1100))
        // A long press while listening still stops: it was a press on an open mic.
        h.down(5000, listening = true, speaking = false)
        assertEquals(A.STOP, h.up(7000))
    }

    @Test fun pressWhileSpeakingHushesFirst() {
        val h = HoldToTalk()
        assertEquals(listOf(A.HUSH, A.START), h.down(1000, listening = false, speaking = true))
    }

    @Test fun bounceAndDoubleDownAreIgnored() {
        val h = HoldToTalk()
        h.down(1000, false, false)
        assertEquals(emptyList(), h.down(1050, false, false), "a second down while pressed")
        h.up(1100)
        assertEquals(emptyList(), h.down(1100 + HoldToTalk.BOUNCE_MS - 1, true, false))
        assertEquals(listOf(), h.down(1100 + HoldToTalk.BOUNCE_MS, true, false))
        assertTrue(h.pressed)
    }

    @Test fun upWithoutDownDoesNothing() {
        assertNull(HoldToTalk().up(5))
        assertNull(HoldToTalk().cancel(5))
    }

    @Test fun cancelKeepsSpeech() {
        val h = HoldToTalk()
        h.down(0, false, false)
        assertEquals(A.SEND, h.cancel(HoldToTalk.HOLD_MS + 10))
        h.down(10_000, false, false)
        assertEquals(A.KEEP, h.cancel(10_100))
        h.down(20_000, true, false)
        assertNull(h.cancel(20_100))
    }
}

class EarconTest {
    @Test fun silentAndVibrateBuzzGently() {
        assertTrue(Earcon.cue(Earcon.Ringer.NORMAL).sound)
        for (r in listOf(Earcon.Ringer.SILENT, Earcon.Ringer.VIBRATE)) {
            val c = Earcon.cue(r)
            assertFalse(c.sound, "$r")
            assertTrue(c.vibrateMs in 1..60, "$r ${c.vibrateMs}")
            assertTrue(c.amplitude in 1..127, "gentle, not full strength")
        }
    }

    @Test fun chimeIsShortSoftAndClickFree() {
        for (k in Earcon.Kind.entries) {
            val p = Earcon.pcm(k)
            assertEquals(Earcon.RATE * Earcon.NOTE_MS / 1000 * 2, p.size)
            assertTrue(p.size * 1000 / Earcon.RATE <= 200, "at most 200 ms")
            assertTrue(p.maxOf { abs(it.toInt()) } < Short.MAX_VALUE / 2, "soft")
            assertTrue(abs(p.first().toInt()) < 200 && abs(p.last().toInt()) < 200, "fades in and out")
            assertTrue(p.maxOf { abs(it.toInt()) } > 3000, "audible")
        }
        val (s1, s2) = Earcon.notes(Earcon.Kind.START)
        assertTrue(s2 > s1, "start rises")
        val (t1, t2) = Earcon.notes(Earcon.Kind.STOP)
        assertTrue(t2 < t1, "stop falls")
    }
}
