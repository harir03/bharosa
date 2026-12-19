package app.bharosa.core.fix

/** TEXT_TOO_SMALL reads Settings.System.FONT_SCALE and whether Bharosa may write it. */
data class FontState(val scale: Float, val canWrite: Boolean)

/** SCREEN_DIM reads brightness (0-255 on AOSP; OEM scales may differ), auto mode and screen timeout. */
data class ScreenState(val auto: Boolean, val brightness: Int, val timeoutMs: Int, val canWrite: Boolean)

sealed class DisplayChange(val readout: String) {
    data class SetFontScale(val to: Float) : DisplayChange("FONT_SCALE -> $to")
    data class SetBrightness(val to: Int) : DisplayChange("SCREEN_BRIGHTNESS -> $to")
    data class SetTimeout(val ms: Int) : DisplayChange("SCREEN_OFF_TIMEOUT -> ${ms / 1000} s")
}

enum class DisplayCause { TEXT_SMALL, DIM, TIMEOUT_SHORT }

data class DisplayPlan(
    val fault: Boolean,
    val causes: List<DisplayCause>,
    val changes: List<DisplayChange>,
    val blockedBy: Permission?,
    val readout: List<String>,
    val say: Tri,
)

object Display {
    const val FONT_THRESHOLD = 1.15f
    const val FONT_TARGET = 1.3f
    const val DIM_BELOW = 80
    const val BRIGHT_TARGET = 200
    const val TIMEOUT_BELOW_MS = 30_000
    const val TIMEOUT_TARGET_MS = 60_000

    private fun plan(causes: List<DisplayCause>, changes: List<DisplayChange>, canWrite: Boolean, lines: List<String>, say: Tri): DisplayPlan {
        val blocked = if (changes.isNotEmpty() && !canWrite) Permission.WRITE_SETTINGS else null
        val all = lines + Common.permissionLine(Permission.WRITE_SETTINGS, canWrite) + if (causes.isEmpty()) listOf("Fault: none") else listOf(
            "Fault: " + causes.joinToString(),
            "Plan: " + changes.joinToString { it.readout } + if (blocked != null) " (blocked: needs ${blocked.readout})" else "",
        )
        return DisplayPlan(causes.isNotEmpty(), causes, changes, blocked, all, say)
    }

    fun decideFont(s: FontState): DisplayPlan {
        val small = s.scale < FONT_THRESHOLD
        return plan(if (small) listOf(DisplayCause.TEXT_SMALL) else emptyList(),
            if (small) listOf(DisplayChange.SetFontScale(FONT_TARGET)) else emptyList(), s.canWrite,
            listOf("Font scale: ${s.scale} (target $FONT_TARGET)"),
            if (small) Tri("The text is at normal size. Shall I make it bigger?",
                "अक्षर सामान्य आकार में हैं। क्या मैं इन्हें बड़ा कर दूँ?",
                "అక్షరాలు మామూలు సైజులో ఉన్నాయి. పెద్దవి చేయమంటారా?")
            else Tri("The text is already large.", "अक्षर पहले से बड़े हैं।", "అక్షరాలు ఇప్పటికే పెద్దగా ఉన్నాయి."))
    }

    fun verifyFont(after: FontState): Verdict {
        val r = if (after.scale >= FONT_THRESHOLD) Result.PASS else Result.FAIL
        return Verdict(r, listOf(Common.verifyLine(r, "font scale ${after.scale}")),
            if (r == Result.PASS) FONT_DONE else Common.NOT_FULLY)
    }

    val FONT_DONE = Tri("Done. The letters are bigger now.", "हो गया। अब अक्षर बड़े हैं।", "అయిపోయింది. ఇప్పుడు అక్షరాలు పెద్దగా ఉన్నాయి.")

    /** Said when the build refuses the FONT_SCALE write and Display settings are opened instead. */
    val FONT_BY_HAND = Tri("Tap 'Font size' on this page and move it to the right.",
        "इस पेज पर 'फ़ॉन्ट साइज़' दबाइए और उसे दाईं ओर कीजिए।",
        "ఈ పేజీలో 'ఫాంట్ సైజ్' నొక్కి కుడివైపుకి జరపండి.")

    fun undoFont(before: FontState, now: FontState): List<DisplayChange> =
        if (now.scale != before.scale) listOf(DisplayChange.SetFontScale(before.scale)) else emptyList()

    fun screenCauses(s: ScreenState): List<DisplayCause> = buildList {
        // With auto brightness on, the stored level is not what the screen shows, so it is not judged.
        if (!s.auto && s.brightness < DIM_BELOW) add(DisplayCause.DIM)
        if (s.timeoutMs < TIMEOUT_BELOW_MS) add(DisplayCause.TIMEOUT_SHORT)
    }

    fun decideScreen(s: ScreenState): DisplayPlan {
        val causes = screenCauses(s)
        val changes = buildList {
            if (DisplayCause.DIM in causes) add(DisplayChange.SetBrightness(BRIGHT_TARGET))
            if (DisplayCause.TIMEOUT_SHORT in causes) add(DisplayChange.SetTimeout(TIMEOUT_TARGET_MS))
        }
        val sec = s.timeoutMs / 1000
        val say = when (causes.firstOrNull()) {
            DisplayCause.DIM -> Tri("The screen brightness is low. Shall I make it brighter?",
                "स्क्रीन की रोशनी कम है। क्या मैं बढ़ा दूँ?", "స్క్రీన్ వెలుతురు తక్కువగా ఉంది. పెంచమంటారా?")
            DisplayCause.TIMEOUT_SHORT -> Tri("The screen turns off after $sec seconds. Shall I make it one minute?",
                "स्क्रीन $sec सेकंड में बंद हो जाती है। क्या मैं इसे एक मिनट कर दूँ?",
                "స్క్రీన్ $sec సెకన్లలో ఆఫ్ అవుతుంది. ఒక నిమిషం చేయమంటారా?")
            else -> Tri("Brightness and screen timeout look fine.", "रोशनी और स्क्रीन टाइमआउट ठीक हैं।", "వెలుతురు, స్క్రీన్ టైమౌట్ బాగానే ఉన్నాయి.")
        }
        return plan(causes, changes, s.canWrite, listOf(
            "Brightness: ${s.brightness} (auto ${if (s.auto) "on" else "off"})",
            "Screen timeout: $sec s",
        ), say)
    }

    fun verifyScreen(after: ScreenState): Verdict {
        val left = screenCauses(after)
        val r = if (left.isEmpty()) Result.PASS else Result.FAIL
        return Verdict(r, listOf(Common.verifyLine(r, "brightness ${after.brightness}, timeout ${after.timeoutMs / 1000} s" +
            if (left.isEmpty()) "" else "; still: " + left.joinToString())),
            if (r == Result.PASS) SCREEN_DONE else Common.NOT_FULLY)
    }

    val SCREEN_DONE = Tri("Done. The screen is brighter and stays on longer.", "हो गया। स्क्रीन अब ज़्यादा रोशन है।", "అయిపోయింది. స్క్రీన్ ఇప్పుడు బాగా కనిపిస్తుంది.")

    fun undoScreen(before: ScreenState, now: ScreenState): List<DisplayChange> = buildList {
        if (now.brightness != before.brightness) add(DisplayChange.SetBrightness(before.brightness))
        if (now.timeoutMs != before.timeoutMs) add(DisplayChange.SetTimeout(before.timeoutMs))
    }
}
