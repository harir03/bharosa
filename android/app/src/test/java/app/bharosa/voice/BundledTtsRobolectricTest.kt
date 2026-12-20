package app.bharosa.voice

import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Without the native libraries (the JVM test run) the bundled voices say no at once and never crash. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class BundledTtsRobolectricTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Test fun unavailableWithoutNativeLibs() {
        for (v in BundledVoices.all()) assertFalse(v.id, BundledVoices.available(ctx, v.id))
        assertFalse(BundledVoices.available(ctx, "no-such-voice"))
    }

    @Test fun speakAndSampleReturnFalse() {
        val tts = BundledTts(ctx)
        var done = 0
        assertFalse(tts.speak("bharosa-en-1", "Hello") { done++ })
        assertFalse(tts.sample("bharosa-te-1") { done++ })
        assertFalse(tts.speak("no-such-voice", "Hello"))
        assertFalse(tts.speaking)
        tts.stop()
        tts.release()
        assertFalse(tts.speak("bharosa-en-1", "Hello"))
    }
}
