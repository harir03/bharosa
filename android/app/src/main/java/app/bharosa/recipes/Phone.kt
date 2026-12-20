package app.bharosa.recipes

import android.app.Activity
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.SensorPrivacyManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import app.bharosa.Check
import app.bharosa.Outcome
import app.bharosa.access.BharosaAccess
import app.bharosa.core.drive.AppBook
import app.bharosa.core.drive.BookApp
import app.bharosa.core.fix.BtState
import app.bharosa.core.fix.CallFamily
import app.bharosa.core.fix.Callee
import app.bharosa.core.fix.Common
import app.bharosa.core.fix.DayEvent
import app.bharosa.core.fix.FoundNumber
import app.bharosa.core.fix.KeyboardState
import app.bharosa.core.fix.Privacy
import app.bharosa.core.fix.Result
import app.bharosa.core.fix.RotateState
import app.bharosa.core.fix.Sensor
import app.bharosa.core.fix.SensorCause
import app.bharosa.core.fix.SensorState
import app.bharosa.core.fix.TimerPlan
import app.bharosa.core.fix.WifiState
import app.bharosa.core.match.MoreWords
import app.bharosa.open
import app.bharosa.say
import app.bharosa.service
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/*
 * The Android side of the recipes added on 20 Dec (BLUETOOTH_AUDIO,
 * WIFI_OFF, MIC_BLOCKED, CAMERA_BLOCKED, ROTATE_STUCK, KEYBOARD_LANGUAGE,
 * TIMER, REMINDER, OPEN_APP, CALL_FAMILY, CALENDAR_TODAY): reads into
 * core's plain states, and intents. Decisions are in core/fix (Radio.kt,
 * Privacy.kt, Rotate.kt, Keyboard.kt, Tasks.kt). Public Android APIs only.
 * All of it is phone-only and untested on a phone; it compiles in appcheck.
 */
object PhoneRead {
    private fun granted(ctx: Context, perm: String) = ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    /** BLUETOOTH_CONNECT is optional (Android 12+); without it only the paired names are unread. */
    fun canListBluetooth(ctx: Context) = Build.VERSION.SDK_INT < 31 || granted(ctx, android.Manifest.permission.BLUETOOTH_CONNECT)

