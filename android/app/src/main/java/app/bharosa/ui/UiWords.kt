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

    // The "Gemma model" screen (menu): get the model file in the browser, then pick it.
    val MODEL = Say("Gemma model", "जेम्मा मॉडल", "జెమ్మా మోడల్")                                         // needs native check
    val MODEL_STEPS = Say(
        "Bharosa can understand you better with the Gemma model on this phone. 1. Tap Get the model: the browser opens the model's page. Download the .litertlm file there (it is large; use Wi-Fi). 2. Come back and tap Pick the downloaded file. Bharosa never uses the internet itself.",
        "इस फ़ोन पर जेम्मा मॉडल हो तो भरोसा आपकी बात बेहतर समझता है। 1. मॉडल लाइए दबाइए: ब्राउज़र में मॉडल का पेज खुलेगा। वहाँ .litertlm फ़ाइल डाउनलोड कीजिए (फ़ाइल बड़ी है, वाई-फ़ाई पर कीजिए)। 2. वापस आकर डाउनलोड की हुई फ़ाइल चुनिए दबाइए। भरोसा खुद इंटरनेट इस्तेमाल नहीं करता।",   // needs native check
        "ఈ ఫోన్‌లో జెమ్మా మోడల్ ఉంటే భరోసా మీ మాటను బాగా అర్థం చేసుకుంటుంది. 1. మోడల్ తెచ్చుకోండి నొక్కండి: బ్రౌజర్‌లో మోడల్ పేజీ తెరుచుకుంటుంది. అక్కడ .litertlm ఫైల్ డౌన్‌లోడ్ చేయండి (ఫైల్ పెద్దది, వై-ఫై వాడండి). 2. తిరిగి వచ్చి డౌన్‌లోడ్ చేసిన ఫైల్ ఎంచుకోండి నొక్కండి. భరోసా తనంతట తాను ఇంటర్నెట్ వాడదు.",   // needs native check
    )
    val MODEL_GET = Say("Get the model in the browser", "ब्राउज़र में मॉडल लाइए", "బ్రౌజర్‌లో మోడల్ తెచ్చుకోండి")            // needs native check
    val MODEL_PICK = Say("Pick the downloaded file", "डाउनलोड की हुई फ़ाइल चुनिए", "డౌన్‌లోడ్ చేసిన ఫైల్ ఎంచుకోండి")          // needs native check
    val MODEL_NO_ENGINE = Say(
        "This copy of Bharosa has no model engine. It understands you with keywords.",
        "भरोसा की इस कॉपी में मॉडल इंजन नहीं है। यह शब्दों से आपकी बात समझता है।",                        // needs native check
        "ఈ భరోసా కాపీలో మోడల్ ఇంజిన్ లేదు. ఇది మాటల ద్వారా మీ మాట అర్థం చేసుకుంటుంది.",                     // needs native check
    )
    val MODEL_NO_FILE = Say(
        "No model file yet. Bharosa understands you with keywords until you add it.",
        "अभी मॉडल फ़ाइल नहीं है। जब तक आप इसे नहीं जोड़ते, भरोसा शब्दों से समझता है।",                     // needs native check
        "ఇంకా మోడల్ ఫైల్ లేదు. మీరు దీన్ని చేర్చే వరకు భరోసా మాటల ద్వారా అర్థం చేసుకుంటుంది.",               // needs native check
    )
    val MODEL_PICKED = Say("Model file picked. It starts in a moment.", "मॉडल फ़ाइल चुन ली गई। थोड़ी देर में शुरू होगा।", "మోడల్ ఫైల్ ఎంచుకున్నారు. కాసేపట్లో మొదలవుతుంది.")   // needs native check
    val MODEL_LOADING = Say("Starting the model. This can take a minute.", "मॉडल शुरू हो रहा है। एक मिनट लग सकता है।", "మోడల్ మొదలవుతోంది. ఒక నిమిషం పట్టవచ్చు.")   // needs native check
    val MODEL_READY = Say("Gemma is ready on this phone.", "जेम्मा इस फ़ोन पर तैयार है।", "జెమ్మా ఈ ఫోన్‌లో సిద్ధంగా ఉంది.")   // needs native check
    val MODEL_FAILED = Say(
        "The model did not start. Bharosa still works with keywords. Try picking the file again.",
        "मॉडल शुरू नहीं हुआ। भरोसा शब्दों से अब भी काम करता है। फ़ाइल फिर से चुनकर देखिए।",                 // needs native check
        "మోడల్ మొదలవలేదు. భరోసా మాటలతో ఇంకా పనిచేస్తుంది. ఫైల్‌ను మళ్ళీ ఎంచుకుని చూడండి.",                   // needs native check
    )
    val MODEL_WRONG_KIND = Say(
        "That is not the model file. Pick the file whose name ends in .litertlm.",
        "यह मॉडल फ़ाइल नहीं है। वह फ़ाइल चुनिए जिसका नाम .litertlm पर खत्म होता है।",                     // needs native check
        "ఇది మోడల్ ఫైల్ కాదు. పేరు .litertlm తో ముగిసే ఫైల్‌ను ఎంచుకోండి.",                                  // needs native check
    )
    val MODEL_TOO_SMALL = Say(
        "That file is too small to be the model. The download may not have finished.",
        "यह फ़ाइल मॉडल होने के लिए बहुत छोटी है। शायद डाउनलोड पूरा नहीं हुआ।",                              // needs native check
        "ఈ ఫైల్ మోడల్ అయ్యేంత పెద్దది కాదు. డౌన్‌లోడ్ పూర్తి కాకపోయి ఉండవచ్చు.",                            // needs native check
    )
    val MODEL_NO_BROWSER = Say("No browser was found on this phone.", "इस फ़ोन पर कोई ब्राउज़र नहीं मिला।", "ఈ ఫోన్‌లో బ్రౌజర్ కనిపించలేదు.")   // needs native check
}
