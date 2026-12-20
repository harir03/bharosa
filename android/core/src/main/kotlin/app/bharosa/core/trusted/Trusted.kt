package app.bharosa.core.trusted

import app.bharosa.core.Matcher
import app.bharosa.core.Step
import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.flow.Words
import app.bharosa.core.model.Json

/*
 * Trusted people (built 20 Dec on Hari's ask): the scam check and the AI
 * check can be wrong, so after either one the person can ask someone they
 * trust, a son, a daughter, a friend. Bharosa gets a WhatsApp or SMS message
 * ready with the message (or photo) in it; the person presses Send. Bharosa
 * never sends anything itself.
 */

enum class Channel { WHATSAPP, SMS }

/** Who the person is to the elder. [words]: how the elder may say it; inflected Telugu forms match by their stem. // needs native check */
enum class Relation(val say: Words, val words: List<String>) {
    SON(Words("son", "बेटा", "అబ్బాయి"), listOf("son", "beta", "bete", "betaa", "बेटा", "बेटे", "पुत्र", "putra",
        "అబ్బాయి", "కొడుకు", "కుమారుడు", "abbayi", "abbaayi", "abbayini", "koduku", "kodukuni", "kumarudu")),
    DAUGHTER(Words("daughter", "बेटी", "అమ్మాయి"), listOf("daughter", "beti", "betiya", "बेटी", "बिटिया", "पुत्री",
        "అమ్మాయి", "కూతురు", "కుమార్తె", "ammayi", "ammaayi", "ammayini", "kuthuru", "kooturu", "kumarte",
        // Telugu changes the stem's end before -ki/-ni: కూతురికి, kuthurini.
        "కూతుర", "kuthur", "kootur")),
    WIFE(Words("wife", "पत्नी", "భార్య"), listOf("wife", "patni", "biwi", "bibi", "पत्नी", "बीवी", "घरवाली", "gharwali", "భార్య", "bharya", "aavida")),
    HUSBAND(Words("husband", "पति", "భర్త"), listOf("husband", "pati", "पति", "घरवाले", "gharwale", "భర్త", "bhartha", "bharta")),
    GRANDCHILD(Words("grandchild", "पोता या पोती", "మనవడు లేదా మనవరాలు"), listOf("grandson", "granddaughter", "grandchild", "pota", "poti",
        "nati", "natin", "पोता", "पोती", "नाती", "नातिन", "మనవడు", "మనవరాలు", "manavadu", "manavaralu", "manavaraalu",
        "మనవడ", "మనవరాల", "manavad", "manavaral")),
    BROTHER(Words("brother", "भाई", "అన్న లేదా తమ్ముడు"), listOf("brother", "bhai", "bhaiya", "भाई", "भैया", "అన్న", "అన్నయ్య", "తమ్ముడు",
        "anna", "annayya", "thammudu", "tammudu", "తమ్ముడ", "thammud", "tammud")),
    SISTER(Words("sister", "बहन", "అక్క లేదా చెల్లి"), listOf("sister", "behen", "bahen", "bahan", "didi", "बहन", "दीदी", "అక్క", "చెల్లి",
        "చెల్లెలు", "akka", "chelli", "chellelu")),
    FRIEND(Words("friend", "दोस्त", "స్నేహితుడు"), listOf("friend", "dost", "dosth", "mitra", "दोस्त", "मित्र", "सहेली", "saheli",
        "స్నేహితుడు", "స్నేహితురాలు", "స్నేహితు", "ఫ్రెండ్", "snehithudu", "snehitudu", "snehithuralu")),
    NEIGHBOUR(Words("neighbour", "पड़ोसी", "పొరుగువారు"), listOf("neighbour", "neighbor", "padosi", "padoshi", "पड़ोसी", "पडोसी",
        "పొరుగు", "పక్కింటి", "porugu", "pakkinti")),
    OTHER(Words("someone you trust", "भरोसेमंद व्यक्ति", "నమ్మకమైన వ్యక్తి"), emptyList());