    private val btOut: Set<Int> get() = buildSet {
        add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP); add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO); add(AudioDeviceInfo.TYPE_HEARING_AID)
        if (Build.VERSION.SDK_INT >= 31) { add(AudioDeviceInfo.TYPE_BLE_HEADSET); add(AudioDeviceInfo.TYPE_BLE_SPEAKER) }
        if (Build.VERSION.SDK_INT >= 33) add(AudioDeviceInfo.TYPE_BLE_BROADCAST)
    }

    fun bt(ctx: Context): BtState {
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter
        val on = try { adapter?.isEnabled == true } catch (_: SecurityException) { false }
        // AudioManager.getDevices needs no permission: a Bluetooth audio output is connected now.
        val out = ctx.service<AudioManager>().getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type in btOut }
        val paired = if (adapter == null || !canListBluetooth(ctx)) null else try {
            adapter.bondedDevices.orEmpty()
                .filter { d -> d.bluetoothClass?.majorDeviceClass.let { it == null || it == BluetoothClass.Device.Major.AUDIO_VIDEO } }
                .mapNotNull { it.name }.sorted()
        } catch (_: SecurityException) { null }
        return BtState(adapter != null, on, out?.let { it.productName?.toString()?.ifBlank { null } ?: "Bluetooth audio" }, paired)
    }

    fun wifi(ctx: Context): WifiState {
        val wm = ctx.applicationContext.getSystemService(WifiManager::class.java)
        val cm = ctx.service<ConnectivityManager>()
        // The Wi-Fi network itself, not the default one: with no internet on Wi-Fi, Android may move the default to mobile data.
        @Suppress("DEPRECATION")
        val wifiCaps = cm.allNetworks.mapNotNull { cm.getNetworkCapabilities(it) }.firstOrNull { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }
        val active = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        return WifiState(
            enabled = try { wm?.isWifiEnabled == true } catch (_: SecurityException) { wifiCaps != null },
            connected = wifiCaps != null,
            validated = wifiCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            airplane = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
            onMobile = active?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true &&
                active.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        )
    }

    /** The installed package of a named AppBook app, or null. */
    fun installed(ctx: Context, app: BookApp?): String? = app?.packages?.firstOrNull { pkg ->
        try { ctx.packageManager.getApplicationInfo(pkg, 0); true } catch (_: PackageManager.NameNotFoundException) { false }
    }

    /** The named app's permission for [s], and whether Android 12+'s switch for it exists. */
    fun sensor(ctx: Context, s: Sensor, appName: String?): Pair<SensorState, String?> {
        val app = appName?.let { AppBook.byName(it) }
        val pkg = installed(ctx, app)
        val granted = pkg?.let { ctx.packageManager.checkPermission(s.permission, it) == PackageManager.PERMISSION_GRANTED }
        val toggle = Build.VERSION.SDK_INT >= 31 && try {
            ctx.getSystemService(SensorPrivacyManager::class.java)?.supportsSensorToggle(
                if (s == Sensor.MIC) SensorPrivacyManager.Sensors.MICROPHONE else SensorPrivacyManager.Sensors.CAMERA) == true
        } catch (_: RuntimeException) { false }
        return SensorState(s, app?.name ?: appName, pkg != null, granted, toggle) to pkg
    }

    fun rotate(ctx: Context) = RotateState(
        Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1,
        Settings.System.canWrite(ctx))

    /** Writes ACCELEROMETER_ROTATION; may throw SecurityException or IllegalArgumentException. */
    fun setRotate(ctx: Context, on: Boolean) =
        Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (on) 1 else 0)

    private fun tag(st: android.view.inputmethod.InputMethodSubtype): String? =
        st.languageTag.ifBlank { @Suppress("DEPRECATION") st.locale }.ifBlank { null }

    fun keyboardId(ctx: Context): String? = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)

    fun keyboard(ctx: Context): KeyboardState {
        val imm = ctx.service<InputMethodManager>()
        val id = keyboardId(ctx)
        val imi = imm.enabledInputMethodList.firstOrNull { it.id == id }
        return KeyboardState(
            keyboard = imi?.loadLabel(ctx.packageManager)?.toString(),
            current = imm.currentInputMethodSubtype?.let(::tag),
            enabled = imi?.let { i -> imm.getEnabledInputMethodSubtypeList(i, true).mapNotNull(::tag) },
        )
    }

    fun canReadCalendar(ctx: Context) = granted(ctx, android.Manifest.permission.READ_CALENDAR)
    fun canReadContacts(ctx: Context) = granted(ctx, android.Manifest.permission.READ_CONTACTS)

    /**
     * The day's events from CalendarContract.Instances (recurring ones
     * included), titles and times only; null without the optional READ_CALENDAR.
     * All-day events are stored at UTC midnight, so their day is read in UTC.
     */
    fun dayEvents(ctx: Context, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<DayEvent>? {
        if (!canReadCalendar(ctx)) return null
        val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return try {
            CalendarContract.Instances.query(ctx.contentResolver,
                arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
                from - 86_400_000L, to + 86_400_000L)?.use { c ->
                val out = ArrayList<DayEvent>()
                while (c.moveToNext() && out.size < 100) {
                    val begin = Instant.ofEpochMilli(c.getLong(1))
                    val allDay = c.getInt(2) == 1
                    val at = if (allDay) LocalDateTime.ofInstant(begin, ZoneOffset.UTC) else LocalDateTime.ofInstant(begin, zone)
                    if (at.toLocalDate() == day) out += DayEvent(c.getString(0)?.ifBlank { null } ?: "(no title)", at, allDay)
                }
                out
            }
        } catch (_: SecurityException) { null } catch (_: RuntimeException) { null }
    }

    /**
     * A number for [c]: a family number saved in Bharosa first, then (only with the
     * optional READ_CONTACTS) a contact whose name has the spoken name or the relation word.
     */
    fun number(ctx: Context, c: Callee): FoundNumber? {
        c.relation?.let { r -> FamilyBook.get(ctx, r)?.let { return FoundNumber(it, r, "saved family number ($r)") } }
        c.name?.let { n -> FamilyBook.get(ctx, n.lowercase())?.let { return FoundNumber(it, n, "saved family number ($n)") } }
        if (!canReadContacts(ctx)) return null
        val all = try {
            ctx.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null)?.use { cur ->
                val out = ArrayList<Pair<String, String>>()
                while (cur.moveToNext() && out.size < 5000) {
                    val name = cur.getString(0) ?: continue
                    val num = cur.getString(1)?.let(CallFamily::clean) ?: continue
                    out += name to num
                }
                out
            }
        } catch (_: SecurityException) { null } catch (_: RuntimeException) { null } ?: return null
        val words = c.relation?.let { r -> listOf(r) + MoreWords.relations.firstOrNull { it.first == r }?.second.orEmpty() }.orEmpty()
        return CallFamily.bestContact(c, all, words)?.let { (name, num) -> FoundNumber(num, name, "contact '$name'") }
    }
}

/**
 * Family numbers saved in Bharosa (SharedPreferences "family", private to
 * the app and excluded from backup by data_extraction_rules): relation or
 * name -> number. A screen can fill it with [put]; CALL_FAMILY reads it
 * before the contacts, so it works without READ_CONTACTS.
 */
