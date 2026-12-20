package app.bharosa.core.model

import app.bharosa.core.Step

/**
 * Cloud AI (20 Dec, Hari chose "Add cloud, labelled"). When no model file is
 * on the phone, or the person turns it on, the same prompts the on-phone
 * Gemma would get go to Bharosa's own endpoint on its website, which asks
 * Google Gemini with a key kept on the server (never in the APK). The
 * answer goes through the same checks as Gemma's (GemmaReply, FreeAnswer,
 * StepPrompt), so a cloud reply can never pick a task outside the list.
 *
 * It is always labelled: the status line, the model screen and every
 * readout line name it as cloud AI that uses the internet, and the scam
 * check never sends the screen's words to it.
 */
object CloudAi {
    const val ENDPOINT = "https://bharosa-site.vercel.app/api/ai"
    const val APP_HEADER = "x-bharosa-app"
    const val APP_VALUE = "bharosa-android-1"
    /** Shown wherever the on-phone model's name would be. */
    const val NAME = "Gemini (cloud AI, uses the internet)"
    /** A cloud reply on a slow network takes longer than the phone's own model. */
    const val WAIT_MS = 12_000L

    private fun str(s: String) = Step.jsonString(s)

    /** The request body for the endpoint; [imageBase64] is a downscaled JPEG or null. */
    fun request(system: String, user: String, schema: String?, maxTokens: Int, imageBase64: String? = null): String = buildString {
        append("{\"system\":").append(str(system))
        append(",\"user\":").append(str(user))
        if (schema != null) append(",\"schema\":").append(str(schema))
        append(",\"maxTokens\":").append(maxTokens)
        if (imageBase64 != null) append(",\"image\":").append(str(imageBase64))
        append('}')
    }

    /** The model's text from the endpoint's answer, or null on an error answer. */
    fun reply(body: String?): String? {
        val o = (runCatching { Json.parse(body ?: return null) }.getOrNull() as? Map<*, *>) ?: return null
        return (o["text"] as? String)?.takeIf { it.isNotBlank() }
    }

    /** The endpoint's error, for the readout. */
    fun error(code: Int, body: String?): String {
        val e = (runCatching { Json.parse(body ?: "") }.getOrNull() as? Map<*, *>)?.get("error") as? String
        return "HTTP $code" + (e?.let { ": " + it.take(120) } ?: "")
    }
}

/** The name of the model answering now, for readout lines; the app sets it when it picks an engine. */
object ModelLabel {
    @Volatile var now: String = GemmaPrompt.MODEL
}
