package app.bharosa.core.fix

import app.bharosa.core.access.GuideStep
import app.bharosa.core.access.GuideWant

/*
 * BLUETOOTH_AUDIO and WIFI_OFF. Android gives apps no setter for either
 * radio (BluetoothAdapter.enable and WifiManager.setWifiEnabled do nothing
 * for apps that target Android 10/13 and later), so after the yes Bharosa
 * opens the exact switch (the Wi-Fi panel, the Bluetooth page) and, with the
 * accessibility service on, points at it in guided mode. Verify reads the
 * radio again and says "I checked".
 */

/** I checked: said before every read-back that passed. */
object Checked {
    fun line(en: String, hi: String, te: String) = Tri("I checked: $en", "मैंने जाँच लिया: $hi", "చెక్ చేశాను: $te")
}

// ---------------------------------------------------------------- Bluetooth

/**
 * What BLUETOOTH_AUDIO reads. [audioOut] comes from AudioManager.getDevices
 * (no permission needed): a Bluetooth headset, A2DP or LE audio output is
 * connected now. [paired] is the bonded device list, read only when the
 * optional BLUETOOTH_CONNECT is granted (null when it is not).
 */
data class BtState(
    val hasBluetooth: Boolean,
    val on: Boolean,
    val audioOut: String?,
    val paired: List<String>?,
)

enum class BtCause { OFF, NOT_CONNECTED, NOT_PAIRED }

data class BtPlan(val fault: Boolean, val cause: BtCause?, val readout: List<String>, val say: Tri, val guide: Tri?)

object Bluetooth {
    fun readout(s: BtState): List<String> = listOf(
        "Bluetooth: " + when { !s.hasBluetooth -> "none on this phone"; s.on -> "on"; else -> "OFF" },
        "Bluetooth audio connected: " + (s.audioOut ?: "none"),
        "Paired devices: " + when { s.paired == null -> "not read (BLUETOOTH_CONNECT not granted; optional)"
            s.paired.isEmpty() -> "none"; else -> s.paired.joinToString() },
    )

    fun cause(s: BtState): BtCause? = when {
        !s.hasBluetooth -> null
        !s.on -> BtCause.OFF
        s.audioOut != null -> null
        s.paired != null && s.paired.isEmpty() -> BtCause.NOT_PAIRED
        else -> BtCause.NOT_CONNECTED
    }

    fun decide(s: BtState): BtPlan {
        val c = cause(s)
        val lines = readout(s) + if (c == null) listOf("Fault: none") else listOf("Fault: $c",
            "Plan: open the Bluetooth page (apps can't switch Bluetooth or connect a device themselves)")
        val names = s.paired?.take(3)?.joinToString(", ")
        val say = when (c) {
            null -> if (!s.hasBluetooth) Tri("This phone has no Bluetooth.", "इस फ़ोन में ब्लूटूथ नहीं है।", "ఈ ఫోన్‌లో బ్లూటూత్ లేదు.")  // needs native check
                else Tri("Bluetooth is on and ${s.audioOut} is connected.", "ब्लूटूथ चालू है और ${s.audioOut} जुड़ा है।",          // needs native check
                    "బ్లూటూత్ ఆన్‌లో ఉంది, ${s.audioOut} కనెక్ట్ అయ్యింది.")                                                        // needs native check
            BtCause.OFF -> Tri("Bluetooth is off, so the earphones can't connect. Shall I open the Bluetooth switch?",
                "ब्लूटूथ बंद है, इसलिए ईयरफ़ोन नहीं जुड़ रहे। क्या मैं ब्लूटूथ का स्विच खोलूँ?",                 // needs native check
                "బ్లూటూత్ ఆఫ్‌లో ఉంది, అందుకే ఇయర్‌ఫోన్లు కనెక్ట్ అవ్వట్లేదు. బ్లూటూత్ స్విచ్ తెరవమంటారా?")     // needs native check
            BtCause.NOT_CONNECTED -> Tri("Bluetooth is on, but no earphones are connected" + (names?.let { ". Paired: $it" } ?: "") +
                ". Shall I open Bluetooth so you can tap your earphones?",
                "ब्लूटूथ चालू है, पर कोई ईयरफ़ोन नहीं जुड़ा" + (names?.let { "। जोड़े हुए: $it" } ?: "") +
                    "। क्या मैं ब्लूटूथ खोलूँ, ताकि आप अपने ईयरफ़ोन दबा सकें?",                                   // needs native check
                "బ్లూటూత్ ఆన్‌లో ఉంది, కానీ ఇయర్‌ఫోన్లు కనెక్ట్ కాలేదు" + (names?.let { ". జత చేసినవి: $it" } ?: "") +
                    ". మీ ఇయర్‌ఫోన్లను నొక్కడానికి బ్లూటూత్ తెరవమంటారా?")                                       // needs native check
            BtCause.NOT_PAIRED -> Tri("No earphones have been paired with this phone yet. Shall I open Bluetooth to pair them?",
                "इस फ़ोन से अभी तक कोई ईयरफ़ोन नहीं जोड़ा गया। क्या मैं जोड़ने के लिए ब्लूटूथ खोलूँ?",             // needs native check
                "ఈ ఫోన్‌తో ఇంకా ఏ ఇయర్‌ఫోన్లూ జత చేయలేదు. జత చేయడానికి బ్లూటూత్ తెరవమంటారా?")                  // needs native check
        }
        return BtPlan(c != null, c, lines, say, c?.let(::guide))
    }

