package app.bharosa.core.check

import app.bharosa.core.flow.Words

/**
 * "Is this photo made by AI?" (built 20 Dec on Hari's ask "AI or not").
 *
 * No small on-phone model can reliably tell an AI picture from a real one by
 * looking, so this does not guess from the pixels. It reads the labels that
 * AI tools write into the file itself, offline:
 * - C2PA Content Credentials (JPEG APP11 / PNG caBX JUMBF boxes), and the IPTC
 *   digital source type inside them or in XMP: trainedAlgorithmicMedia (made
 *   by AI) or compositeWithTrainedAlgorithmicMedia (edited with AI);
 * - the generator names tools write in EXIF, XMP or PNG text (Midjourney,
 *   DALL·E, Stable Diffusion's "parameters", ComfyUI, Firefly, Google's
 *   "Made with Google AI", and others).
 * A label found is strong evidence. No label proves nothing (labels are
 * dropped by WhatsApp, screenshots and most editors), and Bharosa says so.
 */
object AiCheck {

    enum class Verdict { MADE_BY_AI, EDITED_WITH_AI, CREDENTIALS_NO_AI, NO_LABEL, NOT_AN_IMAGE }

    data class Result(val verdict: Verdict, val tool: String?, val found: List<String>) {
        val readout: String get() = "AI check: $verdict" + (tool?.let { " ($it)" } ?: "") +
            (if (found.isEmpty()) "" else "; labels: " + found.joinToString(", "))
    }

    private const val IPTC_AI = "trainedAlgorithmicMedia"
    private const val IPTC_AI_EDIT = "compositeWithTrainedAlgorithmicMedia"
    private const val IPTC_ALGO = "digitalsourcetype/algorithmicMedia"

    /** Text a generator leaves in the file -> the name Bharosa says. Case-sensitive on purpose: fewer chance hits in image data. */
    private val TOOLS: List<Pair<String, String>> = listOf(
        "Midjourney" to "Midjourney", "midjourney" to "Midjourney",
        "DALL-E" to "DALL·E", "DALL·E" to "DALL·E", "DALL\u00b7E" to "DALL·E", "OpenAI" to "OpenAI", "ChatGPT" to "ChatGPT",
        "Stable Diffusion" to "Stable Diffusion", "stable-diffusion" to "Stable Diffusion", "StableDiffusion" to "Stable Diffusion",
        "ComfyUI" to "ComfyUI", "KSampler" to "ComfyUI", "NovelAI" to "NovelAI",
        "Adobe Firefly" to "Adobe Firefly", "Adobe_Firefly" to "Adobe Firefly",
        "Made with Google AI" to "Google AI", "Google Imagen" to "Google Imagen", "Imagen 3" to "Google Imagen", "Imagen 4" to "Google Imagen",
        "Gemini" to "Google Gemini", "Bing Image Creator" to "Bing Image Creator", "Microsoft Designer" to "Microsoft Designer",
        "Leonardo.Ai" to "Leonardo", "Ideogram" to "Ideogram", "FLUX.1" to "FLUX", "Black Forest Labs" to "FLUX",
        "Meta AI" to "Meta AI", "Imagine with Meta" to "Meta AI", "Grok" to "Grok",
        "Galaxy AI" to "Samsung Galaxy AI", "Generative Edit" to "Samsung Galaxy AI", "Magic Editor" to "Google Magic Editor",
    )
    /** AUTOMATIC1111's PNG "parameters" text: these words together only come from Stable Diffusion. */
    private val A1111 = listOf("Steps: ", "Sampler: ", "CFG scale: ")

    /** JPEG, PNG, WebP or HEIC by its first bytes (also: only such bytes are ever attached for a trusted person). */
    fun isImage(b: ByteArray): Boolean {
        if (b.size < 12) return false
        val jpeg = b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()
        val png = b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() && b[3] == 'G'.code.toByte()
        val webp = String(b, 0, 4, Charsets.ISO_8859_1) == "RIFF" && String(b, 8, 4, Charsets.ISO_8859_1) == "WEBP"
        val heic = String(b, 4, 4, Charsets.ISO_8859_1) == "ftyp"
        return jpeg || png || webp || heic
    }

    fun check(bytes: ByteArray): Result {
        if (!isImage(bytes)) return Result(Verdict.NOT_AN_IMAGE, null, emptyList())
        // Latin-1 keeps one char per byte, so ASCII labels can be searched as text.
        val s = String(bytes, Charsets.ISO_8859_1)
        val found = mutableListOf<String>()
        val c2pa = ("c2pa" in s && ("jumb" in s || "jumd" in s)) || "caBX" in s.take(1 shl 20)
        if (c2pa) found += "C2PA Content Credentials"
        val aiMade = IPTC_AI in s.replace(IPTC_AI_EDIT, "")
        val aiEdit = IPTC_AI_EDIT in s
        if (aiMade) found += "IPTC: made by AI"
        if (aiEdit) found += "IPTC: edited with AI"
        if (IPTC_ALGO in s) found += "IPTC: algorithmic media"
        val tool = TOOLS.firstOrNull { it.first in s }?.second ?: if (A1111.all { it in s }) "Stable Diffusion" else null
        if (tool != null) found += "generator: $tool"
        val verdict = when {
            aiMade -> Verdict.MADE_BY_AI
            aiEdit -> Verdict.EDITED_WITH_AI
            tool != null && tool in EDIT_TOOLS -> Verdict.EDITED_WITH_AI
            tool != null -> Verdict.MADE_BY_AI
            c2pa -> Verdict.CREDENTIALS_NO_AI
            else -> Verdict.NO_LABEL
        }
        return Result(verdict, tool, found)
    }

