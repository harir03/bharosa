package app.bharosa.core.fix

/** Everything CALLS_SILENT reads before it decides. */
data class SoundState(
    val filter: Filter,
    val ringer: Ringer,
    val ringVolume: Int,
    val maxVolume: Int,
    val policyAccess: Boolean,
)

enum class SoundCause { DND_ON, SILENT, VIBRATE, RING_VOLUME_ZERO }

/** One change the app makes, in list order. */
sealed class SoundChange(val readout: String) {
    data class SetFilter(val to: Filter) : SoundChange("interruption filter -> $to")
    data class SetRinger(val to: Ringer) : SoundChange("ringer mode -> $to")
    /** Fix: applied only if the ring volume still reads 0 when this step runs
     *  (leaving silent mode usually restores the last volume by itself). */
    data class RaiseRingVolume(val to: Int) : SoundChange("ring volume -> $to if still 0")
    /** Undo: set the ring volume back exactly. */
    data class SetRingVolume(val to: Int) : SoundChange("ring volume -> $to")
}

data class SoundPlan(
    val fault: Boolean,
    val causes: List<SoundCause>,
    val changes: List<SoundChange>,
    /** Non-null when a change needs a permission the person has not granted; then change nothing. */
    val blockedBy: Permission?,
    val readout: List<String>,
    val say: Tri,
)

/**
 * CALLS_SILENT: "calls aren't ringing". Causes in order of how much they hide:
 * Do Not Disturb, silent or vibrate mode, ring volume at zero. The fix clears
 * all of them in one go (DND first, then ringer, then volume).
 */
object Sound {
    /** Ring volume after the fix: 70 % of the maximum, at least 1. */
    fun target(max: Int): Int = if (max <= 0) 0 else maxOf(1, (max * 0.7).toInt())

    fun readout(s: SoundState) = listOf(
        "Do Not Disturb: " + s.filter.readout,
        "Ringer mode: " + s.ringer.readout,
        "Ring volume: ${s.ringVolume} / ${s.maxVolume}",
        Common.permissionLine(Permission.NOTIFICATION_POLICY, s.policyAccess),
    )

    fun causes(s: SoundState): List<SoundCause> = buildList {
        if (s.filter.dndOn) add(SoundCause.DND_ON)
        when (s.ringer) {
            Ringer.SILENT -> add(SoundCause.SILENT)
            Ringer.VIBRATE -> add(SoundCause.VIBRATE)
            Ringer.NORMAL -> Unit
        }
        // In silent or vibrate mode Android reports the ring stream as 0 itself;
        // that is the ringer's doing, so volume counts only in normal mode.
        if (s.ringer == Ringer.NORMAL && s.ringVolume <= 0) add(SoundCause.RING_VOLUME_ZERO)
    }

    fun decide(s: SoundState): SoundPlan {
        val causes = causes(s)
        val changes = buildList {
            if (SoundCause.DND_ON in causes) add(SoundChange.SetFilter(Filter.ALL))
            if (s.ringer != Ringer.NORMAL) add(SoundChange.SetRinger(Ringer.NORMAL))
            if (causes.isNotEmpty() && (s.ringer != Ringer.NORMAL || s.ringVolume <= 0) && s.maxVolume > 0)
                add(SoundChange.RaiseRingVolume(target(s.maxVolume)))
        }
        // Leaving DND, and leaving silent mode on many builds, throws SecurityException without access.
        val needsPolicy = SoundCause.DND_ON in causes || SoundCause.SILENT in causes
        val blocked = if (needsPolicy && !s.policyAccess) Permission.NOTIFICATION_POLICY else null
        val lines = readout(s) + if (causes.isEmpty()) listOf("Fault: none") else listOf(
            "Fault: " + causes.joinToString(),
            "Plan: " + changes.joinToString { it.readout } + if (blocked != null) " (blocked: needs ${blocked.readout})" else "",
        )
        return SoundPlan(causes.isNotEmpty(), causes, changes, blocked, lines, say(causes.firstOrNull()))
    }

    fun say(first: SoundCause?): Tri = when (first) {
        SoundCause.DND_ON -> Tri("Do Not Disturb is on, so calls are not ringing. Shall I turn it off?",
            "डू नॉट डिस्टर्ब चालू है, इसलिए घंटी नहीं बज रही। क्या मैं इसे बंद कर दूँ?",
            "డూ నాట్ డిస్టర్బ్ ఆన్‌లో ఉంది, అందుకే కాల్ మోగట్లేదు. ఆఫ్ చేయమంటారా?")
        SoundCause.SILENT -> Tri("The phone is on silent. Shall I turn the ringer on?",
            "फ़ोन साइलेंट पर है। क्या मैं घंटी चालू कर दूँ?",
            "ఫోన్ సైలెంట్‌లో ఉంది. రింగ్ ఆన్ చేయమంటారా?")
        SoundCause.VIBRATE -> Tri("The phone is on vibrate only. Shall I turn the ringer on?",
            "फ़ोन सिर्फ़ वाइब्रेट पर है। क्या मैं घंटी चालू कर दूँ?",        // needs native check
            "ఫోన్ వైబ్రేట్‌లో మాత్రమే ఉంది. రింగ్ ఆన్ చేయమంటారా?")           // needs native check
        SoundCause.RING_VOLUME_ZERO -> Tri("The ring volume is at zero. Shall I turn it up?",
            "घंटी की आवाज़ शून्य पर है। क्या मैं बढ़ा दूँ?",
            "రింగ్ వాల్యూమ్ సున్నాలో ఉంది. పెంచమంటారా?")
        null -> Tri("Sound for calls looks fine. Do Not Disturb is off and the ringer is on.",
            "कॉल की आवाज़ ठीक है। डू नॉट डिस्टर्ब बंद है और घंटी चालू है।",
            "కాల్ సౌండ్ బాగానే ఉంది. డూ నాట్ డిస్టర్బ్ ఆఫ్‌లో ఉంది, రింగ్ ఆన్‌లో ఉంది.")
    }

    val DONE = Tri("Done. Calls will ring now.", "हो गया। अब कॉल की घंटी बजेगी।", "అయిపోయింది. ఇప్పుడు కాల్ మోగుతుంది.")

    /** Re-read after the fix: PASS only when no cause is left. */
    fun verify(after: SoundState): Verdict {
        val left = causes(after)
        val r = if (left.isEmpty()) Result.PASS else Result.FAIL
        val detail = "DND ${after.filter.readout}, ringer ${after.ringer.readout}, ring ${after.ringVolume}/${after.maxVolume}" +
            if (left.isEmpty()) "" else "; still: " + left.joinToString()
        return Verdict(r, listOf(Common.verifyLine(r, detail)), if (r == Result.PASS) DONE else Common.NOT_FULLY)
    }

    /**
     * Puts back what the fix changed, from the state remembered before it.
     * Order: volume, then ringer, then Do Not Disturb, so a later step is not
     * undone by an earlier one (a volume of 0 can flip the ringer to vibrate).
     * The volume is restored only when the ringer was normal before; in silent
     * or vibrate mode the stream reads 0 and the ringer mode mutes it anyway.
     */
    fun undo(before: SoundState, now: SoundState): List<SoundChange> = buildList {
        if (before.ringer == Ringer.NORMAL && now.ringVolume != before.ringVolume)
            add(SoundChange.SetRingVolume(before.ringVolume))
        if (now.ringer != before.ringer) add(SoundChange.SetRinger(before.ringer))
        if (now.filter != before.filter && before.filter != Filter.UNKNOWN) add(SoundChange.SetFilter(before.filter))
    }
}