    fun guide(c: BtCause): Tri = when (c) {
        BtCause.OFF -> Tri("Turn on the Bluetooth switch at the top of this page.",
            "इस पेज पर ऊपर ब्लूटूथ का स्विच चालू कीजिए।",              // needs native check
            "ఈ పేజీలో పైన బ్లూటూత్ స్విచ్ ఆన్ చేయండి.")              // needs native check
        BtCause.NOT_CONNECTED -> Tri("Tap your earphones' name in the list. Keep the earphones close and switched on.",
            "सूची में अपने ईयरफ़ोन का नाम दबाइए। ईयरफ़ोन पास रखिए और चालू रखिए।",        // needs native check
            "లిస్ట్‌లో మీ ఇయర్‌ఫోన్ పేరు నొక్కండి. ఇయర్‌ఫోన్లు దగ్గరగా, ఆన్‌లో ఉంచండి.")    // needs native check
        BtCause.NOT_PAIRED -> Tri("Put the earphones in pairing mode, then tap 'Pair new device' and tap their name.",
            "ईयरफ़ोन को पेयरिंग मोड में रखिए, फिर 'नया डिवाइस जोड़ें' दबाइए और उनका नाम दबाइए।",    // needs native check
            "ఇయర్‌ఫోన్లను పెయిరింగ్ మోడ్‌లో పెట్టి, 'కొత్త పరికరాన్ని జత చేయండి' నొక్కి, వాటి పేరు నొక్కండి.") // needs native check
    }

    /** Guided mode on the Bluetooth page: the switch, or the earphones' row (by the paired names when known). */
    fun guideWant(s: BtState): GuideWant? = when (cause(s)) {
        BtCause.OFF -> GuideWant(listOf(GuideStep(listOf("Use Bluetooth", "Bluetooth", "ब्लूटूथ का उपयोग करें", "ब्लूटूथ",
            "బ్లూటూత్ ఉపయోగించండి", "బ్లూటూత్"), guide(BtCause.OFF), wantChecked = true)),
            done = Tri("Bluetooth is on.", "ब्लूटूथ चालू है।", "బ్లూటూత్ ఆన్ అయ్యింది."))   // needs native check
        BtCause.NOT_CONNECTED -> s.paired?.takeIf { it.isNotEmpty() }?.let { names ->
            GuideWant(listOf(GuideStep(names, guide(BtCause.NOT_CONNECTED))),
                done = Tri("The earphones are tapped.", "ईयरफ़ोन दबा दिए।", "ఇయర్‌ఫోన్లు నొక్కారు."))     // needs native check
        }
        BtCause.NOT_PAIRED -> GuideWant(listOf(GuideStep(listOf("Pair new device", "Pair new devices", "नया डिवाइस जोड़ें",
            "కొత్త పరికరాన్ని జత చేయండి"), guide(BtCause.NOT_PAIRED))),
            done = Tri("The pairing page is open.", "जोड़ने का पेज खुल गया।", "జత చేసే పేజీ తెరుచుకుంది."))     // needs native check
        null -> null
    }

