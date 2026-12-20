package app.bharosa.core.embed

import app.bharosa.core.RecipeId

/**
 * Example phrases per recipe for the embedding rung, in English, Hindi
 * (Devanagari and Roman) and Telugu (script and Roman). Written by the
 * builder, not by elders or native speakers. // needs native check (every Hindi and Telugu line)
 * EmbedExamplesTest checks every recipe has phrases in all three scripts.
 */
object EmbedExamples {
    val ALL: Map<RecipeId, List<String>> = mapOf(
        RecipeId.CALLS_SILENT to listOf("my phone does not ring when someone calls", "I miss calls, the phone stays silent",
            "फोन की घंटी नहीं बजती", "call aaye to phone nahi bajta", "ఫోన్ కి కాల్ వస్తే మోగట్లేదు", "call vaste phone mogatledu"),
        RecipeId.APP_NOTIFICATIONS to listOf("WhatsApp messages are not coming", "I don't get notifications from the app",
            "व्हाट्सएप पर मैसेज नहीं आ रहे", "whatsapp ke message nahi aa rahe", "వాట్సాప్ మెసేజులు రావట్లేదు", "whatsapp messages raavatledu"),
        RecipeId.MESSAGES_LATE to listOf("messages come late, only when I open the app", "WhatsApp messages are delayed",
            "मैसेज देर से आते हैं", "message late aate hain", "మెసేజులు ఆలస్యంగా వస్తున్నాయి", "messages late ga vastunnayi"),
        RecipeId.DATA_SAVER to listOf("the internet is not working", "mobile data is not working",
            "इंटरनेट नहीं चल रहा", "net nahi chal raha", "ఇంటర్నెట్ రావట్లేదు", "net raavatledu"),
        RecipeId.TEXT_TOO_SMALL to listOf("the letters are too small to read", "make the text bigger",
            "अक्षर बहुत छोटे हैं", "akshar chhote hain padh nahi pati", "అక్షరాలు చిన్నగా ఉన్నాయి", "aksharalu chinnaga unnayi"),
        RecipeId.SCREEN_DIM to listOf("the screen is too dark", "I can hardly see the screen, it is dim",
            "स्क्रीन बहुत अंधेरी है", "screen me roshni kam hai", "స్క్రీన్ చాలా చీకటిగా ఉంది", "screen cheekatiga undi"),
        RecipeId.PHONE_FULL to listOf("my phone is full, no space", "storage is full, I can't take photos",
            "मेरा फ़ोन भर गया है", "phone ki memory full ho gayi", "నా ఫోన్ నిండిపోయింది", "phone lo space ledu"),
        RecipeId.TORCH_ON to listOf("turn on the torch", "I need light, switch on the flashlight",
            "टॉर्च जला दो", "torch jalao", "టార్చ్ వేయి", "torch veyyi"),
        RecipeId.SET_ALARM to listOf("wake me up at 6 in the morning", "set an alarm for my medicine at 8",
            "सुबह 6 बजे अलार्म लगा दो", "raat 8 baje dawai yaad dilana", "ఉదయం 6 కి అలారం పెట్టు", "ratri 8 ki mandu gurthu cheyyi"),
        RecipeId.VOLUME_UP to listOf("make the volume louder", "I can't hear anything, raise the sound",
            "आवाज़ बढ़ा दो", "awaaz badhao", "వాల్యూమ్ పెంచు", "volume penchu"),
        RecipeId.CALENDAR_ADD to listOf("add my eye doctor appointment on Friday", "put the doctor's visit in the calendar",
            "शुक्रवार को डॉक्टर का अपॉइंटमेंट जोड़ दो", "doctor ka appointment calendar me daal do",
            "శుక్రవారం డాక్టర్ అపాయింట్‌మెంట్ పెట్టు", "doctor appointment calendar lo pettu"),
        RecipeId.NAVIGATE to listOf("show me the way to the hospital", "take me to the temple",
            "अस्पताल का रास्ता बताओ", "mandir le chalo", "ఆసుపత్రికి దారి చూపించు", "gudiki daari chupinchu"),
        RecipeId.BLUETOOTH_AUDIO to listOf("my bluetooth earphones are not connecting", "no sound in my headphones",
            "ब्लूटूथ ईयरफोन नहीं जुड़ रहे", "earphone connect nahi ho raha", "బ్లూటూత్ ఇయర్‌ఫోన్లు కనెక్ట్ అవ్వట్లేదు", "earphones connect avvatledu"),
        RecipeId.WIFI_OFF to listOf("the wifi is not working", "the phone does not connect to the home wifi",
            "वाईफाई नहीं चल रहा", "wifi connect nahi ho raha", "వైఫై రావట్లేదు", "wifi connect avvatledu"),
        RecipeId.MIC_BLOCKED to listOf("people can't hear me on calls", "the microphone is not working in WhatsApp",
            "मेरी आवाज़ सामने वाले को नहीं जाती", "mic nahi chal raha", "నా గొంతు అవతలి వాళ్ళకి వినిపించట్లేదు", "mic panicheyatledu"),
        RecipeId.CAMERA_BLOCKED to listOf("the camera is black in video calls", "the camera does not open",
            "कैमरा नहीं खुल रहा", "camera kala dikh raha hai", "కెమెరా తెరుచుకోవట్లేదు", "camera nallaga undi"),
        RecipeId.ROTATE_STUCK to listOf("the screen does not turn sideways", "the screen keeps rotating when I tilt the phone",
            "स्क्रीन नहीं घूमती", "screen baar baar ghoom jaati hai", "స్క్రీన్ తిరగట్లేదు", "screen pakkaki tiragatledu"),
        RecipeId.KEYBOARD_LANGUAGE to listOf("I want to type in Telugu", "the keyboard is in the wrong language",
            "कीबोर्ड हिंदी में चाहिए", "keyboard ki bhasha galat hai", "కీబోర్డ్ తెలుగులో కావాలి", "keyboard telugu lo kavali"),
        RecipeId.TIMER to listOf("set a timer for ten minutes", "start a countdown of five minutes",
            "दस मिनट का टाइमर लगा दो", "paanch minute ka timer lagao", "పది నిమిషాల టైమర్ పెట్టు", "aidu nimishala timer pettu"),
        RecipeId.REMINDER to listOf("remind me to pay the electricity bill tomorrow", "remind me to call the plumber at four",
            "कल बिजली का बिल भरना याद दिलाना", "shaam ko gas book karna yaad dilana", "రేపు కరెంట్ బిల్ కట్టమని గుర్తు చేయి",
            "repu bill kattamani gurthu cheyyi"),
        RecipeId.OPEN_APP to listOf("open WhatsApp", "open the camera app",
            "यूट्यूब खोलो", "whatsapp kholo", "వాట్సాప్ తెరువు", "youtube teruvu"),
        RecipeId.CALL_FAMILY to listOf("call my son", "phone my daughter for me",
            "बेटे को फोन लगाओ", "beti ko call karo", "మా అబ్బాయికి కాల్ చేయి", "ammayiki phone cheyyi"),
        RecipeId.CALENDAR_TODAY to listOf("what is on my calendar today", "read my plans for today",
            "आज कैलेंडर में क्या है", "aaj mera kya program hai", "ఈరోజు క్యాలెండర్‌లో ఏమి ఉంది", "eeroju naa programs emiti"),
    )
}
