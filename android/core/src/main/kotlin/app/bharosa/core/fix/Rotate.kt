package app.bharosa.core.fix

/**
 * ROTATE_STUCK: Settings.System.ACCELEROMETER_ROTATION (1 = auto-rotate on),
 * written with WRITE_SETTINGS like the font and brightness fixes. "The
 * screen doesn't turn" wants it on; "the screen keeps turning" (slot
 * want=still) wants it off. Verify reads it again; undo writes the old value.
 */
data class RotateState(val auto: Boolean, val canWrite: Boolean)

data class RotatePlan(val fault: Boolean, val to: Boolean?, val blockedBy: Permission?, val readout: List<String>, val say: Tri)

object Rotate {
    fun wantsStill(slots: Map<String, String>) = slots["want"]?.trim()?.lowercase() == "still"

    fun decide(s: RotateState, still: Boolean): RotatePlan {
        val wrong = if (still) s.auto else !s.auto
        val to = if (wrong) !s.auto else null
        val blocked = if (wrong && !s.canWrite) Permission.WRITE_SETTINGS else null
        val lines = listOf("Auto-rotate (ACCELEROMETER_ROTATION): " + if (s.auto) "on" else "OFF",
            "Wanted: " + if (still) "screen stays still" else "screen turns with the phone",
            Common.permissionLine(Permission.WRITE_SETTINGS, s.canWrite)) +
            if (to == null) listOf("Fault: none") else listOf("Fault: auto-rotate ${if (s.auto) "on" else "off"}",
                "Plan: ACCELEROMETER_ROTATION -> ${if (to) 1 else 0}" + if (blocked != null) " (blocked: needs ${blocked.readout})" else "")
        val say = when {
            to == true -> Tri("Auto-rotate is off, so the screen stays upright. Shall I turn auto-rotate on?",
                "ऑटो-रोटेट बंद है, इसलिए स्क्रीन सीधी ही रहती है। क्या मैं ऑटो-रोटेट चालू कर दूँ?",                // needs native check
                "ఆటో-రొటేట్ ఆఫ్‌లో ఉంది, అందుకే స్క్రీన్ నిలువుగానే ఉంటుంది. ఆటో-రొటేట్ ఆన్ చేయమంటారా?")          // needs native check
            to == false -> Tri("Auto-rotate is on, so the screen turns when the phone tilts. Shall I turn it off, so it stays upright?",
                "ऑटो-रोटेट चालू है, इसलिए फ़ोन झुकाने पर स्क्रीन घूमती है। क्या मैं इसे बंद कर दूँ, ताकि स्क्रीन सीधी रहे?",   // needs native check
                "ఆటో-రొటేట్ ఆన్‌లో ఉంది, అందుకే ఫోన్ వంచితే స్క్రీన్ తిరుగుతుంది. నిలువుగా ఉండేలా ఆఫ్ చేయమంటారా?")       // needs native check
            still -> Tri("Auto-rotate is already off, so the screen should stay upright.",
                "ऑटो-रोटेट पहले से बंद है, स्क्रीन सीधी रहनी चाहिए।", "ఆటో-రొటేట్ ఇప్పటికే ఆఫ్‌లో ఉంది, స్క్రీన్ నిలువుగా ఉండాలి.")  // needs native check
            else -> Tri("Auto-rotate is already on. Turn the phone fully sideways and wait a moment. Some apps only show upright.",
                "ऑटो-रोटेट पहले से चालू है। फ़ोन पूरा आड़ा कीजिए और थोड़ा रुकिए। कुछ ऐप सिर्फ़ सीधे ही दिखते हैं।",    // needs native check
                "ఆటో-రొటేట్ ఇప్పటికే ఆన్‌లో ఉంది. ఫోన్‌ని పూర్తిగా అడ్డంగా తిప్పి కాసేపు ఆగండి. కొన్ని యాప్‌లు నిలువుగానే చూపిస్తాయి.")  // needs native check
        }
        return RotatePlan(to != null, to, blocked, lines, say)
    }

    fun verify(after: RotateState, still: Boolean): Verdict {
        val ok = if (still) !after.auto else after.auto
        val r = if (ok) Result.PASS else Result.FAIL
        return Verdict(r, listOf(Common.verifyLine(r, "ACCELEROMETER_ROTATION ${if (after.auto) 1 else 0}")),
            if (!ok) Common.NOT_FULLY
            else if (still) Checked.line("auto-rotate is off; the screen stays upright.", "ऑटो-रोटेट बंद है; स्क्रीन सीधी रहेगी।",   // needs native check
                "ఆటో-రొటేట్ ఆఫ్; స్క్రీన్ నిలువుగా ఉంటుంది.")                                                                      // needs native check
            else Checked.line("auto-rotate is on; turn the phone sideways.", "ऑटो-रोटेट चालू है; फ़ोन आड़ा कीजिए।",                  // needs native check
                "ఆటో-రొటేట్ ఆన్; ఫోన్ అడ్డంగా తిప్పండి."))                                                                            // needs native check
    }

    /** The value to write back, or null when nothing differs. */
    fun undo(before: RotateState, now: RotateState): Boolean? = if (before.auto != now.auto) before.auto else null
}
