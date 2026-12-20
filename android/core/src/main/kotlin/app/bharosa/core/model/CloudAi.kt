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

    /** The endpoint's caps (api/ai.mjs MAX_SYSTEM, MAX_USER, MAX_TOKENS): over them it answers 413 and nothing is asked. */
    const val MAX_SYSTEM = 8000
    const val MAX_USER = 8000
    const val MAX_TOKENS = 512

    private fun str(s: String) = Step.jsonString(s)

    /** [s] cut to [max] chars without splitting an emoji (a surrogate pair). */
    internal fun cut(s: String, max: Int): String {
        if (s.length <= max) return s
        val end = if (Character.isHighSurrogate(s[max - 1])) max - 1 else max
        return s.substring(0, end)
    }

    /**
     * The request body for the endpoint; [imageBase64] is a downscaled JPEG or null.
     * A long page (a busy chat list) is cut to the endpoint's cap: the page comes last
     * in every prompt, so the task and the history stay whole (review 20 Dec: a page of
     * 8000+ characters got HTTP 413 and the step task stopped with no answer).
     */
    fun request(system: String, user: String, schema: String?, maxTokens: Int, imageBase64: String? = null): String = buildString {
        append("{\"system\":").append(str(cut(system, MAX_SYSTEM)))
        append(",\"user\":").append(str(cut(user, MAX_USER)))
        if (schema != null) append(",\"schema\":").append(str(schema))
        append(",\"maxTokens\":").append(maxTokens.coerceIn(16, MAX_TOKENS))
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

/**
 * How the last cloud AI call went, from any part of the app (the screen, the
 * accessibility service's step task and screen tour, the camera, setup), for the
 * Settings line "Cloud AI: last call OK / failed: <reason>" and the log.
 */
object CloudHealth {
    @Volatile var ok: Boolean? = null; private set
    @Volatile var reason: String = ""; private set
    @Volatile var atMs: Long = 0L; private set
    @Volatile var calls: Int = 0; private set

    fun succeeded(ms: Double, nowMs: Long) { ok = true; reason = "${"%.0f".format(java.util.Locale.US, ms)} ms"; atMs = nowMs; calls++ }
    fun failed(why: String, nowMs: Long) { ok = false; reason = why; atMs = nowMs; calls++ }

    /** One line for Settings: "Cloud AI: no call yet", "Cloud AI: last call OK (850 ms)", "Cloud AI: last call failed: no internet". */
    fun line(): String = when (ok) {
        null -> "Cloud AI: no call yet"
        true -> "Cloud AI: last call OK ($reason)"
        false -> "Cloud AI: last call failed: $reason"
    }

    /** Plain words for a failure the phone's network layer threw (by the exception's class name). */
    fun why(exceptionName: String, message: String? = null): String = when (exceptionName) {
        "UnknownHostException" -> "no internet (the server's name could not be looked up)"
        "ConnectException", "NoRouteToHostException" -> "no internet (could not connect)"
        "SocketTimeoutException" -> "no answer in time (slow or no internet)"
        "SSLHandshakeException", "SSLException", "SSLPeerUnverifiedException", "CertPathValidatorException" -> "secure connection failed ($exceptionName)"
        "SecurityException" -> "the app may not use the internet (permission missing)"
        else -> exceptionName + (message?.take(80)?.let { ": $it" } ?: "")
    }

    /**
     * Said when a cloud AI call failed, instead of "I didn't understand" or silence, so
     * the person knows it was the internet, not them. The reason is in Settings and the log.
     * Hindi and Telugu need a native check.
     */
    val DOWN = app.bharosa.core.flow.Words(
        "I couldn't reach the cloud AI just now. Please check the internet and try again.",
        "अभी क्लाउड AI से जुड़ नहीं पाया। कृपया इंटरनेट देखिए और फिर से कोशिश कीजिए।",
        "ఇప్పుడు క్లౌడ్ AI కి కనెక్ట్ కాలేకపోయాను. దయచేసి ఇంటర్నెట్ చూసి మళ్ళీ ప్రయత్నించండి.",
    )

    internal fun reset() { ok = null; reason = ""; atMs = 0L; calls = 0 }
}

/** The name of the model answering now, for readout lines; the app sets it when it picks an engine. */
object ModelLabel {
    @Volatile var now: String = GemmaPrompt.MODEL
}