    companion object {
        private val ROMAN_ENDINGS = setOf("ki", "ku", "ni", "nu", "tho")

        /** The relation a word in a contact's name or a sentence names, or null. "Ravi Son", "Beta", "అమ్మాయి" all count. */
        fun inText(text: String): Relation? {
            val tokens = Matcher.normalize(text).split(' ').filter { it.isNotEmpty() }
            return entries.firstOrNull { r -> r.words.map(Matcher::normalize).any { w -> hit(tokens, w) } }
        }

        private fun hit(tokens: List<String>, w: String): Boolean {
            val ws = w.split(' ')
            if (ws.size > 1) return (0..tokens.size - ws.size).any { tokens.subList(it, it + ws.size) == ws }
            // Telugu adds endings to the word ("అబ్బాయిని", "కొడుకుకి"), in Roman letters too ("abbayiki",
            // "kodukuni"); English adds a plural "s" ("ask my sons"). Short Roman words take only those endings.
            val telugu = w.any { it in '\u0C00'..'\u0C7F' }
            val roman = w.all { it.code < 128 }
            return tokens.any {
                it == w || (telugu && w.length >= 3 && it.startsWith(w)) ||
                    (roman && (it == w + "s" || (w.length >= 5 && it.startsWith(w)) || (w.length >= 4 && it.removePrefix(w) in ROMAN_ENDINGS && it.startsWith(w))))
            }
        }
    }
}

data class TrustedPerson(
    val name: String,
    val relation: Relation,
    val channel: Channel,
    /** As picked from contacts; [digits] and [waNumber] clean it. */
    val phone: String,
) {
    /** The number with only its digits and a leading +. */
    val digits: String get() = phone.trim().let { p -> (if (p.startsWith("+")) "+" else "") + p.filter { it.isDigit() } }

    /** WhatsApp's form: country code and number, digits only. A ten-digit Indian number gets 91; a leading 0 is dropped. */
    val waNumber: String get() {
        val d = phone.filter { it.isDigit() }
        return when {
            phone.trim().startsWith("+") -> d
            d.startsWith("00") -> d.drop(2)
            d.length == 11 && d.startsWith("0") -> "91" + d.drop(1)
            d.length == 10 -> "91$d"
            else -> d
        }
    }

    /** How Bharosa names them: "your son Ravi", "आपके बेटा Ravi"… kept short: the name, and the relation when known. */
    fun label(lang: String): String = if (relation == Relation.OTHER) name else "$name (${relation.say.get(lang)})"
}

/** The ordered list: the first person is asked first. Every change returns a new list. */
class TrustedList(val people: List<TrustedPerson> = emptyList()) {
    val size get() = people.size
    fun isEmpty() = people.isEmpty()
    fun first(): TrustedPerson? = people.firstOrNull()

    /** Adds at the end; the same number again replaces the old entry in place. At most [MAX] people. */
    fun add(p: TrustedPerson): TrustedList {
        val i = people.indexOfFirst { same(it, p) }
        if (i >= 0) return TrustedList(people.toMutableList().also { it[i] = p })
        if (people.size >= MAX) return this
        return TrustedList(people + p)
    }

    fun remove(index: Int): TrustedList = if (index !in people.indices) this else TrustedList(people.filterIndexed { i, _ -> i != index })

    /**
     * Where [p] is on the list (the same number), or -1 when it is not, e.g. after
     * [add] on a full list. Review, 20 Dec: the screens looked a picked contact up
     * with `.coerceAtLeast(0)`, so on a full list the message went to the first person.
     */
    fun indexOf(p: TrustedPerson): Int = people.indexOfFirst { same(it, p) }

    fun move(from: Int, to: Int): TrustedList {
        if (from !in people.indices || to !in people.indices || from == to) return this
        val m = people.toMutableList()
        val p = m.removeAt(from)
        m.add(to, p)
        return TrustedList(m)
    }

    fun up(index: Int) = move(index, index - 1)
    fun down(index: Int) = move(index, index + 1)

    /** "Ask someone else": the next person after [index], wrapping round; null when there is nobody else. */
    fun after(index: Int): Int? = when {
        people.isEmpty() -> null
        index !in people.indices -> 0
        people.size < 2 -> null
        else -> (index + 1) % people.size
    }

