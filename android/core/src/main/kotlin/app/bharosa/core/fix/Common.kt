package app.bharosa.core.fix

/*
 * Plain types shared by the Fix and Do decisions. Pure Kotlin: the app reads
 * the phone's state into these data classes, calls a decision function, and
 * applies what it returns. Every decision is unit-tested on the JVM.
 */

/** One line in the two languages of version one (English, Hindi). The app turns it into its `Say`. */
data class Tri(val en: String, val hi: String) {
    fun all(): List<String> = listOf(en, hi)
}

/** A permission the person grants once on a Settings page. */
enum class Permission(val readout: String) {
    NOTIFICATION_POLICY("Do Not Disturb access (notification policy)"),
    WRITE_SETTINGS("Modify system settings (WRITE_SETTINGS)"),
    /** Runtime permission READ_MEDIA_VIDEO (Android 13+) or READ_EXTERNAL_STORAGE, to count old videos. */
    VIDEOS("Videos (READ_MEDIA_VIDEO)"),
}

/** Result of re-reading the phone after a fix. */
enum class Result { PASS, FAIL, CANNOT_READ }

/** What `verify` reports. `readout` starts with "Verify: PASS", "Verify: FAIL" or "Verify: CANNOT READ". */
data class Verdict(val result: Result, val readout: List<String>, val say: Tri)

/** NotificationManager.INTERRUPTION_FILTER_* as plain values. */
enum class Filter(val readout: String) {
    ALL("off"),
    PRIORITY("ON (priority only)"),
    ALARMS("ON (alarms only)"),
    NONE("ON (total silence)"),
    UNKNOWN("unknown");

    /** Do Not Disturb is on for every filter except ALL. UNKNOWN is not treated as on. */
    val dndOn: Boolean get() = this != ALL && this != UNKNOWN
}

/** AudioManager.RINGER_MODE_* as plain values. */
enum class Ringer(val readout: String) { NORMAL("normal"), VIBRATE("VIBRATE"), SILENT("SILENT") }

/** Lines every recipe shares. */
object Common {
    val ASK_POLICY = Tri(
        "Please allow Bharosa on this page once, then ask me again.",
        "इस पेज पर एक बार भरोसा को अनुमति दीजिए, फिर मुझसे दोबारा पूछिए।",
    )
    val ASK_WRITE = Tri(
        "Please turn on 'Modify system settings' for Bharosa on this page, then ask me again.",
        "इस पेज पर भरोसा के लिए 'सिस्टम सेटिंग बदलें' चालू कीजिए, फिर दोबारा पूछिए।",
    )
    val ASK_VIDEOS = Tri(
        "Please allow Bharosa to see your videos on this page, under Permissions, then ask me again. I only count them.",
        "इस पेज पर अनुमतियों में भरोसा को वीडियो देखने की अनुमति दीजिए, फिर दोबारा पूछिए। मैं सिर्फ़ गिनता हूँ।",   // needs native check
    )
    /** Said when the page opens in guided mode; the guide then speaks each step itself. */
    val GUIDING = Tri(
        "I opened the page. Look for the yellow ring and arrow: press what it points at.",
        "मैंने पेज खोल दिया है। पीला घेरा और तीर देखिए, जिस पर वह इशारा करे उसे दबाइए।",       // needs native check
    )

    /** Said by the guide when the tap job stopped and the person must press the switch. */
    val COULD_NOT_PRESS = Tri("I could not press it safely, so I will show you where to press.",
        "मैं इसे सुरक्षित रूप से नहीं दबा पाया, इसलिए मैं दिखाता हूँ कहाँ दबाना है।")                        // needs native check

    val NOT_FULLY = Tri(
        "I could not fix it fully.",
        "मैं इसे पूरी तरह ठीक नहीं कर पाया।",
    )
    val UNDONE = Tri(
        "I have put it back the way it was.",
        "मैंने इसे पहले जैसा कर दिया।",               // needs native check
    )
    val NOTHING_TO_UNDO = Tri(
        "I have not changed anything, so there is nothing to put back.",
        "मैंने कुछ नहीं बदला, इसलिए वापस करने को कुछ नहीं है।",   // needs native check
    )

    fun permissionLine(p: Permission, granted: Boolean) =
        p.readout + ": " + if (granted) "granted" else "NOT granted (asked on fix)"

    fun ask(p: Permission): Tri = when (p) {
        Permission.NOTIFICATION_POLICY -> ASK_POLICY
        Permission.WRITE_SETTINGS -> ASK_WRITE
        Permission.VIDEOS -> ASK_VIDEOS
    }

    fun verifyLine(r: Result, detail: String) = "Verify: " + when (r) {
        Result.PASS -> "PASS"
        Result.FAIL -> "FAIL"
        Result.CANNOT_READ -> "CANNOT READ"
    } + if (detail.isEmpty()) "" else " ($detail)"
}
