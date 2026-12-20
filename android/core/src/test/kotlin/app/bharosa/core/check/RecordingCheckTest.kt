package app.bharosa.core.check

import app.bharosa.core.trusted.Channel
import app.bharosa.core.trusted.Relation
import app.bharosa.core.trusted.TrustedMessage
import app.bharosa.core.trusted.TrustedPerson
import app.bharosa.core.ui.CheckVerdict
import app.bharosa.core.ui.ScreenWords
import app.bharosa.core.ui.Tone
import app.bharosa.core.ui.TrustedAsk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecordingCheckTest {
    private fun bytes(s: String, pad: Int = 64): ByteArray = (s.toByteArray(Charsets.ISO_8859_1) + ByteArray(pad))
    private fun box(brand: String) = byteArrayOf(0, 0, 0, 0x18) + bytes("ftyp$brand")
    private val ogg = bytes("OggS\u0000\u0002")
    private val m4a = box("M4A ")
    private val mp4 = box("isom")

    @Test fun kindFromTheShareType() {
        assertEquals(MediaKind.AUDIO, RecordingCheck.kindOf("audio/ogg; codecs=opus"))
        assertEquals(MediaKind.AUDIO, RecordingCheck.kindOf("application/ogg"))
        assertEquals(MediaKind.VIDEO, RecordingCheck.kindOf("video/mp4"))
        assertNull(RecordingCheck.kindOf("image/jpeg"))
        assertNull(RecordingCheck.kindOf(null))
    }

    @Test fun onlySoundAndVideoBytesCount() {
        for (b in listOf(ogg, m4a, mp4, bytes("ID3\u0004"), bytes("#!AMR\n"), bytes("fLaC"), bytes("RIFF\u0000\u0000\u0000\u0000WAVEfmt "),
            byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte()) + ByteArray(20), byteArrayOf(0xFF.toByte(), 0xFB.toByte()) + ByteArray(20),
            byteArrayOf(0xFF.toByte(), 0xF1.toByte()) + ByteArray(20)))
            assertTrue(RecordingCheck.isRecording(b), String(b, Charsets.ISO_8859_1).take(12))
        // Pictures, HEIC included (it shares MP4's box), text and a step log are never attached as a recording.
        for (b in listOf(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) + ByteArray(20), bytes("\u0089PNG\r\n"), box("heic"), box("avif"), box("mif1"),
            bytes("{\"t\":\"step\"}"), bytes("hello there, this is text"), ByteArray(4)))
            assertFalse(RecordingCheck.isRecording(b))
    }

    @Test fun sizeRule() {
        assertTrue(RecordingCheck.fits(1))
        assertTrue(RecordingCheck.fits(64L * 1024 * 1024))
        assertFalse(RecordingCheck.fits(64L * 1024 * 1024 + 1))
        assertFalse(RecordingCheck.fits(0))
        assertFalse(RecordingCheck.fits(-1), "unknown size: not attached")
        val big = RecordingCheck.check(MediaKind.AUDIO, null, ogg, ByteArray(0), 70L * 1024 * 1024, readWhole = false)
        assertTrue(big.tooBig)
        assertFalse(big.attachable)
        assertTrue("too big" in big.readout)
        val ok = RecordingCheck.check(MediaKind.AUDIO, null, ogg, ByteArray(0), 300_000, readWhole = true)
        assertTrue(ok.attachable)
        assertFalse(RecordingCheck.check(MediaKind.AUDIO, null, bytes("not audio at all"), ByteArray(0), 300, readWhole = true).attachable)
        assertFalse(RecordingCheck.check(MediaKind.AUDIO, null, ogg, ByteArray(0), 300, readWhole = false).attachable, "a copy cut short is never sent")
    }

    @Test fun labelsAreReadNotGuessed() {
        assertEquals(RecordingCheck.Label.NO_LABEL, RecordingCheck.labels(ogg).label)
        val eleven = RecordingCheck.labels(bytes("ID3\u0004\u0000TSSE\u0000\u0000ElevenLabs v2"))
        assertEquals(RecordingCheck.Label.MADE_BY_AI, eleven.label)
        assertEquals("ElevenLabs", eleven.tool)
        // MP4 keeps tags at the end: the tail is searched too.
        val tail = RecordingCheck.labels(mp4, bytes("moov....udta....Made with Google AI"))
        assertEquals("Google AI", tail.tool)
        val iptc = RecordingCheck.labels(bytes("<x:xmpmeta>http://cv.iptc.org/newscodes/digitalsourcetype/trainedAlgorithmicMedia</x:xmpmeta>"))
        assertEquals(RecordingCheck.Label.MADE_BY_AI, iptc.label)
        assertEquals(RecordingCheck.Label.CREDENTIALS_NO_AI, RecordingCheck.labels(bytes("uuid....jumb....c2pa.claim")).label)
    }

    @Test fun theSheetSaysItCannotTellAndChecksTheCaption() {
        val plain = RecordingCheck.check(MediaKind.AUDIO, null, ogg, ByteArray(0), 1000, readWhole = true)
        assertEquals(RecordingCheck.CANT_TELL, RecordingCheck.lines(plain).first())
        assertEquals("I can't tell from the sound whether this is real or made by AI. Ask someone you trust.", RecordingCheck.CANT_TELL.en)
        assertNull(plain.scam)
        val v = CheckVerdict.of(plain)
        assertEquals(Tone.PLAIN, v.tone)
        assertEquals(RecordingCheck.CANT_TELL_TITLE, v.title)
        assertTrue(RecordingCheck.CANT_TELL in v.reasons)

        val scam = RecordingCheck.check(MediaKind.AUDIO, "URGENT: your son is in police custody. Send 50000 rupees now to this UPI, don't tell anyone",
            ogg, ByteArray(0), 1000, readWhole = true)
        val sv = CheckVerdict.of(scam)
        assertTrue(scam.scam != null && scam.scam!!.verdict != ScamCheck.Verdict.NO_SIGNS, scam.readout)
        assertTrue(sv.tone == Tone.BAD || sv.tone == Tone.WARN)
        assertTrue(RecordingCheck.words(scam).en.startsWith(RecordingCheck.CANT_TELL.en))
        assertFalse("50000" in scam.readout, "the log never holds the caption")

        val video = RecordingCheck.check(MediaKind.VIDEO, null, mp4, bytes("Made with Sora"), 1000, readWhole = true)
        assertEquals(RecordingCheck.Label.MADE_BY_AI, video.labels.label)
        assertEquals(RecordingCheck.AI_TITLE, CheckVerdict.of(video).title)
        assertTrue("video" in RecordingCheck.lines(video).first().en)
        assertTrue(RecordingCheck.CANT_TELL_VIDEO.en.contains("picture"))
    }

    @Test fun everyLineInThreeLanguages() {
        val all = listOf(RecordingCheck.CANT_TELL, RecordingCheck.CANT_TELL_VIDEO, RecordingCheck.VOICE_TIP, RecordingCheck.TITLE, RecordingCheck.TITLE_VIDEO,
            RecordingCheck.CANT_TELL_TITLE, RecordingCheck.AI_TITLE, RecordingCheck.CAPTION_HEAD, RecordingCheck.TOO_BIG, RecordingCheck.COULD_NOT_OPEN,
            RecordingCheck.SHARE_A_RECORDING, RecordingCheck.madeByAi(MediaKind.AUDIO, "X"), TrustedMessage.RECORDING_ASK, TrustedMessage.SCREENSHOT_NOTE,
            ScreenWords.PICK_PHOTO_OR_RECORDING, ScreenWords.OFTEN_AI)
        for (w in all) {
            assertTrue(w.en.isNotBlank() && w.hi.any { it in '\u0900'..'\u097F' } && w.te.any { it in '\u0C00'..'\u0C7F' }, w.en)
        }
        assertTrue("recording" in ScreenWords.OFTEN_AI.en && "photo" in ScreenWords.OFTEN_AI.en && "message" in ScreenWords.OFTEN_AI.en)
    }

    @Test fun messageForATrustedPerson() {
        val r = RecordingCheck.check(MediaKind.AUDIO, "Your OTP is 482913. Share it with the caller", ogg, ByteArray(0), 1000, readWhole = true)
        val en = TrustedMessage.forRecording(MediaKind.AUDIO, r, "en-IN")
        assertTrue(en.startsWith("I got this recording. Is it real or made by AI? Is it a scam? Reply Real, AI or Scam."), en)
        assertFalse("482913" in en, "a code is never passed on: $en")
        assertTrue("Share it with the caller" in en)
        val hi = TrustedMessage.forRecording(MediaKind.AUDIO, null, "hi-IN")
        assertTrue(hi.startsWith("मुझे यह रिकॉर्डिंग मिली है।") && "AI" in hi)
        val te = TrustedMessage.forRecording(MediaKind.VIDEO, null, "te-IN", attached = false)
        assertTrue(te.startsWith("నాకు ఈ వీడియో వచ్చింది.") && "విడిగా" in te, te)
        val en2 = TrustedMessage.forRecording(MediaKind.AUDIO, null, "en", attached = false)
        assertTrue("separately" in en2)
        val ai = RecordingCheck.check(MediaKind.AUDIO, null, bytes("ID3 ElevenLabs"), ByteArray(0), 1000, readWhole = true)
        assertTrue("label" in TrustedMessage.forRecording(MediaKind.AUDIO, ai, "en"))
        assertTrue(TrustedAsk.message(TrustedAsk.About.RECORDING, "en").startsWith("I got this recording."))
        val ravi = TrustedPerson("Ravi", Relation.SON, Channel.WHATSAPP, "9849012345")
        val log = TrustedMessage.logRecording(ravi, attached = true, via = "WhatsApp")
        assertTrue("with the recording" in log && "presses Send" in log)
    }

    @Test fun spokenAsksAboutARecording() {
        val r = RecordingAsk
        assertEquals(RecordingAsk.Route.SHOW_RECORDING, r.route("is this recording real?", 60_000))
        assertEquals(RecordingAsk.Route.SHOW_RECORDING, r.route("is this voice AI?", 600_000))
        assertEquals(RecordingAsk.Route.SHOW_RECORDING, r.route("ye recording asli hai kya", 600_000))
        assertEquals(RecordingAsk.Route.SHOW_RECORDING, r.route("ఈ వాయిస్ నిజమేనా", 600_000))
        assertEquals(RecordingAsk.Route.SHOW_RECORDING, r.route("is this video a scam?", 600_000))
        // "Is this real?" right after the share means the recording; later, or about the screen, it is the screen check.
        assertEquals(RecordingAsk.Route.SHOW_RECORDING, r.route("is this real?", 30_000))
        assertEquals(RecordingAsk.Route.NONE, r.route("is this real?", 5 * 60_000))
        assertEquals(RecordingAsk.Route.NONE, r.route("is this message real?", 30_000))
        // No recording kept: a sound word says how to share one; a video word leaves the screen check to look for an AI label.
        assertEquals(RecordingAsk.Route.SHARE_FIRST, r.route("is this voice note real?", null))
        assertEquals(RecordingAsk.Route.NONE, r.route("is this video AI?", null))
        assertEquals(RecordingAsk.Route.NONE, r.route("is this real?", null))
        // Not a check at all.
        assertEquals(RecordingAsk.Route.NONE, r.route("play the recording", 30_000))
        assertEquals(RecordingAsk.Route.NONE, r.route("turn up the volume", 30_000))
    }
}