    private fun same(a: TrustedPerson, b: TrustedPerson) = a.waNumber.takeLast(10) == b.waNumber.takeLast(10) && a.waNumber.length >= 6

    companion object {
        const val MAX = 10
    }
}

/** Saved as one small JSON array (app/trusted/TrustedStore keeps it in SharedPreferences). */
object TrustedCodec {
    fun toJson(list: TrustedList): String = list.people.joinToString(",", "[", "]") { p ->
        "{\"name\":${Step.jsonString(p.name)},\"relation\":\"${p.relation.name}\",\"channel\":\"${p.channel.name}\",\"phone\":${Step.jsonString(p.phone)}}"
    }

    /** Never throws: bad JSON or a bad entry is dropped. */
    fun fromJson(text: String?): TrustedList {
        if (text.isNullOrBlank()) return TrustedList()
        val arr = runCatching { Json.parse(text) as? List<*> }.getOrNull() ?: return TrustedList()
        var list = TrustedList()
        for (o in arr) {
            val m = o as? Map<*, *> ?: continue
            val name = (m["name"] as? String)?.takeIf { it.isNotBlank() } ?: continue
            val phone = (m["phone"] as? String)?.takeIf { it.any(Char::isDigit) } ?: continue
            val rel = runCatching { Relation.valueOf(m["relation"] as? String ?: "") }.getOrDefault(Relation.OTHER)
            val ch = runCatching { Channel.valueOf(m["channel"] as? String ?: "") }.getOrDefault(Channel.WHATSAPP)
            list = list.add(TrustedPerson(name, rel, ch, phone))
        }
        return list
    }
}

/**
 * "Ask my son", "beta se poocho", "maa abbayini adugu", "ask someone else",
 * "ask Ravi". Says whether a sentence asks to check with a trusted person,
 * and which one. // needs native check
 */
object TrustedAsk {
    sealed interface Pick {
        /** A person on the list, by index. */
        data class Person(val index: Int) : Pick
        /** "Ask someone else" with nobody else on the list: pick another person from contacts. */
        data object SomeoneElse : Pick
        /** A relation was named but nobody on the list has it ("ask my daughter" with no daughter saved). */
        data class NoOneWith(val relation: Relation) : Pick
        /** The list is empty: pick someone from contacts first. */
        data object NobodySaved : Pick
    }

    private val ASK = listOf(
        "ask", "check with", "send to", "send it to", "show", "share with", "confirm with", "tell",
        "पूछो", "पूछिए", "पूछिये", "पूछ", "पूछना", "पूछें", "भेजो", "भेजिए", "दिखाओ", "दिखाइए", "बताओ",
        "poocho", "pucho", "puchho", "puchiye", "poochiye", "puch", "pooch", "bhejo", "bhejiye", "dikhao", "batao",
        "అడుగు", "అడగండి", "అడుగుదాం", "పంపు", "పంపండి", "చూపించు", "చూపించండి", "చెప్పు",
        "adugu", "adagandi", "adugudam", "pampu", "pampandi", "chupinchu", "choopinchu",
    ).map(Matcher::normalize)

    private val ELSE = listOf("someone else", "somebody else", "another", "other person", "kisi aur", "kisi or", "aur kisi", "दूसरे", "किसी और",
        "doosre", "dusre", "vere vallani", "inkokarini", "vere", "ఇంకొకరిని", "వేరే", "మరొకరిని").map(Matcher::normalize)

    private val ANYONE = listOf("family", "trusted", "someone", "somebody", "ghar wale", "gharwalon", "घरवालों", "घर वालों", "परिवार",
        "కుటుంబం", "ఇంట్లో", "intlo", "kutumbam").map(Matcher::normalize)

    /** True when the sentence asks to check with someone. Needs an ask word and someone to ask. */
    fun isAsk(text: String, list: TrustedList): Boolean {
        // "Don't ask my son", "beta se mat poocho": no wins, nothing is prepared.
        if (app.bharosa.core.match.Negation.saysDont(text)) return false
        val n = " " + Matcher.normalize(text) + " "
        if (ASK.none { phraseIn(n, it) || teluguStem(n, it) }) return false
        return ELSE.any { phraseIn(n, it) } || ANYONE.any { phraseIn(n, it) } || Relation.inText(text) != null || byName(text, list) != null
    }

