package app.bharosa.setup

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import app.bharosa.access.BharosaAccess
import app.bharosa.core.setup.Perm
import app.bharosa.notify.MessageReader
import app.bharosa.service
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

/**
 * PhoneProbe and PermissionPages (setup/PhoneProbe.kt) on Robolectric's Android 15: which page each
 * onboarding step opens, the accessibility highlight extras from ca45487, what is read as granted,
 * and the fallback order when a page does not open. Robolectric is not a phone: Settings' own
 * handling of the highlight extras is phone-only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PermissionPagesTest {
    private val app = RuntimeEnvironment.getApplication()
    private val access = ComponentName(app, BharosaAccess::class.java).flattenToString()

    @Test fun accessibilityOpensTheListAndAsksSettingsToHighlightBharosasRow() {
        assertEquals("app.bharosa/app.bharosa.access.BharosaAccess", access)
        val i = PermissionPages.accessibility(app, highlight = true)
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, i.action)
        // Never the one-service page: ACTION_ACCESSIBILITY_DETAILS_SETTINGS is a system API.
        assertFalse(i.action == "android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
        assertFalse(i.hasExtra(Intent.EXTRA_COMPONENT_NAME))
        assertEquals(access, i.getStringExtra(":settings:fragment_args_key"))
        val args: Bundle? = i.getBundleExtra(":settings:show_fragment_args")
        assertNotNull(args)
        assertEquals(access, args!!.getString(":settings:fragment_args_key"))
        assertEquals(1, args.size())
    }

    @Test fun accessibilityWithoutTheHighlightIsThePlainList() {
        val i = PermissionPages.accessibility(app, highlight = false)
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, i.action)
        assertNull(i.extras)
        assertEquals(PermissionPages.accessibility(app, true).action, PermissionPages.page(app, Perm.ACCESSIBILITY)!!.action)
        // The fallback is the same list with no extras, for a Settings that rejects them.
        val fb = PermissionPages.fallbacks(app, Perm.ACCESSIBILITY).single()
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, fb.action)
        assertNull(fb.extras)
    }

    @Test fun everySettingsPageStepHasItsOwnPageAndDialogStepsHaveNone() {
        val pkg = "package:app.bharosa"
        assertEquals(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, PermissionPages.page(app, Perm.DND)!!.action)
        PermissionPages.page(app, Perm.WRITE_SETTINGS)!!.let {
            assertEquals(Settings.ACTION_MANAGE_WRITE_SETTINGS, it.action); assertEquals(pkg, it.dataString)
        }
        PermissionPages.page(app, Perm.OVERLAY)!!.let {
            assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, it.action); assertEquals(pkg, it.dataString)
        }
        PermissionPages.page(app, Perm.BATTERY)!!.let {
            assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, it.action); assertEquals(pkg, it.dataString)
        }
        for (p in listOf(Perm.MIC, Perm.CALENDAR, Perm.CONTACTS, Perm.NOTIFICATIONS)) {
            assertNull(p.name, PermissionPages.page(app, p))
            assertNotNull(p.name, PhoneProbe.runtime(p))
            // A dialog step that has to go to Settings ends on App info.
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, PermissionPages.fallbacks(app, p).single().action)
        }
        assertEquals(Manifest.permission.RECORD_AUDIO, PhoneProbe.runtime(Perm.MIC))
        assertEquals(Manifest.permission.POST_NOTIFICATIONS, PhoneProbe.runtime(Perm.NOTIFICATIONS))
        assertEquals(listOf(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            PermissionPages.fallbacks(app, Perm.BATTERY).map { it.action })
    }

    @Test fun theMessageReaderIsFoundAndItsOwnListenerPageOpened() {
        val cn = PhoneProbe.listener(app)
        assertEquals(ComponentName(app, MessageReader::class.java), cn)
        assertFalse(Perm.NOTIFICATION_LISTENER in PhoneProbe.unavailable(app))
        assertFalse(Perm.NOTIFICATIONS in PhoneProbe.unavailable(app))
        val i = PermissionPages.page(app, Perm.NOTIFICATION_LISTENER)!!
        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, i.action)
        assertEquals(cn!!.flattenToString(), i.getStringExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME))
        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, PermissionPages.fallbacks(app, Perm.NOTIFICATION_LISTENER).single().action)
    }

    @Test fun nothingIsReadAsGrantedOnAFreshInstall() {
        val s = PhoneProbe.read(app)
        // Robolectric answers Settings.System.canWrite with true and has no switch for it, so WRITE_SETTINGS is not checked here.
        assertTrue(s.toString(), (s.granted - Perm.WRITE_SETTINGS).isEmpty())
        assertFalse(s.cursorReady)
        assertEquals(35, s.sdk)
    }

    @Test fun eachGrantIsReadFromItsOwnPlace() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.service<NotificationManager>()).setNotificationPolicyAccessGranted(true)
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app.service<PowerManager>()).setIgnoringBatteryOptimizations(app.packageName, true)
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "com.other/.Svc:$access")
        val have = PhoneProbe.read(app).granted
        // WRITE_SETTINGS is left out: Robolectric 4.18 always answers canWrite with true.
        assertEquals(setOf(Perm.MIC, Perm.NOTIFICATIONS, Perm.DND, Perm.OVERLAY, Perm.BATTERY, Perm.ACCESSIBILITY), have - Perm.WRITE_SETTINGS)
        assertFalse(PhoneProbe.granted(app, Perm.CALENDAR))
        assertFalse(PhoneProbe.granted(app, Perm.NOTIFICATION_LISTENER))
    }

    @Test fun anotherAppsAccessibilityServiceIsNotBharosas() {
        // "app.bharosa.other/..." starts with "app.bharosa" but not with "app.bharosa/".
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, "app.bharosa.other/.Svc")
        assertFalse(PhoneProbe.granted(app, Perm.ACCESSIBILITY))
    }

    @Test fun openStartsTheFirstPageThatOpensAndNullWhenNoneDoes() {
        val a: Activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        shadowOf(app).checkActivities(true)
        val page = PermissionPages.page(app, Perm.BATTERY)
        val rest = PermissionPages.fallbacks(app, Perm.BATTERY)
        assertNull(PermissionPages.open(a, page, rest))
        assertNull(shadowOf(a).nextStartedActivity)

        // Only App info resolves on this "phone": the first two are passed over.
        val info = ResolveInfo().apply { activityInfo = ActivityInfo().apply { packageName = "com.android.settings"; name = "AppInfo" } }
        shadowOf(app.packageManager).addResolveInfoForIntent(rest.last(), info)
        assertSame(rest.last(), PermissionPages.open(a, page, rest))
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf(a).nextStartedActivity.action)
    }
}

/** Android 10 (minSdk): notifications are granted at install, so that step is not on the phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class PermissionPagesAndroid10Test {
    private val app = RuntimeEnvironment.getApplication()

    @Test fun notificationsStepIsNotOnAndroid10AndTheListenerPageIsTheList() {
        assertNull(PhoneProbe.runtime(Perm.NOTIFICATIONS))
        assertTrue(Perm.NOTIFICATIONS in PhoneProbe.unavailable(app))
        assertFalse(Perm.NOTIFICATIONS in PhoneProbe.read(app).granted)
        assertEquals(29, PhoneProbe.read(app).sdk)
        // ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS is Android 11+.
        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, PermissionPages.page(app, Perm.NOTIFICATION_LISTENER)!!.action)
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, PermissionPages.page(app, Perm.ACCESSIBILITY)!!.action)
    }
}
