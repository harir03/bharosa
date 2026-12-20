package app.bharosa.core.setup

import app.bharosa.core.fix.Tri

/**
 * "Download everything in onboarding" (Hari, 20 Dec): every language's
 * listening pack, every voice, the Gemma model file and the cloud AI check,
 * so nothing is missing later. Each item is checked first, fetched only when
 * missing, and ends READY (was there), DONE (fetched now), FAILED (with a
 * reason; can be tried again), NOT_POSSIBLE (this phone can't) or SKIPPED.
 *
 * Bharosa downloads nothing itself: Android's speech service fetches the
 * listening packs, the text-to-speech engine its voices, and the system
 * DownloadManager the model file. The cloud AI check is one small labelled
 * request to Bharosa's own endpoint. Pure state machine; app/setup/SetupRunner drives it.
 */
enum class SetupId(val langTag: String?, val interactive: Boolean, val weight: Int) {
    SPEECH_TE("te-IN", false, 2), SPEECH_HI("hi-IN", false, 2), SPEECH_EN("en-IN", false, 2),
    /** A voice opens the engine's own install page, so only one at a time, with the person. */
    VOICE_TE("te-IN", true, 1), VOICE_HI("hi-IN", true, 1), VOICE_EN("en-IN", true, 1),
    GEMMA(null, false, 6),
    CLOUD_AI(null, false, 1);

    val isSpeech get() = name.startsWith("SPEECH_")
    val isVoice get() = name.startsWith("VOICE_")
}

enum class ItemState(val settled: Boolean) {
    UNKNOWN(false), CHECKING(false), NEEDED(false), WORKING(false),
    READY(true), DONE(true), FAILED(true), NOT_POSSIBLE(true), SKIPPED(true),
}

enum class FailReason(val readout: String) {
    NO_NETWORK("no internet connection"),
    NO_SPACE("not enough space on the phone"),
    TIMED_OUT("took too long"),
    REFUSED("the phone or the person said no"),
    ENGINE("the phone's service reported an error"),
    UNKNOWN("unknown error"),
}

data class SetupItem(
    val id: SetupId,
    val state: ItemState = ItemState.UNKNOWN,
    /** 0..1 while working, when the downloader says how far it is. */
    val progress: Float? = null,
    val reason: FailReason? = null,
    val since: Long = 0L,
    val tries: Int = 0,
)

class SetupItems(ids: List<SetupId> = SetupId.entries) {
    companion object {
        /** How long an item may stay WORKING before it reads as timed out. */
        fun limitMs(id: SetupId): Long = when {
            id == SetupId.GEMMA -> 3 * 60 * 60_000L      // a big file on a slow line
            id == SetupId.CLOUD_AI -> 20_000L
            id.isVoice -> 15 * 60_000L                    // the person is on the engine's page
            else -> 20 * 60_000L                          // the speech service fetches in the background
        }
    }

    private val items = LinkedHashMap<SetupId, SetupItem>().apply { ids.forEach { put(it, SetupItem(it)) } }

    val all: List<SetupItem> get() = items.values.toList()
    operator fun get(id: SetupId): SetupItem = items.getValue(id)

    private fun set(id: SetupId, f: (SetupItem) -> SetupItem) { items[id]?.let { items[id] = f(it) } }

    fun checking(id: SetupId, nowMs: Long) = set(id) { if (it.state == ItemState.UNKNOWN) it.copy(state = ItemState.CHECKING, since = nowMs) else it }

    /**
     * What a check found. [have]: already on the phone. [canGet]: the phone
     * can fetch it. A check that finds it while it was being fetched ends DONE.
     */
    fun checked(id: SetupId, have: Boolean, canGet: Boolean, nowMs: Long) = set(id) {
        when {
            have -> it.copy(state = if (it.state == ItemState.WORKING || it.tries > 0) ItemState.DONE else ItemState.READY,
                progress = null, reason = null, since = nowMs)
            it.state == ItemState.WORKING -> it   // still on its way
            it.state == ItemState.SKIPPED || it.state == ItemState.FAILED -> it
            canGet -> it.copy(state = ItemState.NEEDED, since = nowMs)
            else -> it.copy(state = ItemState.NOT_POSSIBLE, since = nowMs)
        }
    }

