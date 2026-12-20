package app.bharosa.core.fix

import app.bharosa.core.access.GuideStep
import app.bharosa.core.access.GuideWant

/**
 * KEYBOARD_LANGUAGE: "the keyboard is in the wrong language", "I want to
 * type in Telugu". Bharosa reads the keyboard in use (Settings.Secure
 * DEFAULT_INPUT_METHOD), the language it types now
 * (InputMethodManager.getCurrentInputMethodSubtype) and the languages added
 * to it (getEnabledInputMethodSubtypeList). No app may switch another app's
 * keyboard language, so:
 * - the language is added but not in use: Android's keyboard picker opens
 *   (InputMethodManager.showInputMethodPicker) and the person taps it;
 * - it is not added: the keyboard's language page opens
 *   (Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS, else the keyboard list)
 *   and guided mode points at "Add keyboard" and the language.
 * Verify reads the language again. Nothing to undo: the person chose it.
 */
data class KeyboardState(
    /** The keyboard app's label ("Gboard"), or null when unknown. */
    val keyboard: String?,
    /** Language tag of the language typed now ("en-US", "te"), or null when the keyboard does not say. */
    val current: String?,
    /** Language tags added to the keyboard; null when it could not be read. */
    val enabled: List<String>?,
)

enum class KeyboardCause { SWITCH, ADD }

data class KeyboardPlan(val fault: Boolean, val cause: KeyboardCause?, val want: String?, val readout: List<String>, val say: Tri, val guide: Tri?)

object Keyboard {
    fun name(lang: String): Tri = when (lang.take(2).lowercase()) {
        "te" -> Tri("Telugu", "तेलुगु", "తెలుగు")
        "hi" -> Tri("Hindi", "हिंदी", "హిందీ")
        else -> Tri("English", "इंग्लिश", "ఇంగ్లీష్")
    }

    /** Two-letter language of a tag: "te-IN", "te_IN", "te" all give "te". */
    fun base(tag: String?): String? = tag?.trim()?.lowercase()?.replace('_', '-')?.substringBefore('-')?.takeIf { it.length in 2..3 }

    fun want(slots: Map<String, String>): String? = slots["lang"]?.let(::base)?.takeIf { it in setOf("te", "hi", "en") }

    fun readout(s: KeyboardState, want: String?) = listOf(
        "Keyboard: " + (s.keyboard ?: "unknown"),
        "Typing language now: " + (s.current ?: "not reported by the keyboard"),
        "Languages added: " + (s.enabled?.joinToString()?.ifEmpty { "none reported" } ?: "not readable"),
        "Wanted: " + (want ?: "not said"),
    )

    fun decide(s: KeyboardState, want: String?): KeyboardPlan {
        val lines = readout(s, want)
        val now = base(s.current)
        if (want == null) return KeyboardPlan(false, null, null, lines + "Fault: none (no language asked for)",
            (now?.let { name(it) })?.let { n -> Tri("The keyboard types ${n.en} now. Say which language you want, like 'Telugu keyboard'.",
                "कीबोर्ड अभी ${n.hi} में है। बोलिए कौन सी भाषा चाहिए, जैसे 'हिंदी कीबोर्ड'।",               // needs native check
                "కీబోర్డ్ ఇప్పుడు ${n.te}లో ఉంది. ఏ భాష కావాలో చెప్పండి, ఉదాహరణకు 'తెలుగు కీబోర్డ్'.") }   // needs native check
                ?: Tri("Say which language you want to type in, like 'Telugu keyboard'.",
                    "बोलिए किस भाषा में लिखना है, जैसे 'हिंदी कीबोर्ड'।", "ఏ భాషలో టైప్ చేయాలో చెప్పండి, ఉదాహరణకు 'తెలుగు కీబోర్డ్'."),  // needs native check
            null)
        val w = name(want)
        if (now == want) return KeyboardPlan(false, null, want, lines + "Fault: none (already ${w.en})",
            Tri("The keyboard already types ${w.en}.", "कीबोर्ड पहले से ${w.hi} में है।", "కీబోర్డ్ ఇప్పటికే ${w.te}లో ఉంది."), null)  // needs native check
        val added = s.enabled?.mapNotNull(::base)?.contains(want) == true
        val cause = if (added) KeyboardCause.SWITCH else KeyboardCause.ADD
        val say = when (cause) {
            KeyboardCause.SWITCH -> Tri("${w.en} is added to the keyboard, but not in use. Shall I open the keyboard picker so you can choose ${w.en}?",
                "${w.hi} कीबोर्ड में जुड़ी है, पर चालू नहीं है। क्या मैं कीबोर्ड चुनने की सूची खोलूँ, ताकि आप ${w.hi} चुनें?",            // needs native check
                "${w.te} కీబోర్డ్‌లో ఉంది, కానీ వాడుకలో లేదు. ${w.te} ఎంచుకోవడానికి కీబోర్డ్ లిస్ట్ తెరవమంటారా?")                    // needs native check
            KeyboardCause.ADD -> Tri("${w.en} is not added to the keyboard yet. Shall I open the keyboard's languages so you can add it?",
                "${w.hi} अभी कीबोर्ड में नहीं जुड़ी। क्या मैं कीबोर्ड की भाषाएँ खोलूँ, ताकि आप उसे जोड़ें?",                              // needs native check
                "${w.te} ఇంకా కీబోర్డ్‌లో చేర్చలేదు. చేర్చడానికి కీబోర్డ్ భాషలు తెరవమంటారా?")                                         // needs native check
        }
        return KeyboardPlan(true, cause, want, lines + listOf("Fault: ${cause.name} (${w.en})",
            "Plan: " + if (cause == KeyboardCause.SWITCH) "InputMethodManager.showInputMethodPicker; the person taps ${w.en}"
            else "open the keyboard's language settings; guided mode points at 'Add keyboard' and ${w.en}"), say, guide(cause, want))
    }