    /** Which person [text] asks for. [lastAsked]: the index asked last, for "someone else". */
    fun pick(text: String, list: TrustedList, lastAsked: Int? = null): Pick {
        if (list.isEmpty()) return Pick.NobodySaved
        val n = " " + Matcher.normalize(text) + " "
        if (ELSE.any { phraseIn(n, it) }) return list.after(lastAsked ?: -1)?.let { Pick.Person(it) } ?: Pick.SomeoneElse
        byName(text, list)?.let { return Pick.Person(it) }
        val rel = Relation.inText(text)
        if (rel != null) {
            val i = list.people.indexOfFirst { it.relation == rel }
            return if (i >= 0) Pick.Person(i) else Pick.NoOneWith(rel)
        }
        return Pick.Person(0)
    }

    private fun byName(text: String, list: TrustedList): Int? {
        val tokens = Matcher.normalize(text).split(' ').toSet()
        return list.people.indexOfFirst { p ->
            Matcher.normalize(p.name).split(' ').any { it.length >= 3 && it in tokens && Relation.inText(it) == null }
        }.takeIf { it >= 0 }
    }

    private fun phraseIn(n: String, w: String) = n.contains(" $w ")
    private fun teluguStem(n: String, w: String) = w.any { it in '\u0C00'..'\u0C7F' } && n.contains(" $w")
}

/** The message the trusted person gets. The elder sends it from their own phone, so it speaks as them. // needs native check */
object TrustedMessage {
    /** Longest part of the original message quoted. */
    const val MAX_QUOTE = 1200

    private val CODE_WORDS = Regex("(?i)(otp|one[- ]time|verification|code|pin|password|cvv|ओटीपी|कोड|पिन|पासवर्ड|ఓటీపీ|కోడ్|పిన్|పాస్‌వర్డ్|పాస్వర్డ్)")

    /**
     * The quoted message, with any one-time code hidden: when the message
     * talks of an OTP, PIN or code, every 4 to 8 digit number becomes ••••.
     * A code is never passed on, not even to family.
     */
    fun quote(message: String): String {
        val t = message.replace(Regex("\\s+"), " ").trim().let { if (it.length > MAX_QUOTE) it.take(MAX_QUOTE) + "…" else it }
        // Security review (20 Dec): the read-aloud code words too ("login", "do not share", "MPIN"), and
        // codes next to a dash or colon ("G-482913") or split in two ("482 913").
        return if (CODE_WORDS.containsMatchIn(t) || app.bharosa.core.notify.ReadAloud.talksOfCode(t))
            app.bharosa.core.notify.ReadAloud.maskCodes(t, "••••") else t
    }

    /** "<who> got this message…" for a scam check, in [lang]. [who] null: "I got this message". */
    fun forText(message: String, check: ScamCheck.Result?, lang: String, who: String? = null): String {
        val head = when (lang.lowercase().take(2)) {
            "hi" -> (who?.let { "$it को यह संदेश आया है।" } ?: "मुझे यह संदेश आया है।")
            "te" -> (who?.let { "$it కి ఈ సందేశం వచ్చింది." } ?: "నాకు ఈ సందేశం వచ్చింది.")
            else -> (who?.let { "$it got this message." } ?: "I got this message.")
        }
        val view = when (check?.verdict) {
            ScamCheck.Verdict.LIKELY_SCAM -> Words("Bharosa thinks it may be a scam.", "भरोसा ऐप को लगता है कि यह धोखा हो सकता है।", "ఇది మోసం కావచ్చని భరోసా యాప్ అంటోంది.")
            ScamCheck.Verdict.CAREFUL -> Words("Bharosa says to be careful with it.", "भरोसा ऐप कहता है कि इससे सावधान रहें।", "దీనితో జాగ్రత్తగా ఉండమని భరోసా యాప్ అంటోంది.")
            ScamCheck.Verdict.NO_SIGNS, null -> Words("Bharosa found no scam signs, but I want to be sure.", "भरोसा ऐप को धोखे के निशान नहीं मिले, फिर भी पक्का कर लेना है।",
                "భరోసా యాప్‌కు మోసం గుర్తులు కనిపించలేదు, కానీ నేను నిర్ధారించుకోవాలి.")
        }.get(lang)
        val ask = Words("Is it real? Please reply Safe or Scam.", "क्या यह सच है? कृपया 'सही' या 'धोखा' लिखकर जवाब दें।",
            "ఇది నిజమేనా? దయచేసి 'సరైనది' లేదా 'మోసం' అని జవాబు ఇవ్వండి.").get(lang)
        return "$head $view $ask\n\n\"${quote(message)}\""
    }

