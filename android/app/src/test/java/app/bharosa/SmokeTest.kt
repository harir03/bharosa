package app.bharosa

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import app.bharosa.access.BharosaAccess
import app.bharosa.model.CloudEngine
import app.bharosa.notify.MessageReader
import app.bharosa.ui.FirstRun
import app.bharosa.ui2.app.ComposeMainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Smoke test of the real APK's components on Robolectric (SDK 36): each screen reaches RESUMED
 * and the two system-bound services can be created and destroyed without a crash. Not a phone:
 * no TTS engine, no microphone, no accessibility or notification binding by the system.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmokeTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()

    @Before fun offline() {
        // No test may use the internet; cloud AI is on by default since 20 Dec.
        CloudEngine.setEnabled(app, false)
    }

    @Test fun composeLauncherReachesResumedOnFirstRunAndAfter() {
        for (done in listOf(false, true)) {
            if (done) FirstRun.markDone(app) else app.getSharedPreferences(FirstRun.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
            val c = Robolectric.buildActivity(ComposeMainActivity::class.java).setup()
            shadowOf(Looper.getMainLooper()).idle()
            val a = c.get()
            assertEquals("first run done=$done", Lifecycle.State.RESUMED, (a as LifecycleOwner).lifecycle.currentState)
            assertFalse(a.isFinishing)
            c.pause().stop().destroy()
        }
    }

    @Test fun composeLauncherTakesASideKeyIntent() {
        FirstRun.markDone(app)
        val c = Robolectric.buildActivity(ComposeMainActivity::class.java, Intent(Intent.ACTION_ASSIST)).setup()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Lifecycle.State.RESUMED, (c.get() as LifecycleOwner).lifecycle.currentState)
        c.pause().stop().destroy()
    }

    @Test fun composeLauncherTakesSharedTextWithoutCrashing() {
        FirstRun.markDone(app)
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Your KYC expires today, click this link")
        val c = Robolectric.buildActivity(ComposeMainActivity::class.java, share).setup()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Lifecycle.State.RESUMED, (c.get() as LifecycleOwner).lifecycle.currentState)
        c.pause().stop().destroy()
    }

    @Test fun oldScreenReachesResumed() {
        FirstRun.markDone(app)
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(c.get().isFinishing)
        assertNotNull(c.get().window.decorView)
        c.pause().stop().destroy()
    }

    @Test fun accessibilityServiceCreatesAndDestroys() {
        val s = Robolectric.buildService(BharosaAccess::class.java).create().get()
        assertNotNull(s)
        Robolectric.buildService(BharosaAccess::class.java).create().destroy()
    }

    @Test fun messageReaderCreatesAndDestroys() {
        val s = Robolectric.buildService(MessageReader::class.java).create().get()
        assertNotNull(s)
        Robolectric.buildService(MessageReader::class.java).create().destroy()
    }
}