    /** The fetch was asked for. Only a NEEDED item (or a FAILED one, tried again) starts. */
    fun started(id: SetupId, nowMs: Long): Boolean {
        val it = items[id] ?: return false
        if (it.state != ItemState.NEEDED) return false
        items[id] = it.copy(state = ItemState.WORKING, progress = null, reason = null, since = nowMs, tries = it.tries + 1)
        return true
    }

    fun progress(id: SetupId, done: Long, total: Long?, nowMs: Long? = null) = set(id) {
        if (it.state != ItemState.WORKING) it
        else {
            val p = if (total != null && total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else null
            // A download that is still moving is not stuck: its time limit counts from the last step forward.
            val moved = p != null && p > (it.progress ?: 0f)
            it.copy(progress = p, since = if (moved) nowMs ?: it.since else it.since)
        }
    }

    fun finished(id: SetupId, ok: Boolean, reason: FailReason? = null, nowMs: Long) = set(id) {
        if (it.state != ItemState.WORKING && it.state != ItemState.CHECKING) it
        else if (ok) it.copy(state = ItemState.DONE, progress = null, reason = null, since = nowMs)
        else it.copy(state = ItemState.FAILED, progress = null, reason = reason ?: FailReason.UNKNOWN, since = nowMs)
    }

    /** Try a failed item again: back to NEEDED. */
    fun retry(id: SetupId): Boolean {
        val it = items[id] ?: return false
        if (it.state != ItemState.FAILED && it.state != ItemState.SKIPPED) return false
        items[id] = it.copy(state = ItemState.NEEDED, reason = null)
        return true
    }

    fun skip(id: SetupId) = set(id) { if (it.state.settled && it.state != ItemState.FAILED) it else it.copy(state = ItemState.SKIPPED, progress = null) }

    /** Items working past their limit become FAILED (TIMED_OUT); returns them. */
    fun tick(nowMs: Long): List<SetupId> {
        val late = items.values.filter { it.state == ItemState.WORKING && nowMs - it.since > limitMs(it.id) }.map { it.id }
        late.forEach { id -> set(id) { it.copy(state = ItemState.FAILED, reason = FailReason.TIMED_OUT, progress = null, since = nowMs) } }
        return late
    }

    /**
     * What to fetch now: every NEEDED background item, plus the first NEEDED
     * interactive one (a voice page) when no other interactive one is open.
     */
    fun toStart(): List<SetupId> {
        val needed = items.values.filter { it.state == ItemState.NEEDED }.map { it.id }
        val background = needed.filter { !it.interactive }
        val pageOpen = items.values.any { it.id.interactive && it.state == ItemState.WORKING }
        val page = if (pageOpen) null else needed.firstOrNull { it.interactive }
        return background + listOfNotNull(page)
    }

    /** Every item ended one way or another; the onboarding may move on. */
    val settled: Boolean get() = items.values.all { it.state.settled }

    /** How far the whole step is, 0..1, by weight; a working item counts by its progress. */
    val overall: Float get() {
        val total = items.values.sumOf { it.id.weight }.toFloat()
        if (total == 0f) return 1f
        val done = items.values.sumOf { i ->
            when {
                i.state.settled -> i.id.weight.toDouble()
                i.state == ItemState.WORKING -> i.id.weight * (i.progress ?: 0f).toDouble()
                else -> 0.0
            }
        }
        return (done / total).toFloat().coerceIn(0f, 1f)
    }

    val failed: List<SetupId> get() = items.values.filter { it.state == ItemState.FAILED }.map { it.id }

    /** One line per item for the step log. */
    fun readout(): List<String> = items.values.map { i ->
        "setup ${i.id}: ${i.state}" + (i.progress?.let { " ${(it * 100).toInt()}%" } ?: "") + (i.reason?.let { " (${it.readout})" } ?: "")
    }

    // ---- words ---------------------------------------------------------------------

    fun label(id: SetupId): Tri = SetupWords.label(id)
    fun line(id: SetupId): Tri = SetupWords.line(get(id))
}

object SetupWords {
    private fun lang(tag: String?): Tri = when (tag?.take(2)) {
        "te" -> Tri("Telugu", "तेलुगु", "తెలుగు")
        "hi" -> Tri("Hindi", "हिंदी", "హిందీ")
        else -> Tri("English", "अंग्रेज़ी", "ఇంగ్లీష్")
    }

