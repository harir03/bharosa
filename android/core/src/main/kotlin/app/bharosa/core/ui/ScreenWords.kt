package app.bharosa.core.ui

import app.bharosa.core.flow.Words

/**
 * Every word on the new screens (app/src/compose, package app.bharosa.ui2), in
 * English, Hindi and Telugu. Kept in core so a JVM test checks that no line is
 * missing a language. Words(en, hi, te). Every Hindi and Telugu line: needs native check.
 */
object ScreenWords {
    // Home
    val GREETING = Words("Namaste", "नमस्ते", "నమస్తే")
    val WHATS_WRONG = Words("What's wrong with your phone?", "आपके फ़ोन में क्या दिक्कत है?", "మీ ఫోన్‌లో ఏం సమస్య?")       // needs native check
    val PRESS_MIC = Words(
        "Press the mic and say it in your language.",
        "माइक दबाइए और अपनी भाषा में बोलिए।",                                         // needs native check
        "మైక్ నొక్కి మీ భాషలో చెప్పండి.")                                              // needs native check
    val OFTEN_ASKED = Words("Often asked", "अक्सर पूछा गया", "తరచుగా అడిగేవి")                 // needs native check
    val OFTEN_CALLS = Words("Calls are not ringing", "कॉल की घंटी नहीं बज रही", "కాల్ మోగట్లేదు")
    val OFTEN_SCAM = Words("Is this message a scam?", "क्या यह मैसेज धोखा है?", "ఈ మెసేజ్ మోసమా?")                  // needs native check
    // 20 Dec: recordings too (a voice note or video is picked or shared, then sent to a trusted person).
    val OFTEN_AI = Words("Is this real? A message, photo or recording", "क्या यह असली है? मैसेज, फ़ोटो या रिकॉर्डिंग",
        "ఇది నిజమేనా? మెసేజ్, ఫోటో లేదా రికార్డింగ్")                                                                  // needs native check
    val FIX_MY_PHONE = Words("Fix my phone", "मेरा फ़ोन ठीक करो", "నా ఫోన్ సరిచేయి")                            // needs native check
    val EVERYDAY = Words("Everyday", "रोज़ के काम", "రోజువారీ పనులు")                                    // needs native check
    val CHECK_MY_SCREEN = Words("Check my screen", "मेरी स्क्रीन जाँचो", "నా స్క్రీన్ చూడు")                    // needs native check
    val EXPLAIN_SCREEN = Words("What is on this screen?", "इस स्क्रीन पर क्या है?", "ఈ స్క్రీన్‌పై ఏముంది?")                // needs native check
    val CAMERA_EXPLAIN = Words("Point the camera: what do I do here?", "कैमरा दिखाइए: यहाँ क्या करूँ?", "కెమెరా చూపించండి: ఇక్కడ ఏం చేయాలి?")  // needs native check
    val TAP_TO_SPEAK = Words("Tap to speak", "बोलने के लिए दबाइए", "మాట్లాడటానికి నొక్కండి")                     // needs native check
    val TAP_TO_STOP = Words("Tap to stop", "रोकने के लिए दबाइए", "ఆపడానికి నొక్కండి")                         // needs native check
    val HOLD_TO_TALK = Words("Or hold while you talk", "या बोलते समय दबाए रखिए", "లేదా మాట్లాడేటప్పుడు నొక్కి ఉంచండి")  // needs native check
    val MIC = Words("Speak to Bharosa", "भरोसा से बोलिए", "భరోసాతో మాట్లాడండి")                            // needs native check
    val STOP = Words("Stop listening", "सुनना बंद करो", "వినడం ఆపు")                                     // needs native check
    val LANGUAGE = Words("Language", "भाषा", "భాష")

    // Bottom bar
    val HOME = Words("Home", "होम", "హోమ్")
    val ALL_TASKS = Words("All tasks", "सभी काम", "అన్ని పనులు")                                       // needs native check
    val WHAT_I_DID = Words("What I did", "मैंने क्या किया", "నేను చేసినవి")                                // needs native check
    val SETTINGS = Words("Settings", "सेटिंग", "సెట్టింగ్స్")

    // Listening
    val YOU_SAID = Words("You said", "आपने कहा", "మీరు చెప్పింది")                                     // needs native check
    val LISTENING = Words("Listening…", "सुन रहा हूँ…", "వింటున్నాను…")                                // needs native check
    val THINKING = Words("One moment…", "एक पल…", "ఒక్క క్షణం…")

