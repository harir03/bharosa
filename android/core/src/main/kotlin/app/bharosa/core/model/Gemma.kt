package app.bharosa.core.model

import app.bharosa.core.Matcher
import app.bharosa.core.MultiPicker
import app.bharosa.core.Pick
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung

/**
 * The model rung (ladder rung 1): Gemma 4 E2B, run on the phone by
 * LiteRT-LM (app/model/GemmaEngine.kt). The model only names one recipe
 * from a fixed list and fills a few slots; it never acts. Whatever it
 * returns still goes through the same read-back and spoken yes as the
 * keyword matcher, and Risk.needsYes is true for every recipe.
 *
 * Model choice (18 Dec, Hari: "Instead of qwen we will use gemma models"):
 * Gemma 4 E2B, Apache-2.0 (Hugging Face model card google/gemma-4-E2B, read
 * 18 Dec), 35+ languages, native tool use, and LiteRT-LM supports it today
 * (gemma-4-E2B-it.litertlm, 2.58 GB; S26 Ultra GPU 52 decode tk/s, 0.3 s to
 * first token, 676 MB peak CPU memory, per developers.google.com/edge/litert-lm/models/gemma-4).
 * FunctionGemma 270M is smaller but under the Gemma Terms of Use and
 * English-only in its safety tests, so it is not the default.
 *
 * Pure Kotlin: the prompt, the JSON schema, the reply parser and the picker
 * are tested on the JVM with written replies. The model itself is not run here.
 */
object GemmaPrompt {
    const val MODEL = "Gemma 4 E2B"
    const val FILE = "gemma-4-E2B-it.litertlm"
    /**
     * The reply is one short JSON object; more tokens than this means it is rambling.
     * 96 until 20 Dec; raised to 192 so a NONE reply has room for a short spoken
     * answer ("reply"), which only that case writes.
     */
    const val MAX_OUTPUT_TOKENS = 192

    /** One line per recipe the model may name, in the order of RecipeId. */
    val RECIPES: Map<RecipeId, String> = linkedMapOf(
        RecipeId.CALLS_SILENT to "calls do not ring, phone is silent, Do Not Disturb is on",
        RecipeId.APP_NOTIFICATIONS to "messages or notifications from one app (WhatsApp, Telegram, YouTube, PhonePe) do not come at all. slots: app",
        RecipeId.MESSAGES_LATE to "messages from one app come late, only when the app is opened. slots: app",
        RecipeId.DATA_SAVER to "internet or mobile data does not work, airplane mode, Data Saver",
        RecipeId.TEXT_TOO_SMALL to "letters or text on screen are too small to read",
        RecipeId.SCREEN_DIM to "screen is too dark or too dim, or turns off too fast",
        RecipeId.PHONE_FULL to "phone storage is full, no space for photos or videos",
        RecipeId.TORCH_ON to "turn on the torch or flashlight",
        RecipeId.SET_ALARM to "set an alarm or a medicine reminder. slots: hour (0-23), minute, repeat (\"daily\"), label",
        RecipeId.VOLUME_UP to "make the phone louder, raise the volume",
        RecipeId.CALENDAR_ADD to "add a doctor's visit or appointment to the calendar. slots: day, hour (0-23), minute, title",
        RecipeId.NAVIGATE to "the way, route or directions to a place. slots: destination",
        RecipeId.BLUETOOTH_AUDIO to "Bluetooth earphones or headphones do not connect or give no sound",
        RecipeId.WIFI_OFF to "Wi-Fi does not work or does not connect",
        RecipeId.MIC_BLOCKED to "the microphone does not work in an app, people cannot hear them on a call. slots: app",
        RecipeId.CAMERA_BLOCKED to "the camera does not work or is black in an app. slots: app",
        RecipeId.ROTATE_STUCK to "the screen does not turn sideways, or keeps turning. slots: want (\"rotate\" or \"still\")",
        RecipeId.KEYBOARD_LANGUAGE to "the keyboard types in the wrong language. slots: lang (\"te\", \"hi\" or \"en\")",
        RecipeId.TIMER to "start a countdown timer. slots: minutes, seconds",
        RecipeId.REMINDER to "remind them once of something that is not a medicine, at a time. slots: what, day, hour (0-23), minute",
        RecipeId.OPEN_APP to "only open an app by its name, nothing more. slots: app",
        RecipeId.CALL_FAMILY to "call a family member or a person by name (the phone opens with the number; they press call). slots: relation (son, daughter, wife, husband, brother, sister, grandson, granddaughter, mother, father), name",
        RecipeId.CALENDAR_TODAY to "read out what is on the calendar today or tomorrow. slots: day (TODAY or TOMORROW)",
    )