    /** The photo variant: the picture goes with it as an attachment (WhatsApp), or is described as sent separately (SMS). */
    fun forPhoto(check: AiCheck.Result?, lang: String, who: String? = null, photoAttached: Boolean = true): String {
        val head = when (lang.lowercase().take(2)) {
            "hi" -> (who?.let { "$it को यह फ़ोटो मिली है।" } ?: "मुझे यह फ़ोटो मिली है।")
            "te" -> (who?.let { "$it కి ఈ ఫోటో వచ్చింది." } ?: "నాకు ఈ ఫోటో వచ్చింది.")
            else -> (who?.let { "$it got this photo." } ?: "I got this photo.")
        }
        val ask = Words("Is this photo real or made by AI? Please reply Real or AI.", "क्या यह फ़ोटो असली है या AI से बनी? कृपया 'असली' या 'AI' लिखकर जवाब दें।",
            "ఈ ఫోటో నిజమైనదా, AI తో చేసినదా? దయచేసి 'నిజం' లేదా 'AI' అని జవాబు ఇవ్వండి.").get(lang)
        val view = when (check?.verdict) {
            AiCheck.Verdict.MADE_BY_AI -> Words("Bharosa found a label in it that says it was made by AI.", "भरोसा ऐप को इसमें AI से बनने का निशान मिला।", "ఇది AI తో చేసినదని భరోసా యాప్‌కు అందులో గుర్తు కనిపించింది.")
            AiCheck.Verdict.EDITED_WITH_AI -> Words("Bharosa found a label in it that says it was changed with AI.", "भरोसा ऐप को इसमें AI से बदले जाने का निशान मिला।", "దీన్ని AI తో మార్చారని భరోసా యాప్‌కు అందులో గుర్తు కనిపించింది.")
            else -> Words("Bharosa found no AI label, but that does not prove it is real.", "भरोसा ऐप को AI का निशान नहीं मिला, पर इससे यह असली साबित नहीं होती।", "భరోసా యాప్‌కు AI గుర్తు కనిపించలేదు, కానీ అది నిజమని రుజువు కాదు.")
        }.get(lang)
        val note = if (photoAttached) "" else " " + Words("I will show you the photo separately.", "फ़ोटो अलग से दिखाई जाएगी।", "ఫోటో విడిగా చూపిస్తాను.").get(lang)
        return "$head $view $ask$note"
    }

    /**
     * A shared voice note, call recording or video (Hari, 20 Dec): the file goes along
     * when [attached]; else the message says it comes separately ([tooBig]: it was over
     * RecordingCheck.MAX_SEND_BYTES). Any words that came with it are quoted, codes hidden.
     */
    fun forRecording(kind: app.bharosa.core.check.MediaKind, check: app.bharosa.core.check.RecordingCheck.Result?, lang: String,
                     who: String? = null, attached: Boolean = true): String {
        val video = kind == app.bharosa.core.check.MediaKind.VIDEO
        val head = when (lang.lowercase().take(2)) {
            "hi" -> if (video) (who?.let { "$it को यह वीडियो मिला है।" } ?: "मुझे यह वीडियो मिला है।")
                else (who?.let { "$it को यह रिकॉर्डिंग मिली है।" } ?: "मुझे यह रिकॉर्डिंग मिली है।")
            "te" -> if (video) (who?.let { "$it కి ఈ వీడియో వచ్చింది." } ?: "నాకు ఈ వీడియో వచ్చింది.")
                else (who?.let { "$it కి ఈ రికార్డింగ్ వచ్చింది." } ?: "నాకు ఈ రికార్డింగ్ వచ్చింది.")
            else -> if (video) (who?.let { "$it got this video." } ?: "I got this video.")
                else (who?.let { "$it got this recording." } ?: "I got this recording.")
        }
        val ask = RECORDING_ASK.get(lang)
        val label = if (check?.labels?.label == app.bharosa.core.check.RecordingCheck.Label.MADE_BY_AI)
            " " + Words("Bharosa found a label in it that says it was made by AI.", "भरोसा ऐप को इसमें AI से बनने का निशान मिला।",
                "ఇది AI తో చేసినదని భరోసా యాప్‌కు అందులో గుర్తు కనిపించింది.").get(lang) else ""
        val note = if (attached) "" else " " + SEPARATELY.get(lang)
        val quote = check?.caption?.let { "\n\n\"${quote(it)}\"" } ?: ""
        return "$head $ask$label$note$quote"
    }