    fun guide(c: KeyboardCause, want: String): Tri {
        val w = name(want)
        return when (c) {
            KeyboardCause.SWITCH -> Tri("Tap ${w.en} in the list. Later, the globe key or a long press on the space bar switches language.",
                "सूची में ${w.hi} दबाइए। बाद में ग्लोब बटन या स्पेस बार दबाकर रखने से भाषा बदलती है।",          // needs native check
                "లిస్ట్‌లో ${w.te} నొక్కండి. తర్వాత గ్లోబ్ బటన్ లేదా స్పేస్ బార్ నొక్కి పట్టుకుంటే భాష మారుతుంది.")  // needs native check
            KeyboardCause.ADD -> Tri("Tap 'Languages', then 'Add keyboard', then ${w.en}, then Done.",
                "'भाषाएँ' दबाइए, फिर 'कीबोर्ड जोड़ें', फिर ${w.hi}, फिर 'हो गया'।",                             // needs native check
                "'భాషలు' నొక్కండి, తర్వాత 'కీబోర్డ్‌ను జోడించు', తర్వాత ${w.te}, తర్వాత 'పూర్తయింది'.")           // needs native check
        }
    }

    /** Guided mode on the keyboard's settings: Languages > Add keyboard > the language. Gboard's labels; others assumed. */
    fun guideWant(c: KeyboardCause, want: String): GuideWant? {
        if (c != KeyboardCause.ADD) return null
        val w = name(want)
        return GuideWant(listOf(
            GuideStep(listOf("Languages", "भाषाएं", "भाषाएँ", "భాషలు"), Tri("Tap 'Languages'.", "'भाषाएँ' दबाइए।", "'భాషలు' నొక్కండి.")),   // needs native check
            GuideStep(listOf("Add keyboard", "Add a keyboard", "कीबोर्ड जोड़ें", "కీబోర్డ్‌ను జోడించు"),
                Tri("Tap 'Add keyboard'.", "'कीबोर्ड जोड़ें' दबाइए।", "'కీబోర్డ్‌ను జోడించు' నొక్కండి.")),                          // needs native check
            GuideStep(listOf(w.en, w.hi, w.te), Tri("Tap ${w.en}.", "${w.hi} दबाइए।", "${w.te} నొక్కండి.")),                    // needs native check
        ), inPackages = emptySet(),
            done = Tri("${w.en} is chosen.", "${w.hi} चुन ली।", "${w.te} ఎంచుకున్నారు."))                                     // needs native check
    }

    fun verify(want: String, after: KeyboardState): Verdict {
        val w = name(want)
        val now = base(after.current)
        return when {
            now == want -> Verdict(Result.PASS, listOf(Common.verifyLine(Result.PASS, "typing language ${after.current}")),
                Checked.line("the keyboard types ${w.en} now.", "कीबोर्ड अब ${w.hi} में है।", "కీబోర్డ్ ఇప్పుడు ${w.te}లో ఉంది."))  // needs native check
            after.enabled?.mapNotNull(::base)?.contains(want) == true -> Verdict(Result.CANNOT_READ,
                listOf(Common.verifyLine(Result.CANNOT_READ, "${w.en} added; the keyboard reports ${after.current ?: "no language"} until it opens")),
                Tri("${w.en} is added. When the keyboard opens, press the globe key to choose it.",
                    "${w.hi} जुड़ गई। कीबोर्ड खुलने पर ग्लोब बटन दबाकर उसे चुनिए।",             // needs native check
                    "${w.te} చేర్చారు. కీబోర్డ్ తెరిచినప్పుడు గ్లోబ్ బటన్ నొక్కి ఎంచుకోండి."))      // needs native check
            else -> Verdict(Result.FAIL, listOf(Common.verifyLine(Result.FAIL, "typing language ${after.current ?: "unknown"}, ${w.en} not added")),
                Common.NOT_FULLY)
        }
    }
}
