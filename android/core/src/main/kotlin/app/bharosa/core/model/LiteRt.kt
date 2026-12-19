package app.bharosa.core.model

import app.bharosa.core.Step

/**
 * The pure parts of the native Gemma engine (app/model/NativeGemmaEngine.kt),
 * which calls LiteRT-LM's C API (litert_lm_c_api 1.2.0, LiteRT-LM v0.21.0,
 * headers include/engine.h and include/conversation.h) instead of the Kotlin
 * AAR the Gradle build uses. Kept here so they are tested on any JVM.
 *
 * The C API speaks JSON: a message is {"role": ..., "content": [parts]} with
 * text parts {"type":"text","text":...} and image parts
 * {"type":"image","blob":<base64>}; the reply of
 * litert_lm_conversation_send_message is one such message plus
 * "finish_reason" and "executor_stats" (conversation.h, send_message).
 */
object LiteRtMessages {
    private fun text(t: String) = "{\"type\":\"text\",\"text\":" + Step.jsonString(t) + "}"

    /** One user turn with text only. */
    fun user(t: String): String = "{\"role\":\"user\",\"content\":[" + text(t) + "]}"

    /** One user turn: the photo first, then the question (the order the Kotlin engine sends them in). */
    fun userWithImage(t: String, jpegBase64: String): String =
        "{\"role\":\"user\",\"content\":[{\"type\":\"image\",\"blob\":" + Step.jsonString(jpegBase64) + "}," + text(t) + "]}"

    /** The system instruction as the conversation's initial messages (a JSON array, for litert_lm_conversation_config_set_messages). */
    fun systemPreface(t: String): String = "[{\"role\":\"system\",\"content\":[" + text(t) + "]}]"

    /** When the preface is refused: the instruction goes in front of the user's words in the same turn. */
    fun inline(system: String, user: String): String = system.trim() + "\n\n" + user

    /**
     * The model's words from a reply message: the text parts of "content"
     * joined, or "content" itself when it is a plain string. Null for a reply
     * with no text or that is not JSON.
     */
    fun replyText(json: String?): String? {
        if (json.isNullOrBlank()) return null
        val o = runCatching { Json.parse(json, maxDepth = 32) }.getOrNull() as? Map<*, *> ?: return null
        val c = o["content"] ?: (o["message"] as? Map<*, *>)?.get("content")
        val out = when (c) {
            is String -> c
            is List<*> -> c.mapNotNull { p -> (p as? Map<*, *>)?.takeIf { it["type"] == null || it["type"] == "text" }?.get("text") as? String }.joinToString("")
            else -> null
        }
        return out?.takeIf { it.isNotBlank() }
    }
}

/** LiteRtLmStatusCode (error_reporter.h) as words, for the status line. */
object LiteRtStatus {
    const val OK = 0
    private val NAMES = listOf("Ok", "Cancelled", "Unknown", "InvalidArgument", "DeadlineExceeded", "NotFound",
        "AlreadyExists", "PermissionDenied", "ResourceExhausted", "FailedPrecondition", "Aborted", "OutOfRange",
        "Unimplemented", "Internal", "Unavailable", "DataLoss", "Unauthenticated")
    fun name(code: Int): String = NAMES.getOrNull(code) ?: "status $code"

    /** "Internal: <first line of the library's message>", short enough for one readout line. */
    fun describe(code: Int, message: String?): String {
        val m = message?.lineSequence()?.firstOrNull()?.trim()?.take(140)
        return if (m.isNullOrEmpty()) name(code) else name(code) + ": " + m
    }

    /** The C API the headers in tools/apk-nosdk describe; the loaded library must be major 1, minor 2 or later. */
    fun compatible(major: Int, minor: Int) = major == 1 && minor >= 2
}

/** The order the engine tries backends in, the same as GemmaEngine: with the vision encoder first, then text only; GPU before CPU. */
object NativeGemmaPlan {
    data class Try(val backend: String, val vision: String?)
    val TRIES = listOf(Try("gpu", "gpu"), Try("cpu", "cpu"), Try("gpu", null), Try("cpu", null))
    const val GREEDY = 3                 // kLiteRtLmSamplerTypeGreedy (engine.h)
    const val CONSTRAINT_JSON_SCHEMA = 2 // kLiteRtLmConstraintTypeJsonSchema (conversation.h)
    const val LOG_WARNING = 3            // kLiteRtLmLogSeverityWarning
}

/**
 * The model file the person picked (Storage Access Framework, no storage
 * permission): a quick check of what they picked, and what the "Gemma model"
 * screen says. The app has no INTERNET permission, so the browser downloads
 * the file and Bharosa only reads it.
 */
object ModelFile {
    /** The Hugging Face page of the model (litert-community, Gemma 4 E2B, LiteRT-LM format). */
    const val PAGE = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm"

    /**
     * Below this the pick is not the model (a page, a half download). Only a
     * floor: the real file is many times larger; Bharosa never states its size.
     */
    const val MIN_BYTES = 200L * 1024 * 1024

    enum class Verdict { OK, WRONG_KIND, TOO_SMALL }

    fun check(name: String?, size: Long?): Verdict = when {
        name == null || !name.trim().lowercase().endsWith(".litertlm") -> Verdict.WRONG_KIND
        size != null && size in 0 until MIN_BYTES -> Verdict.TOO_SMALL
        else -> Verdict.OK
    }

    /**
     * The model packed into a "full" APK (tools/apk-nosdk/build.sh with a
     * model path, or the Gradle build with -Pfull): the .litertlm file stored
     * as lib/arm64-v8a/[BUNDLED_LIB], which the installer writes out as a
     * plain file in the app's nativeLibraryDir (extractNativeLibs="true").
     * The name must start with "lib" and end with ".so", or the installer
     * skips it (frameworks/base libs/androidfw/ApkParsing.cpp).
     */
    const val BUNDLED_LIB = "libgemma4e2b.so"

    /** Where the engine reads the model from, in the order it looks. */
    enum class Source { BUNDLED, PICKED, PUSHED, NONE }

    /**
     * The built-in model first (nothing to do for the person), then the file
     * they picked, then a file pushed with adb. A bundled file below
     * [MIN_BYTES] is not the model (a test build) and is passed over.
     */
    fun source(bundledBytes: Long?, picked: Boolean, pushed: Boolean): Source = when {
        bundledBytes != null && bundledBytes >= MIN_BYTES -> Source.BUNDLED
        picked -> Source.PICKED
        pushed -> Source.PUSHED
        else -> Source.NONE
    }

    /** What the model screen shows. */
    enum class State { NO_ENGINE, NO_FILE, PICKED, LOADING, READY, FAILED }

    fun state(engine: Boolean, picked: Boolean, loading: Boolean, ready: Boolean, failed: Boolean): State = when {
        !engine -> State.NO_ENGINE
        ready -> State.READY
        loading -> State.LOADING
        !picked -> State.NO_FILE
        failed -> State.FAILED
        else -> State.PICKED
    }
}
