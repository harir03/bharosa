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
)

enum class NetCause { AIRPLANE, DATA_SAVER, NO_NETWORK, NO_INTERNET }

/** Settings pages the app can open; Android has no public setter for any of these. */
enum class NetPage { AIRPLANE, DATA_SAVER, INTERNET }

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
 * connected without internet, Data Saver.
 */
object Network {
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
    )

    fun causes(s: NetState): List<NetCause> = buildList {
        if (!s.hasNetwork) add(if (s.airplane) NetCause.AIRPLANE else NetCause.NO_NETWORK)
        else if (!s.validated) add(NetCause.NO_INTERNET)
        if (s.dataSaver.on) add(NetCause.DATA_SAVER)
    }

    fun page(c: NetCause): NetPage = when (c) {
        NetCause.AIRPLANE -> NetPage.AIRPLANE
        NetCause.DATA_SAVER -> NetPage.DATA_SAVER
        NetCause.NO_NETWORK, NetCause.NO_INTERNET -> NetPage.INTERNET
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
    }

    /** Re-read after the person used the page. */
    fun verify(after: NetState): Verdict {
        val left = causes(after)
        val r = if (left.isEmpty()) Result.PASS else Result.FAIL
        return Verdict(r, listOf(Common.verifyLine(r, if (left.isEmpty()) "online, Data Saver off" else "still: " + left.joinToString())),
            if (r == Result.PASS) Tri("The internet is working now.", "अब इंटरनेट चल रहा है।", "ఇప్పుడు ఇంటర్నెట్ పనిచేస్తోంది.") // needs native check (hi, te)
            else say(left.first()))
    }
}