    fun verify(after: BtState): Verdict {
        val left = cause(after)
        return if (left == null && after.audioOut != null) Verdict(Result.PASS,
            listOf(Common.verifyLine(Result.PASS, "Bluetooth on, audio connected: ${after.audioOut}")),
            Checked.line("${after.audioOut} is connected.", "${after.audioOut} जुड़ गया है।", "${after.audioOut} కనెక్ట్ అయ్యింది."))  // needs native check
        else Verdict(Result.FAIL, listOf(Common.verifyLine(Result.FAIL, "still: ${left ?: "no Bluetooth audio"}")),
            when (left) {
                BtCause.OFF -> Tri("Bluetooth is still off.", "ब्लूटूथ अब भी बंद है।", "బ్లూటూత్ ఇంకా ఆఫ్‌లోనే ఉంది.")   // needs native check
                else -> Tri("The earphones are not connected yet. Switch them off and on, keep them close, then ask me again.",
                    "ईयरफ़ोन अभी नहीं जुड़े। उन्हें बंद करके चालू कीजिए, पास रखिए, फिर मुझसे दोबारा पूछिए।",      // needs native check
                    "ఇయర్‌ఫోన్లు ఇంకా కనెక్ట్ కాలేదు. వాటిని ఆఫ్ చేసి ఆన్ చేయండి, దగ్గరగా ఉంచి, మళ్ళీ అడగండి.")   // needs native check
            })
    }
}

// ---------------------------------------------------------------- Wi-Fi

/**
 * What WIFI_OFF reads: WifiManager.isWifiEnabled (ACCESS_WIFI_STATE, a normal
 * permission) and the active network's transport and validation
 * (ACCESS_NETWORK_STATE). [onMobile]: the phone is online over mobile data.
 */
data class WifiState(
    val enabled: Boolean,
    val connected: Boolean,
    val validated: Boolean,
    val airplane: Boolean,
    val onMobile: Boolean = false,
)

enum class WifiCause { OFF, NOT_CONNECTED, NO_INTERNET }

data class WifiPlan(val fault: Boolean, val cause: WifiCause?, val readout: List<String>, val say: Tri, val guide: Tri?)

object Wifi {
    fun readout(s: WifiState) = listOf(
        "Wi-Fi: " + if (s.enabled) "on" else "OFF",
        "Wi-Fi network: " + when { !s.connected -> "not connected"; s.validated -> "connected, internet reachable"
            else -> "connected, but no internet (not validated)" },
        "Airplane mode: " + if (s.airplane) "ON" else "off",
    ) + if (s.onMobile) listOf("Online over mobile data now") else emptyList()

    fun cause(s: WifiState): WifiCause? = when {
        !s.enabled -> WifiCause.OFF
        !s.connected -> WifiCause.NOT_CONNECTED
        !s.validated -> WifiCause.NO_INTERNET
        else -> null
    }

