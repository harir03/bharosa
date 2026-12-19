package app.bharosa.recipes

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.MediaStore
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import app.bharosa.core.fix.AlarmPlan
import app.bharosa.core.fix.AppNotifState
import app.bharosa.core.fix.CalEvent
import app.bharosa.core.fix.Event
import app.bharosa.core.fix.DataSaverStatus
import app.bharosa.core.fix.DisplayChange
import app.bharosa.core.fix.EventPlan
import app.bharosa.core.fix.Filter
import app.bharosa.core.fix.FontState
import app.bharosa.core.fix.NetPage
import app.bharosa.core.fix.NetState
import app.bharosa.core.fix.Permission
import app.bharosa.core.fix.Ringer
import app.bharosa.core.fix.RoutePlan
import app.bharosa.core.fix.ScreenState
import app.bharosa.core.fix.SoundChange
import app.bharosa.core.fix.SoundState
import app.bharosa.core.fix.Storage
import app.bharosa.core.fix.StorageState
import app.bharosa.service
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * The thin Android side of the recipes: read the phone into core's plain
 * state classes, apply core's changes, and build intents. No decisions here;
 * those are in core/fix and tested on the JVM. Everything in this file is
 * phone-only and untested on a real phone (compiled against android-all 35;
 * Robolectric tests in app/src/test/java/app/bharosa/recipes run on the laptop).
 */

/** Reads the phone's state. */
object Read {
    fun filter(raw: Int): Filter = when (raw) {
        NotificationManager.INTERRUPTION_FILTER_ALL -> Filter.ALL
        NotificationManager.INTERRUPTION_FILTER_PRIORITY -> Filter.PRIORITY
        NotificationManager.INTERRUPTION_FILTER_ALARMS -> Filter.ALARMS
        NotificationManager.INTERRUPTION_FILTER_NONE -> Filter.NONE
        else -> Filter.UNKNOWN
    }

    fun ringer(raw: Int): Ringer = when (raw) {
        AudioManager.RINGER_MODE_SILENT -> Ringer.SILENT
        AudioManager.RINGER_MODE_VIBRATE -> Ringer.VIBRATE
        else -> Ringer.NORMAL
    }

    fun sound(ctx: Context): SoundState {
        val nm = ctx.service<NotificationManager>()
        val am = ctx.service<AudioManager>()
        return SoundState(
            filter(nm.currentInterruptionFilter),
            ringer(am.ringerMode),
            am.getStreamVolume(AudioManager.STREAM_RING),
            am.getStreamMaxVolume(AudioManager.STREAM_RING),
            nm.isNotificationPolicyAccessGranted,
        )
    }

    fun dataSaver(raw: Int): DataSaverStatus = when (raw) {
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> DataSaverStatus.ENABLED
        ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> DataSaverStatus.WHITELISTED
        else -> DataSaverStatus.DISABLED
    }

    fun net(ctx: Context): NetState {
        val cm = ctx.service<ConnectivityManager>()
        val active = cm.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        return NetState(
            airplane = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
            dataSaver = dataSaver(cm.restrictBackgroundStatus),
            hasNetwork = active != null,
            validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            cellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
            downKbps = caps?.linkDownstreamBandwidthKbps ?: 0,
        )
    }

    fun appNotif(ctx: Context, pkg: String): AppNotifState {
        val pm = ctx.packageManager
        val info = try { pm.getApplicationInfo(pkg, 0) } catch (_: PackageManager.NameNotFoundException) { null }
        val name = info?.let { pm.getApplicationLabel(it).toString() } ?: knownName(pkg)
        val nm = ctx.service<NotificationManager>()
        return AppNotifState(
            packageName = pkg,
            appName = name,
            installed = info != null,
            filter = filter(nm.currentInterruptionFilter),
            ignoringBatteryOptimizations = ctx.service<PowerManager>().isIgnoringBatteryOptimizations(pkg),
            policyAccess = nm.isNotificationPolicyAccessGranted,
        )
    }

    /** A spoken name for an app that is not installed (so no label can be read). */
    private fun knownName(pkg: String) = when (pkg) {
        "com.whatsapp" -> "WhatsApp"
        "com.phonepe.app" -> "PhonePe"
        "com.google.android.youtube" -> "YouTube"
        "org.telegram.messenger" -> "Telegram"
        else -> pkg
    }

