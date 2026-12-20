package app.bharosa.core.ui

import app.bharosa.core.flow.Words

/** Where a request is, as the new screens show it. */
enum class Phase { IDLE, LISTENING, THINKING, ASKING, WORKING, DONE }

/** How a status chip or verdict is coloured: green, amber, red, or plain white ink. */
enum class Tone { PLAIN, GOOD, WARN, BAD }

/**
 * The chip beside "Bharosa" at the top of the home screen. Its text is a short
 * English mono label (like the website's labels); [say] is what TalkBack reads,
 * in the person's language.
 */
data class Chip(val text: String, val tone: Tone, val say: Words)

object HomeStatus {
    private val READY = Words("Ready", "तैयार", "సిద్ధం")
    private val LISTEN = Words("Listening", "सुन रहा हूँ", "వింటున్నాను")                             // needs native check
    private val THINK = Words("Thinking", "सोच रहा हूँ", "ఆలోచిస్తున్నాను")                            // needs native check
    private val WAIT = Words("Waiting for your yes", "आपकी हाँ का इंतज़ार", "మీ అవును కోసం ఎదురుచూస్తున్నాను")  // needs native check
    private val WORK = Words("Working", "कर रहा हूँ", "చేస్తున్నాను")                                // needs native check
    private val CLOUD = Words("Cloud AI on, uses the internet", "क्लाउड AI चालू, इंटरनेट इस्तेमाल होता है", "క్లౌడ్ AI ఆన్, ఇంటర్నెట్ వాడుతుంది")  // needs native check

    /** "TE" for te-IN: the listening chip names the language it listens in. */
    fun short(langTag: String): String = langTag.take(2).uppercase()

    /**
     * Busy phases win; when idle, a turned-on cloud AI is always shown (amber),
     * because it is the only thing that sends words over the internet.
     */
    fun chip(phase: Phase, cloud: Boolean, langTag: String): Chip = when (phase) {
        Phase.LISTENING -> Chip("LISTENING · ${short(langTag)}", Tone.PLAIN, LISTEN)
        Phase.THINKING -> Chip(if (cloud) "THINKING · CLOUD AI" else "THINKING", if (cloud) Tone.WARN else Tone.PLAIN, if (cloud) CLOUD else THINK)
        Phase.ASKING -> Chip("WAITING FOR YES", Tone.WARN, WAIT)
        Phase.WORKING -> Chip("WORKING", Tone.PLAIN, WORK)
        Phase.IDLE, Phase.DONE -> if (cloud) Chip("CLOUD AI · USES INTERNET", Tone.WARN, CLOUD) else Chip("READY", Tone.GOOD, READY)
    }
}