    // Ask before acting
    val FOUND = Words("What I found", "मुझे क्या मिला", "నాకు దొరికింది")                                 // needs native check
    val WILL_CHANGE = Words("Will change", "बदलेगा", "మారుతుంది")                                       // needs native check
    val UNDO_NOTE = Words(
        "You can undo this for 30 minutes.",
        "आप इसे 30 मिनट तक वापस कर सकते हैं।",                                         // needs native check
        "దీన్ని 30 నిమిషాల వరకు వెనక్కి తీసుకోవచ్చు.")                                     // needs native check
    val NO_UNDO_NOTE = Words(
        "This one cannot be undone by me.",
        "इसे मैं वापस नहीं कर सकता।",                                                  // needs native check
        "దీన్ని నేను వెనక్కి తీసుకోలేను.")                                                   // needs native check
    val SAY_YES = Words(
        "You can also say yes or no.",
        "आप हाँ या नहीं बोल भी सकते हैं।",                                                // needs native check
        "అవును లేదా వద్దు అని చెప్పవచ్చు కూడా.")                                              // needs native check
    val YES_DO_IT = Words("Yes, do it", "हाँ, करो", "అవును, చెయ్యి")                                   // needs native check
    val NO_LEAVE_IT = Words("No, leave it", "नहीं, रहने दो", "వద్దు, వదిలేయ్")                            // needs native check

    // Done
    val UNDO = Words("Undo", "वापस करो", "వెనక్కి")                                                 // needs native check
    val DETAILS = Words("Details", "जानकारी", "వివరాలు")                                             // needs native check
    val ANYTHING_ELSE = Words("Ask something else", "कुछ और पूछिए", "ఇంకేదైనా అడగండి")                     // needs native check

    // What I did
    val NOTHING_YET = Words(
        "Nothing yet. What I change shows here.",
        "अभी कुछ नहीं। मैं जो बदलूँगा वह यहाँ दिखेगा।",                                     // needs native check
        "ఇంకా ఏమీ లేదు. నేను మార్చేది ఇక్కడ కనిపిస్తుంది.")                                    // needs native check
    val OPEN = Words("Open", "खोलो", "తెరువు")

    // Settings
    val CLOUD_AI = Words("Cloud AI (uses internet)", "क्लाउड AI (इंटरनेट)", "క్లౌడ్ AI (ఇంటర్నెట్)")             // needs native check
    val CLOUD_AI_WHY = Words(
        "Google Gemini over the internet when there is no model on the phone. The scam check never uses it.",
        "फ़ोन पर मॉडल न हो तो इंटरनेट से Google Gemini। धोखे की जाँच इसे कभी इस्तेमाल नहीं करती।",       // needs native check
        "ఫోన్‌లో మోడల్ లేకపోతే ఇంటర్నెట్ ద్వారా Google Gemini. మోసం తనిఖీ దాన్ని ఎప్పుడూ వాడదు.")         // needs native check
    val GEMMA_MODEL = Words("Gemma model on this phone", "इस फ़ोन पर जेम्मा मॉडल", "ఈ ఫోన్‌లో జెమ్మా మోడల్")        // needs native check
    val GET_MODEL = Words("Get the model", "मॉडल लाइए", "మోడల్ తెచ్చుకోండి")                             // needs native check
    val PICK_FILE = Words("Pick the file", "फ़ाइल चुनिए", "ఫైల్ ఎంచుకోండి")                               // needs native check
    val READ_ALOUD = Words("Read my messages aloud", "मेरे मैसेज पढ़कर सुनाओ", "నా మెసేజులు చదివి వినిపించు")      // needs native check
    val TRUSTED_PEOPLE = Words("Trusted people", "भरोसेमंद लोग", "నమ్మకమైన వాళ్ళు")                        // needs native check
    val WAYS_TO_OPEN = Words("Ways to open Bharosa", "भरोसा खोलने के तरीके", "భరోసా తెరిచే మార్గాలు")          // needs native check
    val WAY_SIDE_KEY = Words("Side key: make Bharosa the assistant", "साइड बटन: भरोसा को असिस्टेंट बनाइए", "సైడ్ బటన్: భరోసాను అసిస్టెంట్ చేయండి")  // needs native check
    val WAY_TILE = Words("Quick Settings tile: Ask Bharosa", "क्विक सेटिंग टाइल: भरोसा से पूछो", "క్విక్ సెట్టింగ్స్ టైల్: భరోసాను అడుగు")     // needs native check
    val WAY_BUBBLE = Words("Floating mic over other apps", "दूसरे ऐप पर तैरता माइक", "ఇతర యాప్‌లపై తేలే మైక్")          // needs native check
    val PERMISSIONS = Words("Permissions: run setup again", "अनुमतियाँ: सेटअप फिर से", "అనుమతులు: సెటప్ మళ్ళీ")        // needs native check
    val SHOW_DETAILS = Words("Show details after each task", "हर काम के बाद जानकारी दिखाओ", "ప్రతి పని తర్వాత వివరాలు చూపించు")  // needs native check
    val SET_UP = Words("Set up", "सेट करो", "సెట్ చేయి")                                                // needs native check

