package app.bharosa.voice

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import app.bharosa.core.voice.VoiceChoice
import app.bharosa.core.voice.VoiceSaved
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

/** Hari, 20 Dec: an English phone without an en-IN voice was told to install English, and the chosen voice was not used. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [36])
class SpokenVoiceTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private val us = Voice("en-us-x-sfg-local", Locale("en", "US"), Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false, emptySet())
    private val gb = Voice("en-gb-x-rjs-local", Locale("en", "GB"), Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false, emptySet())
    private val notThere = Voice("te-in-x-tef-local", Locale("te", "IN"), Voice.QUALITY_NORMAL, Voice.LATENCY_NORMAL, false,
        setOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
    private lateinit var tts: TextToSpeech

    @Before fun setUp() {
        ShadowTextToSpeech.reset()
        SpokenVoice.save(ctx, VoiceSaved())
        tts = TextToSpeech(ctx) { }
    }

    @After fun tearDown() { tts.shutdown(); ShadowTextToSpeech.reset() }

    @Test fun anEnUsVoiceSpeaksEnglishIndiaWhenTheEngineRefusesTheLocale() {
        ShadowTextToSpeech.addVoice(us)
        val r = SpokenVoice.apply(ctx, tts, Locale("en", "IN"))
        assertTrue("an installed English voice is used, not 'install English' ($r)", r >= TextToSpeech.LANG_AVAILABLE)
        assertEquals(us, shadowOf(tts).currentVoice)
        assertTrue(SpokenVoice.hasVoice(ctx, tts, Locale("en", "IN")))
    }

    @Test fun theChosenVoiceIsAppliedEvenWhenTheLocaleIsMissing() {
        ShadowTextToSpeech.addVoice(us); ShadowTextToSpeech.addVoice(gb)
        SpokenVoice.save(ctx, VoiceSaved().withVoice("en-IN", gb.name))
        assertTrue(SpokenVoice.apply(ctx, tts, Locale("en", "IN")) >= TextToSpeech.LANG_AVAILABLE)
        assertEquals(gb, shadowOf(tts).currentVoice)
    }

    @Test fun theLanguageAloneIsEnough() {
        ShadowTextToSpeech.addLanguageAvailability(Locale("en", "US"))
        assertTrue(SpokenVoice.apply(ctx, tts, Locale("en", "IN")) >= TextToSpeech.LANG_AVAILABLE)
        assertTrue(SpokenVoice.hasVoice(ctx, tts, Locale("en", "IN")))
    }

    @Test fun trulyNoVoiceIsStillReported() {
        ShadowTextToSpeech.addVoice(notThere)
        assertTrue(SpokenVoice.apply(ctx, tts, Locale("te", "IN")) < TextToSpeech.LANG_AVAILABLE)
        assertFalse(SpokenVoice.hasVoice(ctx, tts, Locale("te", "IN")))
    }

    @Test fun phoneUsualChoiceIsNotAVoiceName() {
        ShadowTextToSpeech.addVoice(us)
        SpokenVoice.save(ctx, VoiceSaved().withVoice("en-IN", VoiceChoice.PHONE_USUAL))
        assertTrue(SpokenVoice.apply(ctx, tts, Locale("en", "IN")) >= TextToSpeech.LANG_AVAILABLE)
    }

    @Test fun withNoPackedVoiceThePhoneSpeaks() {
        assertNull(SpokenVoice.packedFor(ctx, "en-IN"))
        assertFalse(PackedSpeaker(ctx).speak("en-IN", "hello") {})
    }
}
