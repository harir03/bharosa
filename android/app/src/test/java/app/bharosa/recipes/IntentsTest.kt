// Not run on the cloud computer; run with ./gradlew :app:testDebugUnitTest
// (Robolectric needs androidx.test from Google's Maven, blocked there).
package app.bharosa.recipes

import android.content.Intent
import android.net.ConnectivityManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import app.bharosa.CalendarAdd
import app.bharosa.DataSaver
import app.bharosa.Navigate
import app.bharosa.SetAlarm
import app.bharosa.service
import app.bharosa.core.fix.Alarm
import app.bharosa.core.fix.DataSaverStatus
import app.bharosa.core.fix.Event
import app.bharosa.core.fix.NetCause
import app.bharosa.core.fix.NetPage
import app.bharosa.core.fix.Network
import app.bharosa.core.fix.Route
import java.time.LocalDateTime
import java.time.ZoneId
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

/** Do intents carry the right extras, and Data Saver is read through the ConnectivityManager shadow. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class IntentsTest {
    private val app = RuntimeEnvironment.getApplication()

    private fun started(): Intent {
        val i: Intent? = shadowOf(app).nextStartedActivity
        assertNotNull("no activity was started", i)
        return i!!
    }

    @Test fun dailyAlarmCarriesAllSevenDaysAndLabel() {
        val slots = mapOf("hour" to "8", "minute" to "0", "repeat" to "daily", "label" to "BP tablet")
        assertTrue(SetAlarm.needsYes)
        assertTrue(SetAlarm.detect(app, slots).fault)
        val out = SetAlarm.fix(app, slots)
        assertTrue(out.readout, out.done)
        val i = started()
        assertEquals(AlarmClock.ACTION_SET_ALARM, i.action)
        assertEquals(8, i.getIntExtra(AlarmClock.EXTRA_HOUR, -1))
        assertEquals(0, i.getIntExtra(AlarmClock.EXTRA_MINUTES, -1))
        assertEquals("BP tablet", i.getStringExtra(AlarmClock.EXTRA_MESSAGE))
        assertTrue(i.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false))
        assertEquals(arrayListOf(1, 2, 3, 4, 5, 6, 7), i.getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS))
        // A one-time alarm has no EXTRA_DAYS.
        val once = Intents.alarm(Alarm.plan(mapOf("hour" to "6")).plan!!)
        assertFalse(once.hasExtra(AlarmClock.EXTRA_DAYS))
    }

    @Test fun calendarInsertHasTitleAndTimes() {
        val zone = ZoneId.of("Asia/Kolkata")
        val p = Event.plan(mapOf("title" to "Eye doctor", "day" to "FRIDAY"), LocalDateTime.of(2026, 12, 18, 12, 0)).plan
        val i = Intents.event(p, zone)
        assertEquals(Intent.ACTION_INSERT, i.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, i.data)
        assertEquals("Eye doctor", i.getStringExtra(CalendarContract.Events.TITLE))
        assertEquals(1798173000000L, i.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1))
        assertEquals(1798173000000L + 3_600_000L, i.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1))

        assertTrue(CalendarAdd.needsYes)
        CalendarAdd.detect(app, mapOf("title" to "Eye doctor", "day" to "FRIDAY"))
        val out = CalendarAdd.fix(app, mapOf("title" to "Eye doctor", "day" to "FRIDAY"))
        assertTrue(out.opened)
        assertEquals(Intent.ACTION_INSERT, started().action)
    }

    @Test fun routeAsksAYesThenOpensGeoQuery() {
        assertTrue(Navigate.needsYes) // every recipe waits for a yes (review B8)
        val out = Navigate.fix(app, emptyMap())
        assertTrue(out.readout, out.done)
        val i = started()
        assertEquals(Intent.ACTION_VIEW, i.action)
        assertEquals("geo:0,0?q=hospital", i.dataString)
        val fallbacks = Intents.route(Route.plan(mapOf("destination" to "Apollo Hospital")))
        assertEquals("com.google.android.apps.maps", fallbacks[1].`package`)
        assertEquals("google.navigation:q=Apollo%20Hospital", fallbacks[1].dataString)
    }

    @Test fun dataSaverIsReadAndItsPageOpened() {
        val cm = app.service<ConnectivityManager>()
        shadowOf(cm).setRestrictBackgroundStatus(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED)
        val s = Read.net(app)
        assertEquals(DataSaverStatus.ENABLED, s.dataSaver)
        assertTrue(NetCause.DATA_SAVER in Network.causes(s))
        assertTrue(DataSaver.detect(app, emptyMap()).fault)
        shadowOf(cm).setRestrictBackgroundStatus(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED)
        assertEquals(DataSaverStatus.WHITELISTED, Read.net(app).dataSaver)
        shadowOf(cm).setRestrictBackgroundStatus(ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED)
        assertEquals(DataSaverStatus.DISABLED, Read.net(app).dataSaver)
        // The page list starts with the AOSP Data Saver page and ends with the public Internet panel.
        val pages = Intents.netPage(NetPage.DATA_SAVER)
        assertEquals("android.settings.DATA_SAVER_SETTINGS", pages.first().action)
        assertEquals(Settings.Panel.ACTION_INTERNET_CONNECTIVITY, pages.last().action)
    }
}