    // Setup
    val SETUP = Words("Setup", "सेटअप", "సెటప్")
    val CHOOSE_LANGUAGE = Words("Which language do you speak?", "आप कौन सी भाषा बोलते हैं?", "మీరు ఏ భాష మాట్లాడతారు?")   // needs native check
    val ALLOW_TITLE = Words("Let Bharosa help", "भरोसा को मदद करने दीजिए", "భరోసాను సహాయం చేయనివ్వండి")           // needs native check
    val ALLOW_WHY = Words(
        "Each switch opens the right page. A pointer shows what to tap.",
        "हर बटन सही पेज खोलता है। एक तीर दिखाता है कि क्या दबाना है।",                        // needs native check
        "ప్రతి బటన్ సరైన పేజీ తెరుస్తుంది. ఏది నొక్కాలో ఒక గుర్తు చూపిస్తుంది.")                   // needs native check
    val SHOW_ME = Words("Show me", "दिखाओ", "చూపించు")
    val ALLOWED = Words("Allowed", "मिल गई", "ఇచ్చారు")                                              // needs native check
    val OPTIONAL = Words("Optional", "ज़रूरी नहीं", "తప్పనిసరి కాదు")                                     // needs native check
    val DOWNLOADS_TITLE = Words("Getting everything ready", "सब कुछ तैयार कर रहा हूँ", "అన్నీ సిద్ధం చేస్తున్నాను")    // needs native check
    val DOWNLOADS_WHY = Words(
        "Downloads once, so Bharosa works without waiting later.",
        "एक बार डाउनलोड होता है, ताकि बाद में भरोसा बिना रुके चले।",                            // needs native check
        "ఒక్కసారే డౌన్‌లోడ్ అవుతుంది, తర్వాత భరోసా ఆగకుండా పని చేస్తుంది.")                        // needs native check
    val DOWNLOAD = Words("Download", "डाउनलोड", "డౌన్‌లోడ్")
    val DONE_LABEL = Words("Done", "हो गया", "అయిపోయింది")
    val TRUSTED_WHY = Words(
        "Who should Bharosa ask when you're not sure something is real?",
        "जब आपको किसी चीज़ पर शक हो, तो भरोसा किससे पूछे?",                                   // needs native check
        "ఏదైనా నిజమో కాదో తెలియనప్పుడు భరోసా ఎవరిని అడగాలి?")                                   // needs native check
    val ADD_FROM_CONTACTS = Words("Add from contacts", "कॉन्टैक्ट से जोड़ो", "కాంటాక్ట్స్ నుండి చేర్చు")          // needs native check
    val THEY_WILL_GET = Words("They will get", "उन्हें यह मिलेगा", "వాళ్ళకు ఇది వస్తుంది")                      // needs native check
    val FIRST = Words("First", "पहले", "మొదట")
    val MOVE_UP = Words("Move up", "ऊपर करो", "పైకి జరుపు")                                           // needs native check
    val MOVE_DOWN = Words("Move down", "नीचे करो", "కిందికి జరుపు")                                     // needs native check
    val REMOVE = Words("Remove", "हटाओ", "తీసేయ్")                                                  // needs native check
    val READY_TITLE = Words("All set", "सब तैयार है", "అంతా సిద్ధం")                                    // needs native check
    val READY_WHY = Words(
        "Press the mic and tell me what's wrong. I always ask before I change anything.",
        "माइक दबाइए और बताइए क्या दिक्कत है। कुछ भी बदलने से पहले मैं हमेशा पूछता हूँ।",           // needs native check
        "మైక్ నొక్కి సమస్య చెప్పండి. ఏదైనా మార్చే ముందు నేను ఎప్పుడూ అడుగుతాను.")                 // needs native check
    val NEXT = Words("Next", "आगे", "తర్వాత")
    val BACK = Words("Back", "पीछे", "వెనక్కి")
    val SKIP = Words("Skip", "छोड़ो", "వదిలేయ్")
    val START = Words("Start", "शुरू करो", "మొదలుపెట్టు")
    val CONTINUE_WHEN_DONE = Words("Continue when done", "पूरा होने पर आगे", "అయ్యాక కొనసాగించు")             // needs native check
    val STEP_OF = Words("Step %1\$d of %2\$d", "चरण %1\$d / %2\$d", "అడుగు %1\$d / %2\$d")                       // needs native check