    fun label(id: SetupId): Tri {
        val l = lang(id.langTag)
        return when {
            id.isSpeech -> Tri("Listening in ${l.en}", "${l.hi} में सुनना", "${l.te}లో వినడం")         // needs native check
            id.isVoice -> Tri("Speaking in ${l.en}", "${l.hi} में बोलना", "${l.te}లో మాట్లాడటం")         // needs native check
            id == SetupId.GEMMA -> Tri("Gemma AI on this phone", "इस फ़ोन पर Gemma AI", "ఈ ఫోన్‌లో Gemma AI") // needs native check
            else -> Tri("Cloud AI (uses the internet)", "क्लाउड AI (इंटरनेट से)", "క్లౌడ్ AI (ఇంటర్నెట్‌తో)")   // needs native check
        }
    }

    fun line(i: SetupItem): Tri = when (i.state) {
        ItemState.UNKNOWN, ItemState.CHECKING -> Tri("Checking…", "जाँच रहा है…", "చూస్తోంది…")            // needs native check
        ItemState.NEEDED -> Tri("Not on the phone yet", "अभी फ़ोन पर नहीं है", "ఇంకా ఫోన్‌లో లేదు")           // needs native check
        ItemState.WORKING -> i.progress?.let { p ->
            val pc = (p * 100).toInt()
            Tri("Downloading… $pc%", "डाउनलोड हो रहा है… $pc%", "డౌన్‌లోడ్ అవుతోంది… $pc%")                    // needs native check
        } ?: if (i.id.isVoice) Tri("Install it on the page that opened", "खुले पेज पर इसे इंस्टॉल कीजिए", "తెరిచిన పేజీలో ఇన్‌స్టాల్ చేయండి") // needs native check
            else if (i.id == SetupId.CLOUD_AI) Tri("Checking the connection…", "कनेक्शन जाँच रहा है…", "కనెక్షన్ చూస్తోంది…") // needs native check
            else Tri("Downloading…", "डाउनलोड हो रहा है…", "డౌన్‌లోడ్ అవుతోంది…")                               // needs native check
        ItemState.READY -> if (i.id == SetupId.CLOUD_AI) Tri("✓ Connected", "✓ जुड़ा है", "✓ కనెక్ట్ అయింది")   // needs native check
            else Tri("✓ Ready", "✓ तैयार", "✓ సిద్ధం")                                                             // needs native check
        ItemState.DONE -> if (i.id == SetupId.CLOUD_AI) Tri("✓ Connected", "✓ जुड़ा है", "✓ కనెక్ట్ అయింది")    // needs native check
            else Tri("✓ Done", "✓ हो गया", "✓ అయిపోయింది")                                                         // needs native check
        ItemState.FAILED -> when (i.reason) {
            FailReason.NO_NETWORK -> Tri("✗ No internet. Try again later.", "✗ इंटरनेट नहीं। बाद में फिर कोशिश करें।", "✗ ఇంటర్నెట్ లేదు. తర్వాత మళ్ళీ ప్రయత్నించండి.") // needs native check
            FailReason.NO_SPACE -> Tri("✗ Not enough space on the phone.", "✗ फ़ोन में जगह कम है।", "✗ ఫోన్‌లో స్థలం సరిపోదు.")           // needs native check
            FailReason.TIMED_OUT -> Tri("✗ Took too long. Try again.", "✗ बहुत देर लगी। फिर कोशिश करें।", "✗ చాలా సమయం పట్టింది. మళ్ళీ ప్రయత్నించండి.") // needs native check
            else -> Tri("✗ Didn't work. Try again.", "✗ नहीं हुआ। फिर कोशिश करें।", "✗ కాలేదు. మళ్ళీ ప్రయత్నించండి.")                   // needs native check
        }
        ItemState.NOT_POSSIBLE -> if (i.id.isSpeech) Tri("This phone can't listen offline in this language; it will use its online listening.",
            "यह फ़ोन इस भाषा में बिना इंटरनेट नहीं सुन सकता; ऑनलाइन सुनना इस्तेमाल होगा।",                                              // needs native check
            "ఈ ఫోన్ ఈ భాషలో ఇంటర్నెట్ లేకుండా వినలేదు; ఆన్‌లైన్ వినడం వాడుతుంది.")                                                    // needs native check
            else if (i.id == SetupId.GEMMA) Tri("This build can't run Gemma on the phone; keywords and the cloud AI still work.",
            "यह संस्करण फ़ोन पर Gemma नहीं चला सकता; कीवर्ड और क्लाउड AI चलते रहेंगे।",                                                // needs native check
            "ఈ వెర్షన్ ఫోన్‌లో Gemma నడపలేదు; కీవర్డ్‌లు, క్లౌడ్ AI పనిచేస్తాయి.")                                                     // needs native check
            else if (i.id == SetupId.CLOUD_AI) Tri("Cloud AI is turned off.", "क्लाउड AI बंद है।", "క్లౌడ్ AI ఆఫ్‌లో ఉంది.")                 // needs native check
            else Tri("This phone has no voice for this language.", "इस फ़ोन में इस भाषा की आवाज़ नहीं है।", "ఈ ఫోన్‌లో ఈ భాషకు గొంతు లేదు.") // needs native check
        ItemState.SKIPPED -> Tri("Skipped", "छोड़ा", "వదిలేశారు")                                                                     // needs native check
    }

