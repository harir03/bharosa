package app.bharosa.core.fix

/** ConnectivityManager.RESTRICT_BACKGROUND_STATUS_* as plain values. */
enum class DataSaverStatus {
    /** Data Saver off. */
    DISABLED,
    /** Data Saver ON, but Bharosa itself is exempt. Still ON for the person's other apps. */
    WHITELISTED,
    /** Data Saver ON and it applies to Bharosa. */
    ENABLED;

    val on: Boolean get() = this != DISABLED
}

/** Everything DATA_SAVER reads before it decides. */
data class NetState(
    val airplane: Boolean,
    val dataSaver: DataSaverStatus,
    /** ConnectivityManager.activeNetwork != null */
    val hasNetwork: Boolean,
    /** NET_CAPABILITY_VALIDATED on the active network: it actually reaches the internet. */
    val validated: Boolean,
    /** The active network is mobile data (TRANSPORT_CELLULAR). */
    val cellular: Boolean = false,
    /** NetworkCapabilities.getLinkDownstreamBandwidthKbps: Android's own estimate; 0 when unknown. Needs no permission. */
    val downKbps: Int = 0,
)

enum class NetCause { AIRPLANE, DATA_SAVER, NO_NETWORK, NO_INTERNET,
    /** Mobile data works but Android estimates it below [Network.SLOW_KBPS]: what a phone set to 2G only, or stuck on 2G, looks like. */
    SLOW_NETWORK }

/** Settings pages the app can open; Android has no public setter for any of these. */
enum class NetPage { AIRPLANE, DATA_SAVER, INTERNET,
    /** The mobile network page, where 'Preferred network type' lives. */
    NETWORK_MODE }

data class NetPlan(
    val fault: Boolean,
    val causes: List<NetCause>,
    /** The page for the first cause, or null when there is no fault. */
    val page: NetPage?,
    val readout: List<String>,
    /** The question before the fix. */
    val say: Tri,
    /** What to tell the person once the page is open. */
    val guide: Tri?,
)

/**
 * DATA_SAVER: "internet isn't working". Airplane mode counts only when no
 * network is up (airplane mode with Wi-Fi on is normal and works). Data
 * Saver counts whenever it is on, because it stops other apps in the
 * background even when the phone is online. Order: airplane, no network,
 * connected without internet, Data Saver, then a very slow mobile network.
 *
 * The slow check (S4 "wrong network mode"): Android gives no app the
 * preferred network type without READ_PHONE_STATE, so Bharosa reads only the
 * bandwidth estimate. AOSP's default estimates (config_bandwidth_string_array)
 * are about 24 kbps for GPRS/GSM, 70 for EDGE and 115 for UMTS, and several
 * thousand for HSPA, LTE and 5G, so below [SLOW_KBPS] reads as 2G or early 3G.
 * Newer builds measure the link instead, so a weak 4G signal can read slow
 * too; the words say "as if" and the person decides. Untested on OriginOS.
 */
object Network {
    /** Below this, the mobile network counts as too slow (2G or early 3G). */
    const val SLOW_KBPS = 500

    fun readout(s: NetState) = listOf(
        "Airplane mode: " + if (s.airplane) "ON" else "off",
        "Data Saver: " + when (s.dataSaver) {
            DataSaverStatus.DISABLED -> "off"
            DataSaverStatus.WHITELISTED -> "ON (Bharosa exempt)"
            DataSaverStatus.ENABLED -> "ON"
        },
        "Active network: " + when {
            !s.hasNetwork -> "none"
            s.validated -> "yes, internet reachable"
            else -> "yes, but no internet (not validated)"
        },
    ) + if (s.hasNetwork && s.cellular) listOf("Mobile data speed (Android's estimate): " +
        if (s.downKbps > 0) "${s.downKbps} kbps" else "unknown") else emptyList()

    fun slow(s: NetState) = s.hasNetwork && s.validated && s.cellular && s.downKbps in 1 until SLOW_KBPS

    fun causes(s: NetState): List<NetCause> = buildList {
        if (!s.hasNetwork) add(if (s.airplane) NetCause.AIRPLANE else NetCause.NO_NETWORK)
        else if (!s.validated) add(NetCause.NO_INTERNET)
        if (s.dataSaver.on) add(NetCause.DATA_SAVER)
        if (slow(s)) add(NetCause.SLOW_NETWORK)
    }