    val SYSTEM: String = buildString {
        append("You help an elderly person in India with their Android phone. They speak Telugu, Hindi or English, sometimes mixed. ")
        append("Read their request and name the one task below that fits. Answer only with JSON: ")
        append("{\"recipe\": NAME or \"NONE\", \"slots\": {...}, \"confidence\": 0 to 1}. ")
        append("Use NONE when no task fits, when the request asks for money, payments, messages to send, passwords or codes, or when you are unsure. ")
        append("Never invent a task. Slots are optional; leave out what was not said. ")
        append("When the recipe is NONE and the person asked a question you can answer in words (how to do something on the phone, what something means, a general question), ")
        append("put a short, kind answer in \"reply\": one or two simple sentences, in the language they used. ")
        append("Leave reply out when a task fits, and when the request is about money, payments, a bank, an OTP, PIN or password, or a link; never write a link or phone number. ")
        append("day is one of MONDAY TUESDAY WEDNESDAY THURSDAY FRIDAY SATURDAY SUNDAY TODAY TOMORROW. Tasks:\n")
        for ((id, line) in RECIPES) append(id.name).append(": ").append(line).append('\n')
    }

    /** JSON schema for LiteRT-LM's constrained decoding (ResponseFormat.json). */
    val SCHEMA: String = buildString {
        append("{\"type\":\"object\",\"properties\":{")
        append("\"recipe\":{\"type\":\"string\",\"enum\":[")
        append((RECIPES.keys.map { it.name } + "NONE").joinToString(",") { "\"$it\"" })
        append("]},")
        append("\"slots\":{\"type\":\"object\",\"properties\":{")
        append(listOf("app", "day", "title", "label", "destination", "repeat", "what", "relation", "name", "lang", "want")
            .joinToString(",") { "\"$it\":{\"type\":\"string\"}" })
        append(",\"minutes\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":1440},\"seconds\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":3600}")
        append(",\"hour\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":23},\"minute\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":59}")
        append("},\"additionalProperties\":false},")
        append("\"confidence\":{\"type\":\"number\",\"minimum\":0,\"maximum\":1},")
        append("\"reply\":{\"type\":\"string\"}")
        append("},\"required\":[\"recipe\",\"confidence\"],\"additionalProperties\":false}")
    }
}

/**
 * What the model's reply said, after checking. `recipe` null means NONE.
 * `answer` is the short spoken answer a NONE reply may carry, already passed
 * through [app.bharosa.core.flow.FreeAnswer.check]; null when absent or refused.
 */
data class ModelReply(val recipe: RecipeId?, val slots: Map<String, String>, val confidence: Double, val dropped: List<String>, val answer: String? = null)

object GemmaReply {
    /** Below this the model's answer is ignored and the keyword matcher decides. */
    const val MIN_CONFIDENCE = 0.6
    private const val MAX_TEXT = 40
    /** Recipes whose "app" slot is an AppBook name, not a package (MIC_BLOCKED, CAMERA_BLOCKED, OPEN_APP). */
    private val BOOK_APP = setOf(RecipeId.MIC_BLOCKED, RecipeId.CAMERA_BLOCKED, RecipeId.OPEN_APP)
    private val DAYS = setOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY", "TODAY", "TOMORROW")

    /** Slots each recipe may take from the model. Anything else is dropped. */
    private val ALLOWED: Map<RecipeId, Set<String>> = mapOf(
        RecipeId.APP_NOTIFICATIONS to setOf("app"),
        RecipeId.MESSAGES_LATE to setOf("app"),
        RecipeId.SET_ALARM to setOf("hour", "minute", "repeat", "label"),
        RecipeId.CALENDAR_ADD to setOf("day", "hour", "minute", "title"),
        RecipeId.NAVIGATE to setOf("destination"),
        RecipeId.MIC_BLOCKED to setOf("app"),
        RecipeId.CAMERA_BLOCKED to setOf("app"),
        RecipeId.OPEN_APP to setOf("app"),
        RecipeId.ROTATE_STUCK to setOf("want"),
        RecipeId.KEYBOARD_LANGUAGE to setOf("lang"),
        RecipeId.TIMER to setOf("minutes", "seconds"),
        RecipeId.REMINDER to setOf("what", "day", "hour", "minute"),
        RecipeId.CALL_FAMILY to setOf("relation", "name"),
        RecipeId.CALENDAR_TODAY to setOf("day"),
    )

    /** Letters, marks and digits of any script, spaces, and . ' -; nothing that could be a link or a command. */
    private fun cleanText(v: Any?): String? {
        val s = (v as? String)?.trim() ?: return null
        if (s.isEmpty() || s.length > MAX_TEXT) return null
        if (s.contains("://") || s.contains("www.")) return null
        if (!s.all { it.isLetterOrDigit() || it == ' ' || it == '.' || it == '\'' || it == '-' || Character.getType(it) == Character.NON_SPACING_MARK.toInt() || Character.getType(it) == Character.COMBINING_SPACING_MARK.toInt() }) return null
        return s.replace(Regex("\\s+"), " ")
    }

    private fun int(v: Any?, max: Int): Int? {
        val d = when (v) { is Double -> v; is String -> v.trim().toDoubleOrNull(); else -> null } ?: return null
        if (d != Math.floor(d) || d < 0 || d > max) return null
        return d.toInt()
    }

