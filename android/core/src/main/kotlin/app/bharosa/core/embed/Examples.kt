package app.bharosa.core.embed

import app.bharosa.core.RecipeId

/**
 * Example sentences per recipe for the embeddings rung, in English and Hindi
 * (Devanagari, as the phone's Hindi recognizer writes it, plus a few in
 * Roman Hindi). The picker compares what was said with each of these and
 * takes the recipe of the nearest one. Written by the builder from the
 * recipes in Recipes.kt, not by a native speaker. // needs native check
 */
object E5Examples {
    val ALL: Map<RecipeId, List<String>> = mapOf(
        RecipeId.CALLS_SILENT to listOf(
            "my phone does not ring when someone calls",
            "I can't hear incoming calls",
            "nobody's calls are making any sound",
            "फ़ोन आने पर घंटी नहीं बजती",
            "कॉल आती है पर आवाज़ नहीं होती",
            "मुझे किसी का फ़ोन सुनाई नहीं देता",
            "phone aata hai par ghanti nahi bajti",
        ),
        RecipeId.APP_NOTIFICATIONS to listOf(
            "WhatsApp messages are not coming",
            "I don't get any alerts from my apps",
            "new messages don't show up on my phone",
            "व्हाट्सएप के मैसेज नहीं आ रहे",
            "मैसेज आने की खबर नहीं दिखती",
            "ऐप की सूचना नहीं आती",
        ),
        RecipeId.MESSAGES_LATE to listOf(
            "my messages arrive very late",
            "WhatsApp messages come after hours",
            "I see the messages only when I open the app",
            "मैसेज बहुत देर से आते हैं",
            "व्हाट्सएप के संदेश घंटों बाद आते हैं",
            "ऐप खोलने पर ही मैसेज दिखते हैं",
            "message der se aate hain",
        ),
        RecipeId.DATA_SAVER to listOf(
            "the internet is not working",
            "nothing loads on my phone",
            "videos won't open, the net is not running",
            "इंटरनेट नहीं चल रहा",
            "फ़ोन में नेट बंद हो गया है",
            "कुछ भी लोड नहीं हो रहा",
            "net nahi chal raha",
        ),
        RecipeId.TEXT_TOO_SMALL to listOf(
            "the letters are too small to read",
            "make the writing bigger",
            "I can't read the words on the screen",
            "अक्षर बहुत छोटे हैं",
            "लिखावट बड़ी कर दो",
            "स्क्रीन पर लिखा पढ़ा नहीं जाता",
        ),
        RecipeId.SCREEN_DIM to listOf(
            "the screen is too dark",
            "I can hardly see the display",
            "make the screen brighter",
            "स्क्रीन बहुत अंधेरी है",
            "फ़ोन की रोशनी बढ़ा दो",
            "स्क्रीन ठीक से दिखती नहीं",
        ),
        RecipeId.PHONE_FULL to listOf(
            "my phone is full",
            "there is no space left for photos",
            "it says storage is full",
            "फ़ोन भर गया है",
            "फ़ोटो रखने की जगह नहीं बची",
            "मेमोरी फुल हो गई",
        ),
        RecipeId.TORCH_ON to listOf(
            "turn on the torch",
            "I need some light, it is dark here",
            "switch on the flashlight",
            "टॉर्च जला दो",
            "यहाँ अंधेरा है, रोशनी कर दो",
            "फ़ोन की बत्ती जला दो",
            "torch chalu karo",
        ),
        RecipeId.SET_ALARM to listOf(
            "wake me up at six in the morning",
            "set an alarm for seven",
            "remind me to take my medicine every day at nine",
            "सुबह छह बजे उठा देना",
            "सात बजे का अलार्म लगा दो",
            "रोज़ नौ बजे दवा की याद दिलाना",
        ),
        RecipeId.VOLUME_UP to listOf(
            "make it louder",
            "I can't hear the sound, increase the volume",
            "the phone is too quiet",
            "आवाज़ बढ़ा दो",
            "आवाज़ बहुत धीमी है",
            "ज़ोर से बजाओ, सुनाई नहीं देता",
            "awaaz tez karo",
        ),
        RecipeId.CALENDAR_ADD to listOf(
            "add my eye doctor on Friday",
            "put the hospital visit on Monday in my calendar",
            "note down my appointment for tomorrow",
            "शुक्रवार को आँखों के डॉक्टर का समय लिख लो",
            "सोमवार को अस्पताल जाना है, कैलेंडर में डाल दो",
            "कल की मुलाक़ात याद रखना",
        ),
        RecipeId.NAVIGATE to listOf(
            "take me to the hospital",
            "show me the way to the temple",
            "how do I get to the railway station",
            "अस्पताल का रास्ता दिखाओ",
            "मंदिर कैसे जाऊँ",
            "स्टेशन तक ले चलो",
        ),
    )
}