    // Result sheet
    val SCAM_CHECK = Words("Scam check", "धोखे की जाँच", "మోసం తనిఖీ")                                   // needs native check
    val PHOTO_CHECK = Words("Is this photo real?", "क्या यह फ़ोटो असली है?", "ఈ ఫోటో నిజమేనా?")                // needs native check
    val MESSAGE_ON_SCREEN = Words("Message on your screen", "आपकी स्क्रीन पर मैसेज", "మీ స్క్రీన్ మీద మెసేజ్")      // needs native check
    val LOOKS_LIKE_SCAM = Words("Looks like a scam", "धोखा लगता है", "మోసంలా ఉంది")                         // needs native check
    val BE_CAREFUL = Words("Be careful", "सावधान रहिए", "జాగ్రత్తగా ఉండండి")                                // needs native check
    val NO_SIGNS = Words("No scam signs found", "धोखे के निशान नहीं मिले", "మోసం గుర్తులు కనిపించలేదు")          // needs native check
    val PROBABLY_AI = Words("Probably made by AI", "शायद AI से बना", "బహుశా AI తో చేసింది")                     // needs native check
    val EDITED_AI = Words("Changed with AI", "AI से बदला गया", "AI తో మార్చారు")                               // needs native check
    val NO_AI_LABEL = Words("No AI label found", "AI का निशान नहीं मिला", "AI గుర్తు కనిపించలేదు")               // needs native check
    val CANT_CHECK = Words("I can't check this", "मैं इसे नहीं जाँच सकता", "దీన్ని నేను చూడలేను")                  // needs native check
    val NOT_SURE_ASK = Words(
        "Don't click or reply. Not sure? Ask someone you trust.",
        "क्लिक या जवाब मत दीजिए। शक हो तो किसी भरोसेमंद से पूछिए।",                              // needs native check
        "క్లిక్ చేయకండి, జవాబు ఇవ్వకండి. అనుమానం ఉంటే నమ్మకమైన వారిని అడగండి.")                     // needs native check
    /** Under a photo or recording verdict: nothing there to click or reply to, only the doubt. */
    val NOT_SURE_ONLY = Words(
        "Not sure? Ask someone you trust.",
        "शक हो तो किसी भरोसेमंद से पूछिए।",                                                     // needs native check
        "అనుమానం ఉంటే నమ్మకమైన వారిని అడగండి.")                                                // needs native check
    val STILL_ASK = Words(
        "I can be wrong. If you have any doubt, ask someone you trust.",
        "मुझसे गलती हो सकती है। ज़रा भी शक हो तो किसी भरोसेमंद से पूछिए।",                        // needs native check
        "నేను తప్పు కావచ్చు. ఏ మాత్రం అనుమానం ఉన్నా నమ్మకమైన వారిని అడగండి.")                       // needs native check
    val ASK_SOMEONE_ELSE = Words("Ask someone else", "किसी और से पूछो", "ఇంకెవరినైనా అడుగు")                   // needs native check
    val ASK_SOMEONE = Words("Ask someone you trust", "किसी भरोसेमंद से पूछो", "నమ్మకమైన వారిని అడుగు")           // needs native check
    val READ_TO_ME = Words("Read it to me", "पढ़कर सुनाओ", "చదివి వినిపించు")                                // needs native check
    val CLOSE = Words("Close", "बंद करो", "మూసేయ్")
    val SEND_NOTE = Words(
        "I'll open the chat with the message ready. You press Send.",
        "मैं मैसेज तैयार करके चैट खोलूँगा। भेजें आप दबाइए।",                                    // needs native check
        "మెసేజ్ సిద్ధం చేసి చాట్ తెరుస్తాను. పంపు మీరే నొక్కండి.")                                 // needs native check

