package app.bharosa.core.setup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SetupItemsTest {

    @Test fun everythingIsCoveredSpeechAndVoiceForAllThreeLanguagesTheModelAndTheCloud() {
        val ids = SetupId.entries
        for (tag in listOf("te-IN", "hi-IN", "en-IN")) {
            assertTrue(ids.any { it.isSpeech && it.langTag == tag }, tag)
            assertTrue(ids.any { it.isVoice && it.langTag == tag }, tag)
        }
        assertTrue(SetupId.GEMMA in ids && SetupId.CLOUD_AI in ids)
    }

    @Test fun checkFindsWhatIsThereAndWhatIsMissing() {
        val s = SetupItems()
        s.checked(SetupId.SPEECH_TE, have = true, canGet = false, nowMs = 1)
        s.checked(SetupId.SPEECH_HI, have = false, canGet = true, nowMs = 1)
        s.checked(SetupId.SPEECH_EN, have = false, canGet = false, nowMs = 1)
        assertEquals(ItemState.READY, s[SetupId.SPEECH_TE].state)
        assertEquals(ItemState.NEEDED, s[SetupId.SPEECH_HI].state)
        assertEquals(ItemState.NOT_POSSIBLE, s[SetupId.SPEECH_EN].state)
        assertFalse(s.settled)
    }

    @Test fun backgroundItemsStartTogetherButVoicePagesOneAtATime() {
        val s = SetupItems()
        for (id in SetupId.entries) s.checked(id, have = false, canGet = true, nowMs = 0)
        val first = s.toStart()
        assertEquals(listOf(SetupId.SPEECH_TE, SetupId.SPEECH_HI, SetupId.SPEECH_EN, SetupId.GEMMA, SetupId.CLOUD_AI, SetupId.VOICE_TE), first)
        first.forEach { assertTrue(s.started(it, 10)) }
        assertEquals(emptyList(), s.toStart(), "a voice page is open: the next waits")
        s.checked(SetupId.VOICE_TE, have = true, canGet = false, nowMs = 20)
        assertEquals(ItemState.DONE, s[SetupId.VOICE_TE].state, "found after being fetched: done, not ready")
        assertEquals(listOf(SetupId.VOICE_HI), s.toStart())
    }

    @Test fun progressFinishFailureAndRetry() {
        val s = SetupItems(listOf(SetupId.GEMMA))
        s.checked(SetupId.GEMMA, false, true, 0)
        assertTrue(s.started(SetupId.GEMMA, 0))
        assertFalse(s.started(SetupId.GEMMA, 1), "already working")
        s.progress(SetupId.GEMMA, 50, 200)
        assertEquals(0.25f, s[SetupId.GEMMA].progress)
        assertEquals(0.25f, s.overall)
        assertTrue(SetupWords.line(s[SetupId.GEMMA]).en.contains("25%"))
        s.finished(SetupId.GEMMA, ok = false, reason = FailReason.NO_SPACE, nowMs = 5)
        assertEquals(ItemState.FAILED, s[SetupId.GEMMA].state)
        assertTrue(s.settled)
        assertEquals(listOf(SetupId.GEMMA), s.failed)
        assertTrue(SetupWords.settledSay(s).en.contains("Gemma"))
        assertTrue(s.retry(SetupId.GEMMA))
        assertEquals(ItemState.NEEDED, s[SetupId.GEMMA].state)
        assertTrue(s.started(SetupId.GEMMA, 6))
        assertEquals(2, s[SetupId.GEMMA].tries)
        s.finished(SetupId.GEMMA, ok = true, nowMs = 7)
        assertEquals(ItemState.DONE, s[SetupId.GEMMA].state)
        assertNull(s[SetupId.GEMMA].reason)
        assertEquals(1f, s.overall)
        assertTrue(SetupWords.settledSay(s).en.startsWith("Everything is ready"))
    }

    @Test fun aLateItemTimesOut() {
        val s = SetupItems(listOf(SetupId.CLOUD_AI, SetupId.SPEECH_HI))
        s.checked(SetupId.CLOUD_AI, false, true, 0); s.started(SetupId.CLOUD_AI, 0)
        s.checked(SetupId.SPEECH_HI, false, true, 0); s.started(SetupId.SPEECH_HI, 0)
        assertEquals(listOf(SetupId.CLOUD_AI), s.tick(SetupItems.limitMs(SetupId.CLOUD_AI) + 1))
        assertEquals(FailReason.TIMED_OUT, s[SetupId.CLOUD_AI].reason)
        assertEquals(ItemState.WORKING, s[SetupId.SPEECH_HI].state)
    }

    @Test fun aCheckWhileWorkingDoesNotUndoTheWorkAndSkipSettles() {
        val s = SetupItems(listOf(SetupId.SPEECH_TE, SetupId.VOICE_EN))
        s.checked(SetupId.SPEECH_TE, false, true, 0); s.started(SetupId.SPEECH_TE, 0)
        s.checked(SetupId.SPEECH_TE, false, true, 1)
        assertEquals(ItemState.WORKING, s[SetupId.SPEECH_TE].state)
        s.checked(SetupId.VOICE_EN, false, true, 0)
        s.skip(SetupId.VOICE_EN); s.skip(SetupId.SPEECH_TE)
        assertTrue(s.settled)
        assertEquals(2, s.readout().size)
    }

    @Test fun everyLineInThreeScripts() {
        for (id in SetupId.entries) for (st in ItemState.entries) {
            val t = SetupWords.line(SetupItem(id, st, reason = if (st == ItemState.FAILED) FailReason.NO_NETWORK else null))
            assertTrue(t.hi.any { it in '\u0900'..'\u097F' } && t.te.any { it in '\u0C00'..'\u0C7F' }, "$id $st $t")
            val l = SetupWords.label(id)
            assertTrue(l.hi.any { it in '\u0900'..'\u097F' } && l.te.any { it in '\u0C00'..'\u0C7F' }, "$id $l")
        }
    }

    @Test fun gemmaDownloadGoesWhereAPushedFileGoesAndNeverKeepsAHalfFile() {
        assertTrue(GemmaDownload.URL.startsWith(app.bharosa.core.model.ModelFile.PAGE + "/resolve/main/"))
        assertTrue(GemmaDownload.URL.endsWith(".litertlm"))
        assertEquals("models/gemma-4-E2B-it.litertlm", GemmaDownload.TARGET)
        assertTrue(GemmaDownload.PARTIAL != GemmaDownload.TARGET)
        assertFalse(GemmaDownload.keep(10L * 1024 * 1024))
        assertTrue(GemmaDownload.keep(3L * 1024 * 1024 * 1024))
        assertNull(GemmaDownload.end(GemmaDownload.STATUS_RUNNING, 0))
        assertEquals(true to null, GemmaDownload.end(GemmaDownload.STATUS_SUCCESSFUL, 0))
        assertEquals(false to FailReason.NO_SPACE, GemmaDownload.end(GemmaDownload.STATUS_FAILED, GemmaDownload.ERROR_INSUFFICIENT_SPACE))
    }
}
