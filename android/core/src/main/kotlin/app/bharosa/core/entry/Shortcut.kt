package app.bharosa.core.entry

import app.bharosa.core.flow.Words

/**
 * The ways into Bharosa (side key, home-screen widget, Quick Settings tile,
 * floating mic, headset button) all end in the same place: Bharosa open and
 * listening, or Bharosa handed a sentence as if it was said. Pure rules here;
 * the Android side is app/Entry.kt and the app/entry, app/assist packages.
 *
 * A widget shortcut is only a sentence: Bharosa hears it the way it hears a
 * spoken one, so the usual "Shall I…?" and the yes still come before any
 * change. The scam shortcut changes nothing at all.
 */
enum class Shortcut(val id: String, val label: Words, val sentence: Words) {
    CALLS(
        "calls",
        Words("Calls not ringing", "कॉल की घंटी नहीं", "కాల్ మోగట్లేదు"),                    // needs native check
        Words("my phone is not ringing when calls come", "फ़ोन की घंटी नहीं बज रही", "ఫోన్ మోగట్లేదు"),  // needs native check
    ),
    TORCH(
        "torch",
        Words("Torch", "टॉर्च", "టార్చ్"),                                                   // needs native check
        Words("turn on the torch", "टॉर्च जलाओ", "టార్చ్ వేయి"),                              // needs native check
    ),
    SCAM(
        "scam",
        Words("Is this a scam?", "क्या यह धोखा है?", "ఇది మోసమా?"),                           // needs native check
        Words("is this a scam?", "क्या यह धोखा है?", "ఇది మోసమా?"),                           // needs native check
    );

    companion object {
        /** The shortcut an intent names, or null for anything else (intents can come from other apps). */
        fun from(id: String?): Shortcut? = entries.firstOrNull { it.id == id }
    }
}

/** What the assistant sheet and the widget say, in the three languages. */
object EntryWords {
    val LISTENING = Words("Listening… say what's wrong", "सुन रहा हूँ… बताइए क्या दिक्कत है", "వింటున్నాను… ఏమైందో చెప్పండి")  // needs native check
    val TAP_TO_SPEAK = Words("Tap the mic and speak", "माइक दबाकर बोलिए", "మైక్ నొక్కి మాట్లాడండి")                      // needs native check
    val NOT_HEARD = Words("I didn't hear that. Tap the mic to try again.", "मैं सुन नहीं पाया। माइक दबाकर फिर बोलिए।", "నాకు వినబడలేదు. మైక్ నొక్కి మళ్ళీ చెప్పండి.")  // needs native check
    val NO_MIC = Words("Open Bharosa once and allow the microphone.", "भरोसा एक बार खोलकर माइक की अनुमति दीजिए।", "భరోసా ఒకసారి తెరిచి మైక్‌కు అనుమతి ఇవ్వండి.")  // needs native check
    val NO_RECOGNIZER = Words("This phone can't listen here. Opening Bharosa.", "यह फ़ोन यहाँ सुन नहीं सकता। भरोसा खोल रहा हूँ।", "ఈ ఫోన్ ఇక్కడ వినలేదు. భరోసా తెరుస్తున్నాను.")  // needs native check
    val OPEN = Words("Open Bharosa", "भरोसा खोलिए", "భరోసా తెరవండి")                                                    // needs native check
    val ASK = Words("Ask Bharosa", "भरोसा से पूछिए", "భరోసాను అడగండి")                                                  // needs native check
    val LOCKED = Words("Unlock your phone first, then hold the side key again.", "पहले फ़ोन खोलिए, फिर साइड बटन दबाकर रखिए।", "ముందు ఫోన్ అన్‌లాక్ చేసి, మళ్ళీ సైడ్ బటన్ నొక్కి పట్టండి.")  // needs native check
    val CLOSE = Words("Close", "बंद करें", "మూసివేయి")                                                                // needs native check
}