    fun page(c: NetCause): NetPage = when (c) {
        NetCause.AIRPLANE -> NetPage.AIRPLANE
        NetCause.DATA_SAVER -> NetPage.DATA_SAVER
        NetCause.NO_NETWORK, NetCause.NO_INTERNET -> NetPage.INTERNET
        NetCause.SLOW_NETWORK -> NetPage.NETWORK_MODE
    }

    fun decide(s: NetState): NetPlan {
        val causes = causes(s)
        val first = causes.firstOrNull()
        val lines = readout(s) + if (first == null) listOf("Fault: none") else listOf(
            "Fault: " + causes.joinToString(),
            "Plan: open the ${page(first)} page (no public API changes it)",
        )
        return NetPlan(first != null, causes, first?.let(::page), lines, say(first), first?.let { guide(page(it)) })
    }

    fun say(first: NetCause?): Tri = when (first) {
        NetCause.AIRPLANE -> Tri("Airplane mode is on, so there is no internet. Shall I open the internet controls?",
            "एयरप्लेन मोड चालू है, इसलिए इंटरनेट नहीं है। क्या मैं इंटरनेट सेटिंग खोलूँ?",
            "ఎయిర్‌ప్లేన్ మోడ్ ఆన్‌లో ఉంది, అందుకే ఇంటర్నెట్ లేదు. ఇంటర్నెట్ సెట్టింగ్ తెరవమంటారా?")
        NetCause.DATA_SAVER -> Tri("Data Saver is on, so apps can't use the internet in the background. Shall I open it?",
            "डेटा सेवर चालू है, इसलिए ऐप्स पीछे से इंटरनेट नहीं ले पा रहे। क्या मैं इसे खोलूँ?",
            "డేటా సేవర్ ఆన్‌లో ఉంది, అందుకే యాప్‌లకు ఇంటర్నెట్ అందట్లేదు. తెరవమంటారా?")
        NetCause.NO_NETWORK -> Tri("The phone has no network now. Shall I open the internet controls?",
            "फ़ोन पर अभी कोई नेटवर्क नहीं है। क्या मैं इंटरनेट सेटिंग खोलूँ?",
            "ఫోన్‌కి ఇప్పుడు నెట్‌వర్క్ లేదు. ఇంటర్నెట్ సెట్టింగ్ తెరవమంటారా?")
        NetCause.NO_INTERNET -> Tri("The phone is connected, but the internet is not reaching it. Shall I open the internet controls?",
            "फ़ोन जुड़ा है, पर इंटरनेट नहीं आ रहा। क्या मैं इंटरनेट सेटिंग खोलूँ?",          // needs native check
            "ఫోన్ కనెక్ట్ అయ్యింది, కానీ ఇంటర్నెట్ రావట్లేదు. ఇంటర్నెట్ సెట్టింగ్ తెరవమంటారా?") // needs native check
        NetCause.SLOW_NETWORK -> Tri("The mobile internet is very slow, as if the phone is set to 2G only. Shall I open the mobile network settings?",
            "मोबाइल इंटरनेट बहुत धीमा है, जैसे फ़ोन सिर्फ़ 2G पर सेट हो। क्या मैं मोबाइल नेटवर्क सेटिंग खोलूँ?",          // needs native check
            "మొబైల్ ఇంటర్నెట్ చాలా నెమ్మదిగా ఉంది, ఫోన్ 2G కి మాత్రమే సెట్ అయినట్టు. మొబైల్ నెట్‌వర్క్ సెట్టింగ్ తెరవమంటారా?") // needs native check
        null -> Tri("Internet looks fine. Data Saver is off.", "इंटरनेट ठीक है। डेटा सेवर बंद है।",
            "ఇంటర్నెట్ బాగానే ఉంది. డేటా సేవర్ ఆఫ్‌లో ఉంది.")
    }

