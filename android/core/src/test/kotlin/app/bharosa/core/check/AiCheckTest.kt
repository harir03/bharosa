package app.bharosa.core.check

import app.bharosa.core.check.AiCheck.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiCheckTest {
    private val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    private val PNG = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10)

    /** A fake file: header, some noise, a metadata text, more noise. */
    private fun file(head: ByteArray, meta: String): ByteArray {
        val noise = ByteArray(4000) { ((it * 37 + 11) % 251).toByte() }
        return head + ByteArray(8) + noise + meta.toByteArray(Charsets.UTF_8) + noise
    }

    @Test fun iptcDigitalSourceTypeIsRead() {
        val made = AiCheck.check(file(JPEG, "<Iptc4xmpExt:DigitalSourceType>http://cv.iptc.org/newscodes/digitalsourcetype/trainedAlgorithmicMedia</Iptc4xmpExt:DigitalSourceType>"))
        assertEquals(Verdict.MADE_BY_AI, made.verdict)
        val edited = AiCheck.check(file(JPEG, "digitalsourcetype/compositeWithTrainedAlgorithmicMedia"))
        assertEquals(Verdict.EDITED_WITH_AI, edited.verdict)
    }

    @Test fun generatorNamesAndStableDiffusionParametersAreRead() {
        assertEquals("Midjourney", AiCheck.check(file(PNG, "tEXtDescription\u0000Job ID: 1234 Midjourney")).tool)
        val sd = AiCheck.check(file(PNG, "tEXtparameters\u0000a cat, Steps: 20, Sampler: Euler a, CFG scale: 7, Seed: 1"))
        assertEquals(Verdict.MADE_BY_AI, sd.verdict); assertEquals("Stable Diffusion", sd.tool)
        val firefly = AiCheck.check(file(JPEG, "jumbc2pa ... claim_generator Adobe_Firefly c2pa.created digitalsourcetype/trainedAlgorithmicMedia"))
        assertEquals(Verdict.MADE_BY_AI, firefly.verdict)
        assertTrue(firefly.found.contains("C2PA Content Credentials"))
        assertTrue(AiCheck.words(firefly).en.contains("made by AI (Adobe Firefly)"))
        val galaxy = AiCheck.check(file(JPEG, "Galaxy AI Generative Edit"))
        assertEquals(Verdict.EDITED_WITH_AI, galaxy.verdict)
    }

    @Test fun credentialsWithoutAiAndNoLabelAreHonest() {
        assertEquals(Verdict.CREDENTIALS_NO_AI, AiCheck.check(file(JPEG, "jumb c2pa.actions c2pa.opened Leica")).verdict)
        val plain = AiCheck.check(file(JPEG, "Exif\u0000\u0000 Make vivo Model V29"))
        assertEquals(Verdict.NO_LABEL, plain.verdict)
        val w = AiCheck.words(plain)
        assertTrue(w.en.contains("can't be sure"))
        assertFalse(w.en.contains("real photo"))
        assertEquals(Verdict.NOT_AN_IMAGE, AiCheck.check("hello world, not a picture".toByteArray()).verdict)
    }

    @Test fun asksAreRecognised() {
        for (s in listOf("is this photo made by AI?", "is this AI generated", "is this a deepfake", "ye AI se bana hai kya", "ये फोटो AI से बनी है?", "ఇది AI తో చేసిన ఫోటోనా"))
            assertTrue(AiCheck.isAsk(s), s)
        for (s in listOf("turn on the torch", "my phone is full", "set an alarm for 8 in the morning")) assertFalse(AiCheck.isAsk(s), s)
    }
}
