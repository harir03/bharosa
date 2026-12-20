// Not run on the cloud computer: Robolectric needs androidx.test from Google's Maven,
// which is blocked there. Run on the laptop: ./gradlew :app:testDebugUnitTest
package app.bharosa.voice

import app.bharosa.Lang
import app.bharosa.core.voice.Engine
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The selector falls back to Android's recognizer, with a reason, until sherpa has everything it needs. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class VoicesTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private val lines = mutableListOf<String>()
    private val voices = Voices.create(ctx, log = { lines += it })

    @After fun tearDown() {
        voices.release()
        Voices.modelRoots(ctx).forEach { it.deleteRecursively() }
    }

    @Test fun rootsAreExternalThenInternal() {
        val roots = Voices.modelRoots(ctx)
        assertEquals(File(ctx.getExternalFilesDir(null), "models"), roots.first())
        assertEquals(File(ctx.filesDir, "models"), roots.last())
    }

    @Test fun noModelMeansAndroidRecognizer() {
        val c = voices.input.choice(Lang.HI)
        assertEquals(Engine.ANDROID, c.engine)
        assertTrue(c.why, c.why.contains("asr-hi"))
        assertTrue(voices.input.engineFor(Lang.HI).contains("sherpa-onnx not used"))
    }

    @Test fun modelWithoutNativeLibsStillFallsBack() {
        val dir = File(Voices.modelRoots(ctx).first(), "asr-te").apply { mkdirs() }
        File(dir, "tokens.txt").writeText("a 0\n")
        File(dir, "model.int8.onnx").writeBytes(ByteArray(16))
        // Robolectric's class loader is not a BaseDexClassLoader, so no native libraries are found.
        val c = voices.input.choice(Lang.TE)
        assertEquals(Engine.ANDROID, c.engine)
        assertTrue(c.why, c.why.contains("native libraries"))
    }
}
