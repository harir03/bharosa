package app.bharosa.ui

import app.bharosa.Say

/**
 * The home screen's own words, in the three languages of version one.
 * The screen shows the chosen language large and English under it, smaller,
 * so a helper or a judge can follow (MainActivity.twoLine).
 * Hindi and Telugu lines need a native speaker's check.
 */
object UiWords {
    val SUBTITLE = Say("Your phone helper", "आपके फ़ोन का साथी", "మీ ఫోన్ సహాయకుడు")                 // needs native check
    val PROMPT = Say(
        "Tap Speak and tell me what's wrong with the phone.",
        "बोलिए दबाइए और बताइए फ़ोन में क्या दिक्कत है।",                                                // needs native check
        "మాట్లాడండి నొక్కి, ఫోన్‌లో ఏం సమస్యో చెప్పండి.",                                               // needs native check
    )
    val SPEAK = Say("Speak", "बोलिए", "మాట్లాడండి")
    val YES = Say("Yes", "हाँ", "అవును")
    val NO = Say("No", "नहीं", "వద్దు")
    val TYPE_HINT = Say("Or type what's wrong", "या लिखिए क्या दिक्कत है", "లేదా సమస్య టైప్ చేయండి")    // needs native check
    val GO = Say("Go", "भेजें", "పంపు")                                                                // needs native check
    val TAP_PROBLEM = Say("Or tap your problem", "या अपनी दिक्कत दबाइए", "లేదా మీ సమస్య నొక్కండి")      // needs native check
    val UNDO = Say("Undo", "वापस", "వెనక్కి")                                                           // needs native check
    val PERMISSIONS = Say("Permissions", "अनुमतियाँ", "అనుమతులు")                                       // needs native check
    val LANGUAGES = Say("Languages", "भाषाएँ", "భాషలు")                                                 // needs native check
    val BACK = Say("Back", "वापस जाएँ", "వెనక్కి వెళ్ళు")                                               // needs native check
    val DETAILS = Say("Details", "जानकारी", "వివరాలు")                                                  // needs native check
}