    // Said while Bharosa works in other apps, or when it can't (same as the old screen's lines; Settings instead of the menu).
    val DRIVING = Words(
        "I'm doing it on the screen now. Watch the bar at the top: press Do it for each step, or Stop.",
        "मैं अभी स्क्रीन पर कर रहा हूँ। ऊपर की पट्टी देखिए: हर कदम के लिए 'करो' दबाइए, या रोकें।",          // needs native check
        "ఇప్పుడు స్క్రీన్‌పై చేస్తున్నాను. పైన ఉన్న పట్టీ చూడండి: ప్రతి అడుగుకు 'చెయ్యి' నొక్కండి, లేదా ఆపు.")  // needs native check
    val NEED_ACCESS = Words(
        "To do things inside apps, turn on Bharosa in Settings, Accessibility. Open Settings here, then Permissions.",
        "ऐप के अंदर काम करने के लिए सेटिंग, सुलभता में भरोसा चालू कीजिए। यहाँ सेटिंग, फिर अनुमतियाँ खोलिए।",          // needs native check
        "యాప్‌లలో పనులు చేయడానికి సెట్టింగ్స్, యాక్సెసిబిలిటీలో భరోసాను ఆన్ చేయండి. ఇక్కడ సెట్టింగ్స్, తర్వాత అనుమతులు తెరవండి.")  // needs native check
    val PICK_PHOTO = Words(
        "Pick the photo you want me to check.",
        "जिस फ़ोटो को जाँचना है उसे चुनिए।",                                                   // needs native check
        "చూడాల్సిన ఫోటోను ఎంచుకోండి.")                                                         // needs native check
    val PICK_PHOTO_OR_RECORDING = Words(
        "Pick the photo, voice note or video you want me to check.",
        "जिस फ़ोटो, वॉइस नोट या वीडियो को जाँचना है उसे चुनिए।",                                 // needs native check
        "చూడాల్సిన ఫోటో, వాయిస్ నోట్ లేదా వీడియోను ఎంచుకోండి.")                                   // needs native check
    val TILE_HELP = Words(
        "Swipe down from the top twice, press the pencil, and drag Ask Bharosa into your tiles.",
        "ऊपर से दो बार नीचे खींचिए, पेंसिल दबाइए, और 'भरोसा से पूछो' को अपनी टाइलों में खींचिए।",          // needs native check
        "పై నుండి రెండుసార్లు కిందికి లాగండి, పెన్సిల్ నొక్కండి, 'భరోసాను అడుగు'ను మీ టైల్స్‌లోకి లాగండి.")    // needs native check

    /** "Ask Ravi (son)", or "Ask Ravi" when no relation is saved. */
    val ASK_NAMED = Words("Ask %s", "%s से पूछो", "%sని అడుగు")                                         // needs native check