    private val EDIT_TOOLS = setOf("Samsung Galaxy AI", "Google Magic Editor")

    fun words(r: Result): Words = when (r.verdict) {
        Verdict.MADE_BY_AI -> r.tool.let { t ->
            Words(
                "This picture says it was made by AI" + (t?.let { " ($it)" } ?: "") + ". It is not a real photo.",
                "इस तस्वीर में लिखा है कि यह AI से बनी है" + (t?.let { " ($it)" } ?: "") + "। यह असली फ़ोटो नहीं है।",        // needs native check
                "ఈ చిత్రం AI తో చేసినదని అందులోనే ఉంది" + (t?.let { " ($it)" } ?: "") + ". ఇది నిజమైన ఫోటో కాదు.")             // needs native check
        }
        Verdict.EDITED_WITH_AI -> Words(
            "This picture says it was changed with AI" + (r.tool?.let { " ($it)" } ?: "") + ". Parts of it may not be real.",
            "इस तस्वीर में लिखा है कि इसे AI से बदला गया है" + (r.tool?.let { " ($it)" } ?: "") + "। इसके कुछ हिस्से असली नहीं हो सकते।", // needs native check
            "ఈ చిత్రాన్ని AI తో మార్చారని అందులో ఉంది" + (r.tool?.let { " ($it)" } ?: "") + ". కొన్ని భాగాలు నిజం కాకపోవచ్చు.")      // needs native check
        Verdict.CREDENTIALS_NO_AI -> Words(
            "This picture carries content credentials and they don't mention AI. That is a good sign, but not a promise.",
            "इस तस्वीर में उसकी पहचान का रिकॉर्ड है और उसमें AI का ज़िक्र नहीं है। यह अच्छा संकेत है, पर पक्का नहीं।",            // needs native check
            "ఈ చిత్రంలో దాని గుర్తింపు వివరాలు ఉన్నాయి, అందులో AI ప్రస్తావన లేదు. ఇది మంచి సంకేతం, కానీ ఖచ్చితం కాదు.")       // needs native check
        Verdict.NO_LABEL -> Words(
            "I found no AI label in this picture, but I can't be sure. Labels are lost on WhatsApp and in screenshots. If it shows something shocking, check with someone you trust.",
            "इस तस्वीर में AI का कोई निशान नहीं मिला, पर मैं पक्का नहीं कह सकता। WhatsApp और स्क्रीनशॉट में ये निशान मिट जाते हैं। कुछ चौंकाने वाला दिखे तो किसी भरोसेमंद से पूछिए।", // needs native check
            "ఈ చిత్రంలో AI గుర్తు కనిపించలేదు, కానీ ఖచ్చితంగా చెప్పలేను. WhatsApp, స్క్రీన్‌షాట్‌లలో ఈ గుర్తులు పోతాయి. ఏదైనా ఆశ్చర్యం కలిగించేది ఉంటే నమ్మకమైన వారిని అడగండి.") // needs native check
        Verdict.NOT_AN_IMAGE -> Words(
            "I can only check pictures. Share a photo to Bharosa.",
            "मैं सिर्फ़ तस्वीरें जाँच सकता हूँ। कोई फ़ोटो भरोसा पर शेयर कीजिए।",                     // needs native check
            "నేను చిత్రాలనే చూడగలను. ఒక ఫోటోను భరోసాకు షేర్ చేయండి.")                               // needs native check
    }

    /** "Is this AI?", "AI se bana hai?", "ఇది AI నా?". */
    fun isAsk(text: String): Boolean {
        val l = text.lowercase()
        return (ASK_AI.containsMatchIn(l) && ASK_ABOUT.containsMatchIn(l)) || ASK_INDIC.any { it in text }
    }
    private val ASK_AI = Regex("\\b(ai|a\\.i\\.|deep ?fakes?|morphed|photoshopped)\\b")
    private val ASK_ABOUT = Regex("\\b(photo|picture|pic|image|video|this|it|made|generated|created|real|fake|bana|bani|hai)\\b")
    private val ASK_INDIC = listOf("AI से बना", "AI से बनी", "एआई से", "नकली फोटो", "नकली फ़ोटो", "AI తో చేసి", "AI నా", "ఏఐ", "డీప్‌ఫేక్", "నకిలీ ఫోటో")

    val SHARE_A_PHOTO = Words(
        "To check a picture, open it, tap Share and pick Bharosa. I'll read the AI labels in it.",
        "तस्वीर जाँचने के लिए उसे खोलिए, शेयर दबाइए और भरोसा चुनिए। मैं उसमें AI के निशान पढ़ूँगा।",                 // needs native check
        "చిత్రాన్ని చూడాలంటే దాన్ని తెరిచి, షేర్ నొక్కి, భరోసా ఎంచుకోండి. అందులో AI గుర్తులు చదువుతాను.")               // needs native check
}