    fun decide(s: WifiState): WifiPlan {
        val c = cause(s)
        val lines = readout(s) + if (c == null) listOf("Fault: none") else listOf("Fault: $c",
            "Plan: open the Wi-Fi panel (Settings.Panel.ACTION_WIFI); apps can't switch Wi-Fi or join a network themselves")
        val say = when (c) {
            null -> Tri("Wi-Fi is on and the internet works on it.", "वाई-फ़ाई चालू है और उस पर इंटरनेट चल रहा है।",   // needs native check
                "వై-ఫై ఆన్‌లో ఉంది, దానిలో ఇంటర్నెట్ పనిచేస్తోంది.")                                                // needs native check
            WifiCause.OFF -> Tri("Wi-Fi is off. Shall I open the Wi-Fi switch?",
                "वाई-फ़ाई बंद है। क्या मैं वाई-फ़ाई का स्विच खोलूँ?",                       // needs native check
                "వై-ఫై ఆఫ్‌లో ఉంది. వై-ఫై స్విచ్ తెరవమంటారా?")                          // needs native check
            WifiCause.NOT_CONNECTED -> Tri("Wi-Fi is on, but the phone is not joined to any Wi-Fi network. Shall I open the list of networks?",
                "वाई-फ़ाई चालू है, पर फ़ोन किसी वाई-फ़ाई से नहीं जुड़ा। क्या मैं नेटवर्क की सूची खोलूँ?",    // needs native check
                "వై-ఫై ఆన్‌లో ఉంది, కానీ ఫోన్ ఏ వై-ఫై నెట్‌వర్క్‌కీ కనెక్ట్ కాలేదు. నెట్‌వర్క్‌ల లిస్ట్ తెరవమంటారా?") // needs native check
            WifiCause.NO_INTERNET -> Tri("The phone is joined to Wi-Fi, but no internet comes through it. The router may need switching off and on. Shall I open the Wi-Fi list so you can choose another network?",
                "फ़ोन वाई-फ़ाई से जुड़ा है, पर उससे इंटरनेट नहीं आ रहा। राउटर बंद करके चालू करना पड़ सकता है। क्या मैं वाई-फ़ाई की सूची खोलूँ?",  // needs native check
                "ఫోన్ వై-ఫైకి కనెక్ట్ అయ్యింది, కానీ దాని ద్వారా ఇంటర్నెట్ రావట్లేదు. రూటర్ ఆఫ్ చేసి ఆన్ చేయాల్సి రావచ్చు. వై-ఫై లిస్ట్ తెరవమంటారా?") // needs native check
        }
        return WifiPlan(c != null, c, lines, say, c?.let(::guide))
    }

    fun guide(c: WifiCause): Tri = when (c) {
        WifiCause.OFF -> Tri("Turn on the Wi-Fi switch on this panel.", "इस पैनल पर वाई-फ़ाई का स्विच चालू कीजिए।",   // needs native check
            "ఈ ప్యానెల్‌లో వై-ఫై స్విచ్ ఆన్ చేయండి.")                                                             // needs native check
        WifiCause.NOT_CONNECTED, WifiCause.NO_INTERNET -> Tri("Tap your home Wi-Fi name in the list.",
            "सूची में अपने घर के वाई-फ़ाई का नाम दबाइए।",          // needs native check
            "లిస్ట్‌లో మీ ఇంటి వై-ఫై పేరు నొక్కండి.")              // needs native check
    }

    /** Guided mode for the Wi-Fi settings page (the panel is a pop-up, so the ring shows only when the page opens instead). */
    fun guideWant(c: WifiCause): GuideWant? = if (c != WifiCause.OFF) null else GuideWant(
        listOf(GuideStep(listOf("Use Wi-Fi", "Wi-Fi", "वाई-फ़ाई का उपयोग करें", "वाई-फ़ाई", "వై-ఫై ఉపయోగించండి", "వై-ఫై"),
            guide(WifiCause.OFF), wantChecked = true)),
        done = Tri("Wi-Fi is on.", "वाई-फ़ाई चालू है।", "వై-ఫై ఆన్ అయ్యింది."))   // needs native check

    fun verify(after: WifiState): Verdict {
        val left = cause(after)
        return if (left == null) Verdict(Result.PASS, listOf(Common.verifyLine(Result.PASS, "Wi-Fi connected and validated")),
            Checked.line("Wi-Fi is connected and the internet works.", "वाई-फ़ाई जुड़ा है और इंटरनेट चल रहा है।",    // needs native check
                "వై-ఫై కనెక్ట్ అయ్యింది, ఇంటర్నెట్ పనిచేస్తోంది."))                                                  // needs native check
        else Verdict(Result.FAIL, listOf(Common.verifyLine(Result.FAIL, "still: $left")), decide(after).say)
    }
}