    /** Parses and checks one reply. Null when it is not a JSON object with a known recipe name or NONE. */
    fun parse(raw: String?): ModelReply? {
        if (raw.isNullOrBlank()) return null
        val o = (runCatching { Json.parse(raw.trim()) }.getOrNull() as? Map<*, *>) ?: Json.firstObject(raw) ?: return null
        val name = (o["recipe"] as? String)?.trim()?.uppercase() ?: return null
        val conf = (o["confidence"] as? Double)?.coerceIn(0.0, 1.0) ?: 0.0
        if (name == "NONE") return ModelReply(null, emptyMap(), conf, emptyList(), app.bharosa.core.flow.FreeAnswer.check(o["reply"] as? String))
        val id = GemmaPrompt.RECIPES.keys.firstOrNull { it.name == name } ?: return null
        val given = (o["slots"] as? Map<*, *>) ?: emptyMap<Any, Any>()
        val allowed = ALLOWED[id] ?: emptySet()
        val out = LinkedHashMap<String, String>()
        val dropped = mutableListOf<String>()
        for ((k, v) in given) {
            val key = k as? String ?: continue
            val ok: String? = if (key !in allowed) null else when (key) {
                "hour" -> int(v, 23)?.toString()
                "minutes" -> int(v, 1440)?.toString()
                "seconds" -> int(v, 3600)?.toString()
                "want" -> (v as? String)?.trim()?.lowercase()?.takeIf { it == "rotate" || it == "still" }
                "lang" -> (v as? String)?.trim()?.lowercase()?.take(2)?.takeIf { it in setOf("te", "hi", "en") }
                "relation" -> (v as? String)?.trim()?.lowercase()?.takeIf { r -> app.bharosa.core.match.MoreWords.relations.any { it.first == r } }
                "minute" -> int(v, 59)?.toString()
                "day" -> (v as? String)?.trim()?.uppercase()?.takeIf { it in DAYS }
                "repeat" -> (v as? String)?.trim()?.lowercase()?.takeIf { it == "daily" }
                "app" -> if (id in BOOK_APP) cleanText(v)?.let { app.bharosa.core.drive.AppBook.byName(it)?.name }
                    else cleanText(v)?.let { Matcher.appPackage(it) }
                else -> cleanText(v)
            }
            if (ok == null) dropped += key else out[if (key == "app" && id !in BOOK_APP) "package" else key] = ok
        }
        if ("minute" in out && "hour" !in out) { out.remove("minute"); dropped += "minute" }
        return ModelReply(id, out, conf, dropped)
    }
}

/**
 * Ladder rung 1. `answer` returns the model's raw reply for a sentence, or
 * null when the model is not loaded, timed out or failed; the app runs the
 * model off the main thread and hands the reply in through this function.
 *
 * Rules that keep the tested keyword matcher in charge where it is strong:
 * - a sentence with a "don't" (Matcher.read refused) or two requests goes to
 *   the keywords, which handle both and are tested on tests/requests.csv;
 * - when the keywords also found one recipe and the model names another,
 *   the model is ignored (the keywords' pick wins on the next rung);
 * - NONE, a low confidence, or a reply that is not valid JSON is no answer.
 * When both agree, the keywords' slots stay and the model only adds the
 * slots they missed.
 */
class ModelPicker(private val answer: (String) -> String?) : MultiPicker {
    override val rung = Rung.MODEL

    /** Why the last sentence got no model answer, for the readout. */
    @Volatile var lastNote: String = ""; private set

    override fun pick(text: String): Pick? {
        val kw = Matcher.read(text)
        if (kw.refused.isNotEmpty()) return none("has a 'don't': keywords decide")
        if (kw.matches.size > 1) return none("two requests: keywords decide")
        val raw = answer(text) ?: return none("$GEMMA gave no reply")
        val r = GemmaReply.parse(raw) ?: return none("$GEMMA reply was not a known task")
        val id = r.recipe ?: return none("$GEMMA said NONE")
        if (r.confidence < GemmaReply.MIN_CONFIDENCE) return none("$GEMMA unsure (${"%.2f".format(r.confidence)})")
        val k = kw.matches.singleOrNull()
        if (k != null && k.recipe != id) return none("$GEMMA said $id, keywords said ${k.recipe}: keywords decide")
        val slots = LinkedHashMap<String, String>()
        k?.slots?.let { slots.putAll(it) }
        for ((key, v) in r.slots) if (key !in slots) slots[key] = v
        lastNote = ""
        return Pick(id, slots, rung, r.confidence,
            listOfNotNull("$GEMMA picked $id (${"%.2f".format(r.confidence)})",
                if (k != null) "keywords agree" else "keywords found nothing",
                r.dropped.takeIf { it.isNotEmpty() }?.let { "dropped slots: ${it.joinToString()}" }))
    }

    override fun pickAll(text: String): List<Pick> = listOfNotNull(pick(text))

    private fun none(why: String): Pick? { lastNote = why; return null }

    private companion object { val GEMMA get() = ModelLabel.now }
}
