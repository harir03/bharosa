package app.bharosa.model

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference

/**
 * The parts of LiteRT-LM's C API (liblitert-lm.so from the release zip
 * litert_lm_c_api-1.2.0, LiteRT-LM v0.21.0) that NativeGemmaEngine calls,
 * mapped with JNA. Every signature is copied from include/engine.h,
 * include/conversation.h and include/error_reporter.h of that zip:
 * functions return LiteRtLmStatusCode (an int, 0 = ok) and hand back new
 * objects through a pointer out-parameter; each object has its own _delete.
 * Handles are not thread-safe (engine.h, "Threading model"), so the engine
 * serialises every call. C bool is passed as a JNA Boolean (an int in a
 * register, of which the callee reads the low byte). Strings go in and come
 * out as UTF-8 ([load]), for Hindi and Telugu.
 */
@Suppress("FunctionName")
interface LiteRtLm : Library {
    // error_reporter.h, engine.h: version and errors
    fun litert_lm_get_api_version(major: IntByReference, minor: IntByReference, patch: IntByReference): Int
    fun litert_lm_get_last_error_message(): Pointer?
    fun litert_lm_clear_last_error()
    fun litert_lm_set_min_log_level(level: Int): Int

    // engine.h: settings and engine
    fun litert_lm_engine_settings_create(modelPath: String, backend: String?, visionBackend: String?, audioBackend: String?, out: PointerByReference): Int
    /** The engine takes ownership of [fd] and closes it (engine.h); pass a detached descriptor. */
    fun litert_lm_engine_settings_create_from_raw_file_descriptor(fd: Int, backend: String?, visionBackend: String?, audioBackend: String?, out: PointerByReference): Int
    fun litert_lm_engine_settings_set_max_num_images(settings: Pointer, maxNumImages: Int): Int
    fun litert_lm_engine_settings_set_cache_dir(settings: Pointer, cacheDir: String): Int
    fun litert_lm_engine_settings_delete(settings: Pointer?)
    fun litert_lm_engine_create(settings: Pointer, out: PointerByReference): Int
    fun litert_lm_engine_delete(engine: Pointer?)

    // engine.h: sampling and the per-session limit
    fun litert_lm_sampler_params_create(type: Int, out: PointerByReference): Int
    fun litert_lm_sampler_params_delete(params: Pointer?)
    fun litert_lm_session_config_create(out: PointerByReference): Int
    fun litert_lm_session_config_set_max_output_tokens(config: Pointer, maxOutputTokens: Int): Int
    fun litert_lm_session_config_set_sampler_params(config: Pointer, params: Pointer): Int
    fun litert_lm_session_config_delete(config: Pointer?)

    // conversation.h
    fun litert_lm_conversation_config_create(out: PointerByReference): Int
    fun litert_lm_conversation_config_set_session_config(config: Pointer, sessionConfig: Pointer): Int
    fun litert_lm_conversation_config_set_messages(config: Pointer, messagesJson: String): Int
    fun litert_lm_conversation_config_set_enable_constrained_decoding(config: Pointer, enable: Boolean): Int
    fun litert_lm_conversation_config_delete(config: Pointer?)
    fun litert_lm_conversation_optional_args_create(out: PointerByReference): Int
    fun litert_lm_conversation_optional_args_set_max_output_tokens(args: Pointer, maxOutputTokens: Int): Int
    fun litert_lm_conversation_optional_args_set_constraint(args: Pointer, constraintType: Int, constraint: String): Int
    fun litert_lm_conversation_optional_args_delete(args: Pointer?)
    fun litert_lm_conversation_create(engine: Pointer, config: Pointer?, out: PointerByReference): Int
    fun litert_lm_conversation_delete(conversation: Pointer?)
    fun litert_lm_conversation_send_message(conversation: Pointer, messageJson: String, extraContext: String?, optionalArgs: Pointer?, out: PointerByReference): Int
    fun litert_lm_json_response_get_string(response: Pointer, out: PointerByReference): Int
    fun litert_lm_json_response_delete(response: Pointer?)

    companion object {
        /** liblitert-lm.so, as packed by tools/apk-nosdk/build.sh under lib/arm64-v8a. */
        const val LIB = "litert-lm"

        /** Loads the library through JNA (libjnidispatch.so beside it). Throws UnsatisfiedLinkError when either is missing. */
        fun load(): LiteRtLm {
            runCatching { System.loadLibrary(LIB) }   // into the app's namespace first, so JNA's dlopen by name finds it
            return Native.load(LIB, LiteRtLm::class.java, mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"))
        }
    }
}

/** The library's thread-local last error (error_reporter.h), or null. */
internal fun LiteRtLm.lastError(): String? = runCatching { litert_lm_get_last_error_message()?.getString(0, "UTF-8") }.getOrNull()