    /** Said when the step settles: how many are ready and which failed. */
    fun settledSay(items: SetupItems): Tri {
        val failed = items.failed.map { label(it) }
        if (failed.isEmpty()) return Tri("Everything is ready.", "सब कुछ तैयार है।", "అన్నీ సిద్ధంగా ఉన్నాయి.")   // needs native check
        return Tri("Not ready: ${failed.joinToString(", ") { it.en }}. You can try again from the menu.",
            "तैयार नहीं: ${failed.joinToString(", ") { it.hi }}। मेन्यू से फिर कोशिश कर सकते हैं।",               // needs native check
            "సిద్ధం కాలేదు: ${failed.joinToString(", ") { it.te }}. మెనూ నుంచి మళ్ళీ ప్రయత్నించవచ్చు.")            // needs native check
    }
}

/**
 * The Gemma model file fetched by Android's DownloadManager: the same model
 * the Gemma model screen links to (core/model/ModelFile.PAGE), saved where an
 * adb-pushed file goes (app/model/PickedModel.pushed), so the engine finds it
 * with no picker. It is written under a temporary name first and renamed only
 * when complete and big enough, so a half file is never loaded.
 */
object GemmaDownload {
    /** The file in the model's Hugging Face repo (assumed to be at the top of `main`; check on a phone). */
    val URL: String = app.bharosa.core.model.ModelFile.PAGE + "/resolve/main/" + app.bharosa.core.model.GemmaPrompt.FILE
    /** Relative to the app's external files dir, as PickedModel.pushed. */
    val TARGET: String = "models/" + app.bharosa.core.model.GemmaPrompt.FILE
    val PARTIAL: String = TARGET + ".part"

    /** What to do with a finished download of [bytes]: keep it (rename to TARGET) or throw it away. */
    fun keep(bytes: Long): Boolean = bytes >= app.bharosa.core.model.ModelFile.MIN_BYTES

    /** DownloadManager's status and reason codes (as plain ints) to an item end; null while still running. */
    fun end(status: Int, reason: Int): Pair<Boolean, FailReason?>? = when (status) {
        STATUS_SUCCESSFUL -> true to null
        STATUS_FAILED -> false to when (reason) {
            ERROR_INSUFFICIENT_SPACE -> FailReason.NO_SPACE
            ERROR_HTTP_DATA_ERROR, ERROR_CANNOT_RESUME, ERROR_TOO_MANY_REDIRECTS, ERROR_UNHANDLED_HTTP_CODE -> FailReason.NO_NETWORK
            else -> FailReason.UNKNOWN
        }
        else -> null
    }

    // android.app.DownloadManager constants, copied so this stays pure Kotlin.
    const val STATUS_PENDING = 1
    const val STATUS_RUNNING = 2
    const val STATUS_PAUSED = 4
    const val STATUS_SUCCESSFUL = 8
    const val STATUS_FAILED = 16
    const val ERROR_UNHANDLED_HTTP_CODE = 1002
    const val ERROR_HTTP_DATA_ERROR = 1004
    const val ERROR_TOO_MANY_REDIRECTS = 1005
    const val ERROR_INSUFFICIENT_SPACE = 1006
    const val ERROR_CANNOT_RESUME = 1008
}
