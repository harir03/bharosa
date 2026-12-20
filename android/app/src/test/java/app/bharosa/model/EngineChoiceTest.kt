package app.bharosa.model

import android.content.Context
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * Which engine answers (fix 20 Dec, Hari: "I don't think the AI cursor works").
 * Nothing here sends a request: making and loading a CloudEngine touches no network.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EngineChoiceTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()

    @Before fun fresh() {
        // A fresh install: no saved switch (cloud on by default), no Gemma file, no screen opened yet.
        app.getSharedPreferences("model", Context.MODE_PRIVATE).edit().clear().commit()
        ModelEngine.shared = null
    }

    @After fun done() { ModelEngine.shared = null; PickedModel(app).pushed.delete() }

    @Test fun freshInstallUsesTheCloud() {
        assertTrue(CloudEngine.enabled(app))
        assertTrue(ModelEngine.create(app) is CloudEngine)
    }

    @Test fun aGemmaFileOnThePhoneDoesNotOverrideTheCloudSwitch() {
        val f = PickedModel(app).pushed
        f.parentFile?.mkdirs(); f.writeBytes(ByteArray(16))
        assertTrue(PickedModel(app).there)
        assertTrue(ModelEngine.create(app) is CloudEngine)
        CloudEngine.setEnabled(app, false)
        assertFalse(ModelEngine.create(app) is CloudEngine)
    }

    /** The step task, screen tour, screen check and camera run in the accessibility service, often with no screen open. */
    @Test fun theServiceSideGetsTheCloudWithNoScreenOpened() {
        assertNull(ModelEngine.shared)
        val m = ModelEngine.current(app)
        assertTrue(m is CloudEngine)
        assertTrue(m!!.ready)
        assertSame("made once and shared", m, ModelEngine.current(app))
        assertSame(m, ModelEngine.shared)
    }

    @Test fun theScreensEngineIsUsedWhenThereIsOne() {
        CloudEngine.setEnabled(app, false)
        assertNull("cloud off and no screen: keywords (no Gemma is loaded from the service)", ModelEngine.current(app))
        val screens = CloudEngine(app)
        ModelEngine.shared = screens
        assertSame(screens, ModelEngine.current(app))
    }

    @Test fun everyServiceSidePartAsksCurrentNotShared() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "src/main/java/app/bharosa").isDirectory || File(it, "app/src/main/java/app/bharosa").isDirectory }
        val src = File(root, "src/main/java/app/bharosa").takeIf { it.isDirectory } ?: File(root, "app/src/main/java/app/bharosa")
        for (p in listOf("access/StepRunner.kt", "access/ExplainRunner.kt", "access/ScreenCheck.kt", "explain/CameraExplain.kt")) {
            val t = File(src, p).readText()
            assertTrue(p, "ModelEngine.current(" in t)
            assertFalse(p, Regex("=\\s*ModelEngine\\.shared\\b").containsMatchIn(t))
        }
    }
}
