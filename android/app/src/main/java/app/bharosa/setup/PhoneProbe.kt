package app.bharosa.setup

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import app.bharosa.access.BharosaAccess
import app.bharosa.core.setup.Perm
import app.bharosa.core.setup.PhoneState
import app.bharosa.service

/**
 * Reads, for the onboarding plan (core/setup/OnboardingPlan), which
 * permissions this phone has granted Bharosa, which are not on this phone,
 * and whether the cursor can work (the accessibility service is bound).
 * Nothing here changes anything. Phone-only, untested.
 */
object PhoneProbe {

    /** The runtime permission behind a dialog step; null for Settings-page steps. */
    fun runtime(p: Perm): String? = when (p) {
        Perm.MIC -> Manifest.permission.RECORD_AUDIO
        Perm.CALENDAR -> Manifest.permission.READ_CALENDAR
        Perm.CONTACTS -> Manifest.permission.READ_CONTACTS
        Perm.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null
        else -> null
    }

    /**
     * Bharosa's own notification listener (for read-aloud), if this build has
     * one: any service of this app that answers NotificationListenerService's
     * action. None means the notification-access step is not on this phone.
     */
    fun listener(ctx: Context): ComponentName? = try {
        val i = Intent(NotificationListenerService.SERVICE_INTERFACE).setPackage(ctx.packageName)
        @Suppress("DEPRECATION")
        ctx.packageManager.queryIntentServices(i, 0).firstOrNull()?.serviceInfo?.let { ComponentName(it.packageName, it.name) }
    } catch (_: RuntimeException) { null }

    fun granted(ctx: Context, p: Perm): Boolean = try {
        when (p) {
            Perm.ACCESSIBILITY -> BharosaAccess.enabledInSettings(ctx)
            Perm.MIC, Perm.CALENDAR, Perm.CONTACTS, Perm.NOTIFICATIONS ->
                runtime(p)?.let { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED } ?: true
            Perm.DND -> ctx.service<NotificationManager>().isNotificationPolicyAccessGranted
            Perm.WRITE_SETTINGS -> Settings.System.canWrite(ctx)
            Perm.NOTIFICATION_LISTENER -> listener(ctx)?.let { ctx.service<NotificationManager>().isNotificationListenerAccessGranted(it) } ?: false
            Perm.OVERLAY -> Settings.canDrawOverlays(ctx)
            Perm.BATTERY -> ctx.service<PowerManager>().isIgnoringBatteryOptimizations(ctx.packageName)
        }
    } catch (_: RuntimeException) { false }

    fun unavailable(ctx: Context): Set<Perm> = buildSet {
        if (Build.VERSION.SDK_INT < 33) add(Perm.NOTIFICATIONS)   // granted at install below Android 13
        if (listener(ctx) == null) add(Perm.NOTIFICATION_LISTENER)
    }

    fun read(ctx: Context): PhoneState {
        val off = unavailable(ctx)
        val have = Perm.entries.filter { it !in off && granted(ctx, it) }.toSet()
        return PhoneState(have, off, cursorReady = BharosaAccess.connected(), sdk = Build.VERSION.SDK_INT)
    }
}

/** Opens each permission's page, the most direct one this Android has. Phone-only, untested. */
object PermissionPages {
    private fun pkg(ctx: Context) = Uri.parse("package:" + ctx.packageName)

    fun appInfo(ctx: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(ctx))

    /**
     * The accessibility list. Android's page for one service (ACCESSIBILITY_DETAILS_SETTINGS) is a system API that
     * needs a permission only system apps get, so it is not in the public SDK and would throw for Bharosa. With
     * [highlight], Settings is asked to scroll to and highlight Bharosa's row (the fragment-args extras); phones
     * that ignore them still open the list. Every Android version gets this list (core/setup/OnboardingPlan).
     *
     * The ":settings:fragment_args_key" and ":settings:show_fragment_args" extras are not in the Android SDK:
     * they are an undocumented convention of AOSP's Settings app (SettingsActivity / HighlightablePreference),
     * keyed by the row's preference key, which AOSP sets to the service's flattened ComponentName. A maker's
     * Settings may use other keys or ignore them. Phone-only, untested: no phone has shown the row lit up yet
     * (Robolectric only checks the extras are on the Intent).
     */
    fun accessibility(ctx: Context, highlight: Boolean): Intent {
        val i = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        if (highlight) {
            val key = ComponentName(ctx, BharosaAccess::class.java).flattenToString()
            i.putExtra(":settings:fragment_args_key", key)
            i.putExtra(":settings:show_fragment_args", android.os.Bundle().apply { putString(":settings:fragment_args_key", key) })
        }
        return i
    }

    fun page(ctx: Context, p: Perm): Intent? = when (p) {
        Perm.ACCESSIBILITY -> accessibility(ctx, true)
        Perm.DND -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        Perm.WRITE_SETTINGS -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkg(ctx))
        Perm.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg(ctx))
        Perm.NOTIFICATION_LISTENER -> {
            val cn = PhoneProbe.listener(ctx)
            if (cn != null && Build.VERSION.SDK_INT >= 30) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, cn.flattenToString())
            else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        // Android's own "Let app always run in background?" dialog (needs REQUEST_IGNORE_BATTERY_OPTIMIZATIONS in the manifest).
        Perm.BATTERY -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg(ctx))
        else -> null
    }

    /** Fallbacks, in order, when a page does not open on this build. */
    fun fallbacks(ctx: Context, p: Perm): List<Intent> = when (p) {
        Perm.ACCESSIBILITY -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        Perm.NOTIFICATION_LISTENER -> listOf(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        Perm.BATTERY -> listOf(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), appInfo(ctx))
        else -> listOf(appInfo(ctx))
    }

    /** Starts the first intent that opens. Returns the one that did (null: none). */
    fun open(a: Activity, first: Intent?, rest: List<Intent>): Intent? {
        for (i in listOfNotNull(first) + rest) {
            try { a.startActivity(i); return i } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
        }
        return null
    }
}
