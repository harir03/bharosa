// Runs with the Android SDK: ./gradlew :app:testDebugUnitTest (first run 20 Dec, Robolectric SDK 36).
package app.bharosa.ui

import android.content.Context
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import app.bharosa.MainActivity
import app.bharosa.core.RecipeId
import app.bharosa.core.flow.NetCalls
import app.bharosa.model.CloudEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiTest {

    private val app: Context get() = RuntimeEnvironment.getApplication()

    @Before fun clean() {
        app.getSharedPreferences(FirstRun.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        File(app.filesDir, "steps.jsonl").delete()
        // Cloud AI is on by default since 20 Dec. These tests check the offline path (keywords and
        // checklists, no network), so turn it off as the model screen would; no test may use the internet.
        CloudEngine.setEnabled(app, false)
    }

    private fun all(v: View): List<View> =
        if (v is ViewGroup) listOf(v) + (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else listOf(v)

    private fun texts(root: View) = all(root).filterIsInstance<TextView>().map { it.text.toString() }

    private fun button(root: View, part: String): Button =
        all(root).filterIsInstance<Button>().first { it.text.toString().contains(part) }

    @Test fun firstRunIsRememberedOnceDismissed() {
        assertFalse(FirstRun.done(app))
        FirstRun.markDone(app)
        assertTrue(FirstRun.done(app))
    }

    @Test fun firstRunStepsThroughPermissionsAndStartOpensHome() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val root = a.window.decorView
        button(root, "English").performClick()
        for (title in listOf("Microphone", "Calendar", "Do Not Disturb", "Modify system settings", "Accessibility", "Languages on this phone")) {
            assertTrue(title, texts(root).any { it.contains(title) })
            all(root).filterIsInstance<Button>().first {
                it.isShown && it.text.toString() in listOf("Skip", "Next")
            }.performClick()
        }
        button(root, "Start").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(FirstRun.done(app))
        assertTrue(texts(a.window.decorView).any { it.contains("Step readout") })
        assertTrue(texts(a.window.decorView).any { it.startsWith("Bharosa network calls: 0") })
    }

    /** S6-1: with the cloud AI on, the header names it and shows the real count, not a constant 0. Sends nothing. */
    @Test fun headerCountsTheCloudAisRequestsWhenItIsOn() {
        CloudEngine.setEnabled(app, true)
        FirstRun.markDone(app)
        val before = NetCalls.total
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        val header = texts(a.window.decorView).first { it.startsWith("Bharosa network calls: ") }
        assertTrue(header, header.startsWith("Bharosa network calls: ${NetCalls.total} (cloud AI on)"))
        assertEquals("opening the screen sends nothing", before, NetCalls.total)
        a.finish()
    }

    @Test fun typedRequestRunsTheFlowAndWritesTheLog() {
        FirstRun.markDone(app)
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        // A phone always calls TextToSpeech's init callback (ERROR when it has no engine), but
        // Robolectric's shadow never does, so Mouth would hold every line in `early` and the
        // request would never finish. Answer it as a phone with no TTS engine: captions only.
        val tts = ShadowTextToSpeech.getLastTextToSpeechInstance()
        assertNotNull(tts)
        shadowOf(tts).onInitListener.onInit(TextToSpeech.ERROR)
        shadowOf(Looper.getMainLooper()).idle()
        val root = a.window.decorView
        all(root).filterIsInstance<EditText>().single().setText("torch")
        // Since 90f6e8a the Go button shows only the screen's language (Telugu first), so match any of the three.
        val go = UiWords.GO
        all(root).filterIsInstance<Button>().first { it.text.toString() in listOf(go.en, go.hi, go.te) }.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        // Since cfa75dc every recipe waits for a yes; the torch asks "shall I turn on the torch?".
        val yes = button(root, "Yes")
        assertEquals(View.VISIBLE, (yes.parent as View).visibility)
        yes.performClick()

        val log = File(a.filesDir, "steps.jsonl")
        val deadline = System.currentTimeMillis() + 3000
        while (System.currentTimeMillis() < deadline && !(log.exists() && log.readText().contains("\"meter\":true"))) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100))
            Thread.sleep(20)
        }
        val text = log.readText()
        assertTrue(text, text.contains("\"stage\":\"HEARD\""))
        assertTrue(text, text.contains("\"stage\":\"PICKED\""))
        assertTrue(text, text.contains("\"stage\":\"ANSWER\""))
        assertTrue(text, text.contains("Total: "))
        assertTrue(text, text.contains("\"meter\":true"))
        assertTrue(text.lines().filter { it.isNotBlank() }.all { it.contains("\"cloudCalls\":0") })
        assertTrue(texts(root).any { it.contains("PICKED") })
    }

    @Test fun bridgeReadsBackOnlyRecipesWithAVerifyAndUnknownRecipesAYes() {
        val b = RecipeBridge(app)
        for (id in listOf(RecipeId.TORCH_ON, RecipeId.VOLUME_UP, RecipeId.NAVIGATE)) assertNull(b.verify(id, emptyMap()))
        // CALENDAR_ADD has its own verify: READ_CALENDAR is not granted here, so it says CANNOT READ (laptop only, not run on the cloud computer)
        val cal = b.verify(RecipeId.CALENDAR_ADD, mapOf("day" to "FRIDAY", "title" to "eye doctor"))
        assertNotNull(cal)
        assertTrue(cal!!.readout.joinToString(), cal.readout.first().startsWith("Verify: CANNOT READ"))
        assertNull(b.undo(RecipeId.CALENDAR_ADD))
        assertEquals(1500L, b.verifyDelayMs(RecipeId.SET_ALARM))
        val empty = RecipeBridge(app, emptyMap())
        assertTrue(empty.needsYes(RecipeId.TORCH_ON))
        val e = runCatching { empty.detect(RecipeId.TORCH_ON, emptyMap()) }.exceptionOrNull()
        assertNotNull(e)
        assertEquals(IllegalStateException::class.java, e!!.javaClass)
    }

    @Test fun phoneMeterReadsWithoutPermissions() {
        val r = PhoneMeter(app).read()
        // Robolectric's values are not a phone's; this only checks nothing throws and the range holds.
        r.batteryPct?.let { assertTrue(it in 0..100) }
        r.thermal?.let { assertTrue(it in 0..6) }
    }
}