    /** The question for a recording. // needs native check */
    val RECORDING_ASK = Words(
        "Is it real or made by AI? Is it a scam? Reply Real, AI or Scam.",
        "क्या यह असली है या AI से बनी है? क्या यह धोखा है? कृपया 'असली', 'AI' या 'धोखा' लिखकर जवाब दें।",
        "ఇది నిజమైనదా, AI తో చేసినదా? ఇది మోసమా? దయచేసి 'నిజం', 'AI' లేదా 'మోసం' అని జవాబు ఇవ్వండి.")

    private val SEPARATELY = Words("I will send you the recording separately.", "रिकॉर्डिंग अलग से भेजूँगा।",   // needs native check
        "రికార్డింగ్ విడిగా పంపిస్తాను.")                                                                       // needs native check

    /** Added when a picture of the checked screen goes along. // needs native check */
    val SCREENSHOT_NOTE = Words("A picture of my screen is attached.", "मेरी स्क्रीन की तस्वीर साथ में है।", "నా స్క్రీన్ ఫోటో జత చేశాను.")

    /** The step-log line for a recording: never the caption or the file's name. [via]: "WhatsApp", "messages", "the share menu". */
    fun logRecording(p: TrustedPerson, attached: Boolean, via: String): String =
        "Trusted: prepared a $via message${if (attached) " with the recording" else " (recording not attached)"} to ${p.relation.say.en} " +
            "(${p.name}); the person presses Send"

    /** What Bharosa says once the message is ready: who it is for and that the person presses Send. */
    fun ready(p: TrustedPerson, lang: String): String = Words(
        "I've got a message ready for ${p.name}. Check it, then press Send yourself.",
        "${p.name} के लिए संदेश तैयार है। देख लीजिए, फिर भेजें आप ख़ुद दबाइए।",
        "${p.name} కోసం సందేశం సిద్ధంగా ఉంది. చూసుకుని, పంపు మీరే నొక్కండి.").get(lang)

    fun nobody(lang: String): String = Words(
        "You haven't chosen anyone you trust yet. Pick a person from your contacts.",
        "आपने अभी कोई भरोसेमंद व्यक्ति नहीं चुना है। अपने संपर्कों में से किसी को चुनिए।",
        "మీరు ఇంకా నమ్మకమైన వారిని ఎంచుకోలేదు. మీ కాంటాక్ట్స్ నుంచి ఒకరిని ఎంచుకోండి.").get(lang)

    fun noOneWith(r: Relation, lang: String): String = Words(
        "There's no ${r.say.en} in your trusted list. Pick them from your contacts.",
        "आपकी भरोसेमंद सूची में ${r.say.hi} नहीं है। संपर्कों में से चुनिए।",
        "మీ నమ్మకమైన జాబితాలో ${r.say.te} లేరు. కాంటాక్ట్స్ నుంచి ఎంచుకోండి.").get(lang)

    /** The line for the step log (ActivityLog reads "Trusted: "): never the message itself. */
    fun logLine(p: TrustedPerson, photo: Boolean, channel: Channel): String =
        "Trusted: prepared a ${if (channel == Channel.WHATSAPP) "WhatsApp" else "SMS"} message${if (photo) " with the photo" else ""} to ${p.relation.say.en} " +
            "(${p.name}); the person presses Send"
}