    // Wiring of the full parts (20 Dec). Hindi and Telugu: needs native check.
    val WAY_WIDGET = Words("Home-screen button: Ask Bharosa", "होम स्क्रीन बटन: भरोसा से पूछो", "హోమ్ స్క్రీన్ బటన్: భరోసాను అడుగు")   // needs native check
    val WIDGET_HELP = Words(
        "Touch and hold an empty part of your home screen, tap Widgets, find Bharosa, and drag it onto the screen.",
        "होम स्क्रीन की ख़ाली जगह को दबाकर रखिए, विजेट दबाइए, भरोसा ढूँढिए और उसे स्क्रीन पर खींचिए।",                  // needs native check
        "హోమ్ స్క్రీన్‌లో ఖాళీ చోట నొక్కి పట్టుకోండి, విడ్జెట్స్ నొక్కండి, భరోసాను వెతికి స్క్రీన్‌పైకి లాగండి.")           // needs native check
    val CHECK_NEEDS_ACCESS = Words(
        "I can't see other apps yet. Share the message to Bharosa, or turn on Bharosa in Settings, Accessibility, and ask me again.",
        "मैं अभी दूसरे ऐप नहीं देख सकता। मैसेज भरोसा पर शेयर कीजिए, या सेटिंग, सुलभता में भरोसा चालू करके फिर पूछिए।",       // needs native check
        "నేను ఇంకా ఇతర యాప్‌లను చూడలేను. మెసేజ్‌ను భరోసాకు షేర్ చేయండి, లేదా సెట్టింగ్స్, యాక్సెసిబిలిటీలో భరోసాను ఆన్ చేసి మళ్ళీ అడగండి.") // needs native check
    val STOPPED = Words("Stopped.", "रोक दिया।", "ఆపేశాను.")                                                         // needs native check
    val LET_GO = Words("Listening. Let go when you're done.", "सुन रहा हूँ। बोलकर छोड़ दीजिए।", "వింటున్నాను. చెప్పాక వదలండి.") // needs native check
    val READING = Words("Reading it aloud. Say stop to stop.", "पढ़कर सुना रहा हूँ। रोकने के लिए 'रुको' कहिए।",
        "చదివి వినిపిస్తున్నాను. ఆపాలంటే 'ఆపు' అనండి.")                                                                // needs native check
    val CODE_HIDDEN = Words("a code", "एक कोड", "ఒక కోడ్")                                                           // needs native check
    val READ_MESSAGES_STOPPED = Words("I won't read your messages aloud any more.",
        "अब मैं आपके संदेश नहीं पढ़ूँगा।", "ఇక మీ సందేశాలు చదవను.")                                                     // needs native check
    val READ_MESSAGES_ACCESS = Words(
        "One more step: on the next page, turn on Bharosa so it can see new messages.",
        "एक कदम और: अगले पेज पर भरोसा चालू कीजिए ताकि वह नए संदेश देख सके।",                                             // needs native check
        "ఇంకో అడుగు: తర్వాతి పేజీలో భరోసాను ఆన్ చేయండి, అప్పుడు కొత్త సందేశాలు చూడగలదు.")                            // needs native check
    val AGAIN = Words("Again", "फिर से", "మళ్ళీ")                                                                    // needs native check
    val ALL_ALLOWED = Words("Everything is allowed. Tap Next.", "सब कुछ चालू है। आगे दबाइए।", "అన్నీ అనుమతించారు. తర్వాత నొక్కండి.") // needs native check

    // Design QA (20 Dec): states the screens did not have words for yet.
    /** Under the mic while Bharosa talks or reads: a press stops it and listens. */
    val TAP_TO_INTERRUPT = Words("Tap to stop me and speak", "मुझे रोककर बोलने के लिए दबाइए", "నన్ను ఆపి మాట్లాడటానికి నొక్కండి")  // needs native check
    /** The eyebrow over the line Bharosa is saying now. */
    val SPEAKING = Words("Bharosa is speaking", "भरोसा बोल रहा है", "భరోసా మాట్లాడుతోంది")                                      // needs native check
    /** Permissions step, bottom button while the guide shows one permission (its own Skip skips only that one). */
    val SKIP_REST = Words("Do the rest later", "बाकी बाद में", "మిగతావి తర్వాత")                                                // needs native check
    /** A download that failed: the label and its button. */
    val NOT_FINISHED = Words("Didn't finish", "पूरा नहीं हुआ", "పూర్తి కాలేదు")                                                   // needs native check
    val TRY_AGAIN = Words("Try again", "फिर से कोशिश", "మళ్ళీ ప్రయత్నించు")                                                     // needs native check
    /** Trusted people, nobody added yet. */
    val NO_TRUSTED_YET = Words(
        "No one yet. Add your son, daughter or a friend you trust.",
        "अभी कोई नहीं। अपने बेटे, बेटी या किसी भरोसेमंद दोस्त को जोड़िए।",                                                       // needs native check
        "ఇంకా ఎవరూ లేరు. మీ అబ్బాయి, అమ్మాయి లేదా నమ్మకమైన స్నేహితులను చేర్చండి.")                                              // needs native check
    /** What I did: the three numbers over the list (all asked, changed, left as it was). */
    val STAT_ASKED = Words("Asked", "पूछा", "అడిగినవి")                                                                           // needs native check
    val STAT_CHANGED = Words("Changed", "बदला", "మార్చినవి")                                                                     // needs native check
    val STAT_NO_CHANGE = Words("No change", "कोई बदलाव नहीं", "మార్పు లేదు")                                                      // needs native check
}
