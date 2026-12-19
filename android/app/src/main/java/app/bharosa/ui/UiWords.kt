package app.bharosa.ui

import app.bharosa.Say

/**
 * The home screen's own words, in the three languages of version one.
 * The screen shows the chosen language large and English under it, smaller,
 * so a helper or a judge can follow (MainActivity.twoLine).
 * Hindi and Telugu lines need a native speaker's check.
 */
object UiWords {
    val SUBTITLE = Say("Your phone helper", "आपके फ़ोन का साथी")                 // needs native check
    val PROMPT = Say(
        "Tap Speak and tell me what's wrong with the phone.",
        "बोलिए दबाइए और बताइए फ़ोन में क्या दिक्कत है।",                                                // needs native check
    )
    val SPEAK = Say("Speak", "बोलिए")
    val YES = Say("Yes", "हाँ")
    val NO = Say("No", "नहीं")
    val TYPE_HINT = Say("Or type what's wrong", "या लिखिए क्या दिक्कत है")    // needs native check
    val GO = Say("Go", "भेजें")                                                                // needs native check
    val TAP_PROBLEM = Say("Or tap your problem", "या अपनी दिक्कत दबाइए")      // needs native check
    val UNDO = Say("Undo", "वापस")                                                           // needs native check
    val PERMISSIONS = Say("Permissions", "अनुमतियाँ")                                       // needs native check
    val LANGUAGES = Say("Languages", "भाषाएँ")                                                 // needs native check
    val BACK = Say("Back", "वापस जाएँ")                                               // needs native check
    val DETAILS = Say("Details", "जानकारी")                                                  // needs native check

    // The "Gemma model" screen (menu): get the model file in the browser, then pick it.
    val MODEL = Say("Gemma model", "जेम्मा मॉडल")                                         // needs native check
    val MODEL_STEPS = Say(
        "Bharosa can understand you better with the Gemma model on this phone. 1. Tap Get the model: the browser opens the model's page. Download the .litertlm file there (it is large; use Wi-Fi). 2. Come back and tap Pick the downloaded file. Bharosa never uses the internet itself.",
        "इस फ़ोन पर जेम्मा मॉडल हो तो भरोसा आपकी बात बेहतर समझता है। 1. मॉडल लाइए दबाइए: ब्राउज़र में मॉडल का पेज खुलेगा। वहाँ .litertlm फ़ाइल डाउनलोड कीजिए (फ़ाइल बड़ी है, वाई-फ़ाई पर कीजिए)। 2. वापस आकर डाउनलोड की हुई फ़ाइल चुनिए दबाइए। भरोसा खुद इंटरनेट इस्तेमाल नहीं करता।",   // needs native check
    )
    val MODEL_GET = Say("Get the model in the browser", "ब्राउज़र में मॉडल लाइए")            // needs native check
    val MODEL_PICK = Say("Pick the downloaded file", "डाउनलोड की हुई फ़ाइल चुनिए")          // needs native check
    val MODEL_NO_ENGINE = Say(
        "This copy of Bharosa has no model engine. It understands you with keywords.",
        "भरोसा की इस कॉपी में मॉडल इंजन नहीं है। यह शब्दों से आपकी बात समझता है।",                        // needs native check
    )
    val MODEL_NO_FILE = Say(
        "No model file yet. Bharosa understands you with keywords until you add it.",
        "अभी मॉडल फ़ाइल नहीं है। जब तक आप इसे नहीं जोड़ते, भरोसा शब्दों से समझता है।",                     // needs native check
    )
    val MODEL_PICKED = Say("Model file picked. It starts in a moment.", "मॉडल फ़ाइल चुन ली गई। थोड़ी देर में शुरू होगा।")   // needs native check
    val MODEL_LOADING = Say("Starting the model. This can take a minute.", "मॉडल शुरू हो रहा है। एक मिनट लग सकता है।")   // needs native check
    val MODEL_READY = Say("Gemma is ready on this phone.", "जेम्मा इस फ़ोन पर तैयार है।")   // needs native check
    val MODEL_FAILED = Say(
        "The model did not start. Bharosa still works with keywords. Try picking the file again.",
        "मॉडल शुरू नहीं हुआ। भरोसा शब्दों से अब भी काम करता है। फ़ाइल फिर से चुनकर देखिए।",                 // needs native check
    )
    val MODEL_WRONG_KIND = Say(
        "That is not the model file. Pick the file whose name ends in .litertlm.",
        "यह मॉडल फ़ाइल नहीं है। वह फ़ाइल चुनिए जिसका नाम .litertlm पर खत्म होता है।",                     // needs native check
    )
    val MODEL_TOO_SMALL = Say(
        "That file is too small to be the model. The download may not have finished.",
        "यह फ़ाइल मॉडल होने के लिए बहुत छोटी है। शायद डाउनलोड पूरा नहीं हुआ।",                              // needs native check
    )
    val MODEL_NO_BROWSER = Say("No browser was found on this phone.", "इस फ़ोन पर कोई ब्राउज़र नहीं मिला।")   // needs native check
}