    fun font(ctx: Context) = FontState(
        Settings.System.getFloat(ctx.contentResolver, Settings.System.FONT_SCALE, 1f),
        Settings.System.canWrite(ctx),
    )

    fun screen(ctx: Context): ScreenState {
        val cr = ctx.contentResolver
        return ScreenState(
            auto = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
            brightness = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128),
            timeoutMs = Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 60000),
            canWrite = Settings.System.canWrite(ctx),
        )
    }

    /** READ_CALENDAR is optional: asked on the first-run screen, only to check that an event was saved. */
    fun canReadCalendar(ctx: Context) =
        ctx.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /**
     * Events of any calendar that start within [Event.MATCH_MS] of `p`'s start,
     * from CalendarContract.Instances (recurring events included). Null when
     * Bharosa may not read the calendar or the query fails. Reads titles and
     * start times only.
     */
    fun calendar(ctx: Context, p: EventPlan, zone: ZoneId = ZoneId.systemDefault()): List<CalEvent>? {
        if (!canReadCalendar(ctx)) return null
        val at = p.beginMillis(zone)
        return try {
            CalendarContract.Instances.query(ctx.contentResolver,
                arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN),
                at - Event.MATCH_MS, at + Event.MATCH_MS)?.use { c ->
                val out = ArrayList<CalEvent>()
                while (c.moveToNext() && out.size < 50) out += CalEvent(c.getString(0) ?: "", c.getLong(1))
                out
            }
        } catch (_: SecurityException) { null } catch (_: RuntimeException) { null }
    }

    /** The permission that lets Bharosa list videos on this Android version. */
    fun videoPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_VIDEO
        else android.Manifest.permission.READ_EXTERNAL_STORAGE

    /**
     * Free space on the data partition, and videos older than a year that are
     * not favourites (at most [MAX_VIDEOS], oldest first). `uris` is what the
     * trash request would move; nothing here changes the phone.
     */
    fun storage(ctx: Context, uris: MutableList<Uri>? = null): StorageState {
        val fs = StatFs(Environment.getDataDirectory().path)
        val readable = ctx.checkSelfPermission(videoPermission()) == PackageManager.PERMISSION_GRANTED
        var count = 0
        var bytes = 0L
        if (readable) {
            val cutoff = Instant.now().epochSecond - Storage.OLD_DAYS * 86_400L
            val where = StringBuilder("${MediaStore.Video.Media.DATE_ADDED} < ?")
            if (Build.VERSION.SDK_INT >= 30) where.append(" AND ${MediaStore.MediaColumns.IS_FAVORITE} = 0" +
                " AND ${MediaStore.MediaColumns.IS_TRASHED} = 0")
            try {
                ctx.contentResolver.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.SIZE),
                    where.toString(), arrayOf(cutoff.toString()),
                    "${MediaStore.Video.Media.DATE_ADDED} ASC")?.use { c ->
                    while (c.moveToNext() && count < MAX_VIDEOS) {
                        count++
                        bytes += c.getLong(1)
                        uris?.add(android.content.ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0)))
                    }
                }
            } catch (_: SecurityException) {
                return StorageState(fs.availableBytes, fs.totalBytes, false, 0, 0, Build.VERSION.SDK_INT >= 30)
            }
        }
        return StorageState(fs.availableBytes, fs.totalBytes, readable, count, bytes, Build.VERSION.SDK_INT >= 30)
    }

    const val MAX_VIDEOS = 1000

    /** The soonest alarm of any app, from AlarmManager.getNextAlarmClock(), in the phone's time zone. */
    fun nextAlarm(ctx: Context, zone: ZoneId = ZoneId.systemDefault()): LocalDateTime? =
        ctx.service<AlarmManager>().nextAlarmClock?.triggerTime?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zone) }
}

/** Applies core's changes. May throw SecurityException; callers catch it. Returns what was done, for the readout. */
object Apply {
    fun filterValue(f: Filter): Int = when (f) {
        Filter.ALL -> NotificationManager.INTERRUPTION_FILTER_ALL
        Filter.PRIORITY -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
        Filter.ALARMS -> NotificationManager.INTERRUPTION_FILTER_ALARMS
        Filter.NONE -> NotificationManager.INTERRUPTION_FILTER_NONE
        Filter.UNKNOWN -> error("never set UNKNOWN")
    }

