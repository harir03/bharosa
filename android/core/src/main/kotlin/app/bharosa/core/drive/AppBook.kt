package app.bharosa.core.drive

/**
 * The apps Bharosa may open by name, in the words an elder uses for them.
 * [handOver] apps (payments, banks, the app store) are only opened: Bharosa
 * never reads or taps inside them, and says the rest is the person's to do.
 * An app that is not listed here can still be found by its launcher label
 * on the phone (the app side does that); it is then treated as listed and
 * not handed over, unless its label names a payment or a bank.
 * Hindi and Telugu names need a native check.
 */
data class BookApp(val name: String, val packages: List<String>, val words: List<String>, val handOver: Boolean = false)

object AppBook {
    val apps: List<BookApp> = listOf(
        BookApp("WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b"), listOf("whatsapp", "watsapp", "whats app", "व्हाट्सएप", "व्हाट्सऐप", "వాట్సాప్", "వాట్సప్")),
        BookApp("YouTube", listOf("com.google.android.youtube"), listOf("youtube", "you tube", "यूट्यूब", "यूटूब", "యూట్యూబ్")),
        BookApp("Messages", listOf("com.google.android.apps.messaging", "com.android.mms", "com.android.messaging"), listOf("messages", "sms", "मैसेज", "संदेश", "మెసేజెస్", "సందేశాలు")),
        BookApp("Phone", listOf("com.google.android.dialer", "com.android.dialer", "com.android.contacts"), listOf("phone app", "dialer", "डायलर", "ఫోన్ యాప్")),
        BookApp("Contacts", listOf("com.google.android.contacts", "com.android.contacts"), listOf("contacts", "कॉन्टैक्ट", "संपर्क", "కాంటాక్ట్స్", "కాంటాక్టులు")),
        BookApp("Camera", listOf("com.android.camera", "com.google.android.GoogleCamera", "com.vivo.camera"), listOf("camera", "कैमरा", "కెమెరా")),
        BookApp("Photos", listOf("com.google.android.apps.photos", "com.vivo.gallery", "com.android.gallery3d"), listOf("photos", "gallery", "फोटो", "गैलरी", "ఫోటోలు", "గ్యాలరీ")),
        BookApp("Maps", listOf("com.google.android.apps.maps"), listOf("maps", "google maps", "map", "मैप", "नक्शा", "మ్యాప్స్", "మ్యాప్")),
        BookApp("Chrome", listOf("com.android.chrome"), listOf("chrome", "browser", "क्रोम", "క్రోమ్")),
        BookApp("Gmail", listOf("com.google.android.gm"), listOf("gmail", "email", "mail", "जीमेल", "ఈమెయిల్", "జీమెయిల్")),
        BookApp("Clock", listOf("com.google.android.deskclock", "com.android.deskclock", "com.vivo.clock"), listOf("clock", "घड़ी", "గడియారం")),
        BookApp("Calendar", listOf("com.google.android.calendar", "com.android.calendar", "com.vivo.calendar"), listOf("calendar", "कैलेंडर", "క్యాలెండర్")),
        BookApp("Settings", listOf("com.android.settings", "com.vivo.settings"), listOf("settings", "सेटिंग", "సెట్టింగ్స్", "సెట్టింగులు")),
        BookApp("Telegram", listOf("org.telegram.messenger"), listOf("telegram", "टेलीग्राम", "టెలిగ్రామ్")),
        BookApp("Facebook", listOf("com.facebook.katana", "com.facebook.lite"), listOf("facebook", "फेसबुक", "ఫేస్‌బుక్")),
        BookApp("Instagram", listOf("com.instagram.android"), listOf("instagram", "इंस्टाग्राम", "ఇన్‌స్టాగ్రామ్")),
        BookApp("PhonePe", listOf("com.phonepe.app"), listOf("phonepe", "phone pe", "फोनपे", "ఫోన్‌పే"), handOver = true),
        BookApp("Google Pay", listOf("com.google.android.apps.nbu.paisa.user"), listOf("google pay", "gpay", "गूगल पे", "గూగుల్ పే"), handOver = true),
        BookApp("Paytm", listOf("net.one97.paytm"), listOf("paytm", "पेटीएम", "పేటీఎం"), handOver = true),
        BookApp("BHIM", listOf("in.org.npci.upiapp"), listOf("bhim", "भीम", "భీమ్"), handOver = true),
        BookApp("Play Store", listOf("com.android.vending"), listOf("play store", "playstore", "प्ले स्टोर", "ప్లే స్టోర్"), handOver = true),
    )

    /** Words in a launcher label that make an unlisted app a hand-over (payments and banks). */
    private val MONEY_WORDS = listOf("bank", "pay", "upi", "wallet", "loan", "insurance", "बैंक", "బ్యాంక్")

    fun moneyLabel(label: String): Boolean = MONEY_WORDS.any { label.lowercase().contains(it) }

    fun byName(name: String): BookApp? = apps.firstOrNull { it.name.equals(name, ignoreCase = true) || name.lowercase() in it.words }

    fun byPackage(pkg: String): BookApp? = apps.firstOrNull { pkg in it.packages }

    /** The app the sentence names, the longest matching word first ("google maps" before "maps"). */
    fun mentioned(text: String): Pair<BookApp, String>? {
        val t = text.lowercase()
        return apps.flatMap { a -> a.words.map { a to it } }
            .sortedByDescending { it.second.length }
            .firstOrNull { (_, w) -> Regex("(?<![\\p{L}])" + Regex.escape(w) + "(?![\\p{L}])").containsMatchIn(t) || (w.any { it.code > 0x900 } && w in t) }
    }
}