    fun guide(p: NetPage): Tri = when (p) {
        NetPage.DATA_SAVER -> Tri("Turn off the Data Saver switch on this page.",
            "इस पेज पर डेटा सेवर का स्विच बंद कीजिए।", "ఈ పేజీలో డేటా సేవర్ స్విచ్ ఆఫ్ చేయండి.")
        NetPage.AIRPLANE -> Tri("Turn off airplane mode on this page.",
            "इस पेज पर एयरप्लेन मोड बंद कीजिए।",                 // needs native check
            "ఈ పేజీలో ఎయిర్‌ప్లేన్ మోడ్ ఆఫ్ చేయండి.")           // needs native check
        NetPage.INTERNET -> Tri("Turn on mobile data or Wi-Fi on this panel.",
            "इस पैनल पर मोबाइल डेटा या वाई-फ़ाई चालू कीजिए।",      // needs native check
            "ఈ ప్యానెల్‌లో మొబైల్ డేటా లేదా వై-ఫై ఆన్ చేయండి.")    // needs native check
        NetPage.NETWORK_MODE -> Tri("Tap Preferred network type, then choose the 5G or 4G option.",
            "'Preferred network type' दबाइए, फिर 5G या 4G चुनिए।",                       // needs native check
            "'Preferred network type' నొక్కి, 5G లేదా 4G ఎంచుకోండి.")                    // needs native check
    }

    /**
     * Guided mode for the switch pages. The internet panel is a pop-up panel,
     * not a Settings page, so it gets no guide (the spoken step stays).
     * Hindi and Telugu labels need a native check.
     */
    fun guideWant(p: NetPage): app.bharosa.core.access.GuideWant? = when (p) {
        NetPage.DATA_SAVER -> app.bharosa.core.access.GuideWant(
            steps = listOf(app.bharosa.core.access.GuideStep(
                listOf("Use Data Saver", "Data Saver", "डेटा सेवर का उपयोग करें", "डेटा सेवर", "డేటా సేవర్‌ను ఉపయోగించండి", "డేటా సేవర్"),
                guide(p), wantChecked = false)),
            done = Tri("Done. Data Saver is off.", "हो गया। डेटा सेवर बंद है।", "అయిపోయింది. డేటా సేవర్ ఆఫ్ అయ్యింది.")) // needs native check (hi, te)
        NetPage.AIRPLANE -> app.bharosa.core.access.GuideWant(
            steps = listOf(app.bharosa.core.access.GuideStep(
                listOf("Airplane mode", "Aeroplane mode", "Flight mode", "एयरप्लेन मोड", "हवाई जहाज़ मोड", "ఎయిర్‌ప్లేన్ మోడ్"),
                guide(p), wantChecked = false)),
            done = Tri("Done. Airplane mode is off.", "हो गया। एयरप्लेन मोड बंद है।", "అయిపోయింది. ఎయిర్‌ప్లేన్ మోడ్ ఆఫ్ అయ్యింది.")) // needs native check (hi, te)
        NetPage.INTERNET -> null
        // Two steps: the row, then the recommended option. A phone that lists several
        // options with no "(recommended)" one gets the spoken step and no ring on step 2.
        NetPage.NETWORK_MODE -> app.bharosa.core.access.GuideWant(
            steps = listOf(
                app.bharosa.core.access.GuideStep(
                    listOf("Preferred network type", "Network mode", "Preferred network", "पसंदीदा नेटवर्क प्रकार", "నెట్‌వర్క్ మోడ్"),
                    guide(p)),
                app.bharosa.core.access.GuideStep(
                    listOf("5G (recommended)", "4G (recommended)", "LTE (recommended)",
                        "5G/LTE/3G/2G (auto connect)", "5G/4G/3G/2G (auto)", "LTE/3G/2G (auto connect)", "4G/3G/2G (auto)"),
                    Tri("Choose this one.", "यह वाला चुनिए।", "ఇది ఎంచుకోండి."),                // needs native check (hi, te)
                    wantChecked = true),
            ),
            done = Tri("Done. The phone can use 4G and 5G again.", "हो गया। फ़ोन फिर से 4G और 5G ले सकता है।",
                "అయిపోయింది. ఫోన్ మళ్ళీ 4G, 5G వాడగలదు.")) // needs native check (hi, te)
    }

    /** Re-read after the person used the page. */
    fun verify(after: NetState): Verdict {
        val left = causes(after)
        val r = if (left.isEmpty()) Result.PASS else Result.FAIL
        return Verdict(r, listOf(Common.verifyLine(r, if (left.isEmpty()) "online, Data Saver off, network not slow" else "still: " + left.joinToString())),
            if (r == Result.PASS) Tri("The internet is working now.", "अब इंटरनेट चल रहा है।", "ఇప్పుడు ఇంటర్నెట్ పనిచేస్తోంది.") // needs native check (hi, te)
            else say(left.first()))
    }
}