    fun ringerValue(r: Ringer): Int = when (r) {
        Ringer.NORMAL -> AudioManager.RINGER_MODE_NORMAL
        Ringer.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
        Ringer.SILENT -> AudioManager.RINGER_MODE_SILENT
    }

    fun sound(ctx: Context, changes: List<SoundChange>): List<String> {
        val nm = ctx.service<NotificationManager>()
        val am = ctx.service<AudioManager>()
        val done = mutableListOf<String>()
        for (c in changes) {
            when (c) {
                is SoundChange.SetFilter -> nm.setInterruptionFilter(filterValue(c.to))
                is SoundChange.SetRinger -> am.ringerMode = ringerValue(c.to)
                is SoundChange.RaiseRingVolume ->
                    if (am.getStreamVolume(AudioManager.STREAM_RING) == 0) am.setStreamVolume(AudioManager.STREAM_RING, c.to, 0)
                    else { done += "ring volume already ${am.getStreamVolume(AudioManager.STREAM_RING)}"; continue }
                is SoundChange.SetRingVolume -> am.setStreamVolume(AudioManager.STREAM_RING, c.to, 0)
            }
            done += c.readout
        }
        return done
    }

    fun display(ctx: Context, changes: List<DisplayChange>): List<String> {
        val cr = ctx.contentResolver
        for (c in changes) when (c) {
            is DisplayChange.SetFontScale -> Settings.System.putFloat(cr, Settings.System.FONT_SCALE, c.to)
            is DisplayChange.SetBrightness -> Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, c.to)
            is DisplayChange.SetTimeout -> Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, c.ms)
        }
        return changes.map { it.readout }
    }
}

/** Intents, in fallback order where there is more than one. */
object Intents {
    fun permissionPage(ctx: Context, p: Permission): Intent = when (p) {
        Permission.NOTIFICATION_POLICY -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        Permission.WRITE_SETTINGS -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName))
        // A runtime permission: the app's own page, where Permissions > Photos and videos is.
        Permission.VIDEOS -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
    }

    fun netPage(p: NetPage): List<Intent> = when (p) {
        NetPage.AIRPLANE -> listOf(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS),
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        NetPage.DATA_SAVER -> listOf(Intent("android.settings.DATA_SAVER_SETTINGS"),   // AOSP page, not a public constant
            Intent(Settings.ACTION_DATA_USAGE_SETTINGS), Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        NetPage.INTERNET -> listOf(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        // AOSP opens the mobile network page (with 'Preferred network type') for DATA_ROAMING_SETTINGS. Untested on OriginOS.
        NetPage.NETWORK_MODE -> listOf(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }

    /** The app's own info page (battery is one tap in), then Android's list of battery-optimised apps. */
    fun appBattery(pkg: String): List<Intent> = listOf(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

    fun storagePage(): List<Intent> = listOf(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        Intent("android.os.storage.action.MANAGE_STORAGE"), Intent(Settings.ACTION_SETTINGS))

    fun appNotifications(pkg: String): List<Intent> = listOf(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")),
    )

    fun alarm(p: AlarmPlan): Intent = Intent(AlarmClock.ACTION_SET_ALARM)
        .putExtra(AlarmClock.EXTRA_HOUR, p.hour)
        .putExtra(AlarmClock.EXTRA_MINUTES, p.minute)
        .putExtra(AlarmClock.EXTRA_MESSAGE, p.label)
        .putExtra(AlarmClock.EXTRA_SKIP_UI, p.skipUi)
        .apply { if (p.days.isNotEmpty()) putExtra(AlarmClock.EXTRA_DAYS, ArrayList(p.days)) }

    fun showAlarms(): Intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)

    fun event(p: EventPlan, zone: ZoneId = ZoneId.systemDefault()): Intent = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, p.title)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, p.beginMillis(zone))
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, p.endMillis(zone))
        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false)
        .putExtra(CalendarContract.Events.DESCRIPTION, "Added by Bharosa")

    fun route(p: RoutePlan): List<Intent> = listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse(p.geoUri)),
        Intent(Intent.ACTION_VIEW, Uri.parse(p.navigationUri)).setPackage("com.google.android.apps.maps"),
        Intent(Intent.ACTION_VIEW, Uri.parse(p.webUri)),
    )
}
