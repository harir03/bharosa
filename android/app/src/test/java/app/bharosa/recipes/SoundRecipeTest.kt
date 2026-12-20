// Not run on the cloud computer; run with ./gradlew :app:testDebugUnitTest
// (Robolectric needs androidx.test from Google's Maven, blocked there).
package app.bharosa.recipes

import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import app.bharosa.CallsSilent
import app.bharosa.service
import app.bharosa.core.fix.Filter
import app.bharosa.core.fix.Ringer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** CALLS_SILENT through Robolectric's AudioManager and NotificationManager shadows. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [36])
class SoundRecipeTest {
    private val app = RuntimeEnvironment.getApplication()
    private val nm = app.service<NotificationManager>()
    private val am = app.service<AudioManager>()

    @Test fun adaptersMapEveryValue() {
        assertEquals(Filter.ALL, Read.filter(NotificationManager.INTERRUPTION_FILTER_ALL))
        assertEquals(Filter.PRIORITY, Read.filter(NotificationManager.INTERRUPTION_FILTER_PRIORITY))
        assertEquals(Filter.ALARMS, Read.filter(NotificationManager.INTERRUPTION_FILTER_ALARMS))
        assertEquals(Filter.NONE, Read.filter(NotificationManager.INTERRUPTION_FILTER_NONE))
        assertEquals(Filter.UNKNOWN, Read.filter(NotificationManager.INTERRUPTION_FILTER_UNKNOWN))
        for (f in Filter.entries.filter { it != Filter.UNKNOWN }) assertEquals(f, Read.filter(Apply.filterValue(f)))
        for (r in Ringer.entries) assertEquals(r, Read.ringer(Apply.ringerValue(r)))
    }

    @Test fun dndAndSilentAreFixedVerifiedAndUndone() {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        am.ringerMode = AudioManager.RINGER_MODE_SILENT

        val check = CallsSilent.detect(app, emptyMap())
        assertTrue(check.fault)
        assertTrue(check.say.en.startsWith("Do Not Disturb is on"))

        val out = CallsSilent.fix(app, emptyMap())
        assertTrue(out.readout, out.done)
        assertTrue(out.readout, out.readout.contains("Verify: PASS"))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
        assertEquals(AudioManager.RINGER_MODE_NORMAL, am.ringerMode)
        assertTrue(am.getStreamVolume(AudioManager.STREAM_RING) > 0)
        assertFalse(CallsSilent.verify(app, emptyMap()).fault)

        val undo = CallsSilent.undo(app)
        assertTrue(undo.readout, undo.done)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, nm.currentInterruptionFilter)
        assertEquals(AudioManager.RINGER_MODE_SILENT, am.ringerMode)
    }

    @Test fun missingPolicyAccessOpensItsPageAndChangesNothing() {
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        shadowOf(nm).setNotificationPolicyAccessGranted(false)

        val out = CallsSilent.fix(app, emptyMap())
        assertFalse(out.done)
        assertTrue(out.opened)
        val started: Intent? = shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, started!!.action)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_NONE, nm.currentInterruptionFilter)
    }
}