object FamilyBook {
    private const val PREFS = "family"
    fun get(ctx: Context, key: String): String? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key.trim().lowercase(), null)?.let(CallFamily::clean)
    /** False when the number is not a phone number. */
    fun put(ctx: Context, key: String, number: String): Boolean {
        val n = CallFamily.clean(number) ?: return false
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key.trim().lowercase(), n).apply()
        return true
    }
    fun remove(ctx: Context, key: String) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(key.trim().lowercase()).apply()
    fun all(ctx: Context): Map<String, String> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
}

/** Intents for the new recipes, in fallback order. */
object PhoneIntents {
    fun bluetooth() = listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS))
    fun wifi() = listOf(Intent(Settings.Panel.ACTION_WIFI), Intent(Settings.ACTION_WIFI_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS))
    fun appPage(pkg: String) = listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
    /** Android 12+ keeps "Microphone access" and "Camera access" under Privacy (or Security & privacy > Privacy controls). */
    fun privacy() = listOf(Intent(Settings.ACTION_PRIVACY_SETTINGS), Intent(Settings.ACTION_SECURITY_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    fun keyboardLanguages(imeId: String?) = listOfNotNull(
        imeId?.let { Intent(Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS).putExtra(Settings.EXTRA_INPUT_METHOD_ID, it) },
        Intent(Settings.ACTION_INPUT_METHOD_SETTINGS), Intent(Settings.ACTION_LOCALE_SETTINGS))
    fun timer(p: TimerPlan): Intent = Intent(AlarmClock.ACTION_SET_TIMER)
        .putExtra(AlarmClock.EXTRA_LENGTH, p.seconds)
        .putExtra(AlarmClock.EXTRA_MESSAGE, "Bharosa")
        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    fun dismissTimer(): Intent = Intent(AlarmClock.ACTION_DISMISS_TIMER)
    /** ACTION_DIAL only: the dialer opens with the number and the person presses call. Never ACTION_CALL. */
    fun dial(number: String): Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))
    fun contacts() = listOf(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI), Intent(Intent.ACTION_DIAL))
    fun launch(ctx: Context, pkg: String): Intent? = ctx.packageManager.getLaunchIntentForPackage(pkg)
}

/**
 * MIC_BLOCKED and CAMERA_BLOCKED share this; their Recipe objects in
 * Recipes.kt hand each call here. Opens the named app's page (Permissions)
 * or the Privacy page, guided when the accessibility service is on. Never
 * changes a permission itself: Android keeps that choice for the person.
 */
class SensorRecipe(private val sensor: Sensor) {
    @Volatile private var lastCause: SensorCause? = null
    @Volatile private var guided = false

    private fun app(slots: Map<String, String>) = slots["app"]?.takeIf { it.isNotBlank() }

    fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Privacy.decide(PhoneRead.sensor(ctx, sensor, app(slots)).first)
        return Check(p.fault, p.readout, p.say.say())
    }

    fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val (s, pkg) = PhoneRead.sensor(ctx, sensor, app(slots))
        val p = Privacy.decide(s)
        val cause = p.cause ?: return Outcome(true, "Nothing to change: " + p.readout.last(), p.say.say())
        lastCause = cause
        val want = Privacy.guideWant(s)
        guided = want != null && BharosaAccess.connected() && BharosaAccess.guide(want)
        val pages = if (cause == SensorCause.APP_DENIED && pkg != null) PhoneIntents.appPage(pkg) else PhoneIntents.privacy()
        val ok = open(ctx, pages)
        if (guided && !ok) { BharosaAccess.stopGuide(); guided = false }
        return Outcome(false, "Opened ${if (cause == SensorCause.APP_DENIED) "$pkg app page" else "Privacy page"}: $ok" +
            if (guided) "; guided mode points at each step" else "",
            (if (!ok) Common.NOT_FULLY else if (guided) Common.GUIDING else p.guide!!).say(), opened = ok)
    }

    fun verify(ctx: Context, slots: Map<String, String>): Check {
        val s = PhoneRead.sensor(ctx, sensor, app(slots)).first
        val cause = lastCause ?: Privacy.cause(s) ?: return detect(ctx, slots)
        val end = if (guided) BharosaAccess.stopGuide() else null
        guided = false
        val v = Privacy.verify(cause, s, end?.done)
        return Check(v.result == Result.FAIL, v.readout + listOfNotNull(end?.let { "Guide: ${it.readout}" }), v.say.say())
    }
}

/** True when [ctx] can show Android's own permission prompt. */
internal fun Context.activity(): Activity? = this as? Activity
