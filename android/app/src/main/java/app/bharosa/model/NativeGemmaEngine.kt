package app.bharosa.model

import android.content.Context
import android.util.Base64
import app.bharosa.core.model.GemmaPrompt
import app.bharosa.core.model.LiteRtMessages
import app.bharosa.core.model.LiteRtStatus
import app.bharosa.core.model.NativeGemmaPlan
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import java.io.File

/**
 * Gemma 4 E2B through LiteRT-LM's C API (liblitert-lm.so, called with JNA:
 * LiteRtLm.kt), for the APK built without Google's Maven
 * (tools/apk-nosdk/build.sh), where the Kotlin AAR behind GemmaEngine can't
 * be fetched. Same behaviour as GemmaEngine: one fresh conversation per
 * request, greedy decoding, JSON constrained to the given schema, the same
 * prompts (GemmaPrompt, StepPrompt, ExplainTour, CameraPrompt), and backends
 * tried with the vision encoder first, GPU before CPU (NativeGemmaPlan).
 *
 * The model file: the one the person picked (PickedModel, a content URI),
 * handed to LiteRT-LM as a raw file descriptor
 * (litert_lm_engine_settings_create_from_raw_file_descriptor, which takes
 * ownership of the descriptor), so the multi-GB file is never copied; or a
 * file pushed with adb to PickedModel.pushed, by path.
 *
 * A backend that crashes the app while starting (a native crash can't be
 * caught) is skipped on the next start (PickedModel.skipped), so a bad GPU
 * driver can't make Bharosa crash on every open.
 *
 * Phone-only: nothing here has run on a phone yet. Whether the GPU backend
 * starts depends on the phone (the release zip ships no separate GPU
 * accelerator library); the CPU backend is the expected path, slower.
 */
class NativeGemmaEngine(private val ctx: Context) : ModelEngine {
    @Volatile override var status: String = "not loaded"; private set
    private val lock = Any()
    private val model = PickedModel(ctx)
    private var lib: LiteRtLm? = null
    @Volatile private var engine: Pointer? = null
    /** Kept until the engine is deleted: the C API does not say the engine no longer needs it. */
    private var settings: Pointer? = null
    @Volatile private var vision = false

    override val ready get() = engine != null
    override val sees get() = engine != null && vision

    override fun load(): Boolean { synchronized(lock) { return loadLocked() } }

    private fun loadLocked(): Boolean {
        if (engine != null) return true
        val l = lib ?: try {
            LiteRtLm.load().also { lib = it }
        } catch (t: Throwable) {
            status = "failed: LiteRT-LM library not loaded (${t.javaClass.simpleName})"
            return false
        }
        val (ma, mi, pa) = Triple(IntByReference(), IntByReference(), IntByReference())
        if (l.litert_lm_get_api_version(ma, mi, pa) != LiteRtStatus.OK || !LiteRtStatus.compatible(ma.value, mi.value)) {
            status = "failed: LiteRT-LM C API ${ma.value}.${mi.value}.${pa.value}, need 1.2 or later"
            return false
        }
        l.litert_lm_set_min_log_level(NativeGemmaPlan.LOG_WARNING)
        val pushed = model.pushed.takeIf { it.isFile }
        if (pushed == null && model.uri == null) { status = "no model file: pick it in the menu (Gemma model)"; return false }
        status = "loading"
        val skip = model.skipped()
        for (t in NativeGemmaPlan.TRIES) {
            val where = "${t.backend.uppercase()}${if (t.vision != null) " with vision" else ""}"
            val key = t.backend + "/" + (t.vision ?: "-")
            if (key in skip) { status = "failed: skipped $where, it stopped the app last time; pick the file again to retry"; continue }
            model.trying(key)
            try { if (start(l, t, pushed, where, ma.value, mi.value)) return true } finally { model.trying(null) }
            if (status.startsWith("failed: the picked")) return false
        }
        return false
    }

    /** One backend: settings, then the engine. True when it started; [status] says why not. */
    private fun start(l: LiteRtLm, t: NativeGemmaPlan.Try, pushed: File?, where: String, major: Int, minor: Int): Boolean {
        val out = PointerByReference()
        val rc = if (pushed != null) {
            l.litert_lm_engine_settings_create(pushed.path, t.backend, t.vision, null, out)
        } else {
            // A new descriptor each try: LiteRT-LM owns and closes the one it is given.
            val pfd = model.open() ?: run { status = "failed: the picked model file can't be opened; pick it again"; return false }
            l.litert_lm_engine_settings_create_from_raw_file_descriptor(pfd.detachFd(), t.backend, t.vision, null, out)
        }
        val s = out.value
        if (rc != LiteRtStatus.OK || s == null) { status = "failed on $where: ${LiteRtStatus.describe(rc, l.lastError())}"; return false }
        l.litert_lm_engine_settings_set_cache_dir(s, File(ctx.cacheDir, "litert").apply { mkdirs() }.path)
        if (t.vision != null) l.litert_lm_engine_settings_set_max_num_images(s, 1)
        val eo = PointerByReference()
        val rc2 = l.litert_lm_engine_create(s, eo)
        if (rc2 != LiteRtStatus.OK || eo.value == null) {
            status = "failed on $where: ${LiteRtStatus.describe(rc2, l.lastError())}"
            l.litert_lm_engine_settings_delete(s)
            return false
        }
        engine = eo.value; settings = s; vision = t.vision != null
        status = "ready (${t.backend.uppercase()}${if (vision) ", sees photos" else ", text only"}, C API $major.$minor)"
        return true
    }

    override fun ask(text: String): String? = askWith(GemmaPrompt.SYSTEM, text, GemmaPrompt.SCHEMA, GemmaPrompt.MAX_OUTPUT_TOKENS)

    override fun askWith(system: String, user: String, schema: String, maxTokens: Int): String? {
        val msg = { prefaced: Boolean -> LiteRtMessages.user(if (prefaced) user else LiteRtMessages.inline(system, user)) }
        return converse("ask", system, maxTokens, schema, msg) ?: if (sendFailed) converse("ask", system, maxTokens, null, msg) else null
    }

    override fun askImage(system: String, user: String, jpeg: ByteArray, maxTokens: Int): String? {
        if (!sees) return null
        val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        return converse("photo ask", system, maxTokens, null) { prefaced ->
            LiteRtMessages.userWithImage(if (prefaced) user else LiteRtMessages.inline(system, user), b64)
        }
    }

    /**
     * One fresh conversation: [system] as its first message, one user turn,
     * the reply's text. With a [schema] the reply is constrained to it; if
     * the library refuses that, the same request goes once more without the
     * constraint (the callers find the JSON in plain text too). Null on any failure.
     */
    private fun converse(what: String, system: String, maxTokens: Int, schema: String?, message: (prefaced: Boolean) -> String): String? {
        synchronized(lock) {
            sendFailed = false
            val t0 = System.nanoTime()
            val out = converseLocked(what, system, maxTokens, schema, message)
            if (out != null) lastRate = app.bharosa.core.model.TokenRate.of(out, (System.nanoTime() - t0) / 1e6,
                "${GemmaPrompt.MODEL} (on phone, C API)", atMillis = System.currentTimeMillis())
            return out
        }
    }

    /** The C API calls used here return the reply text only, so the token count is TokenCount's estimate. */
    @Volatile override var lastRate: app.bharosa.core.model.TokenRate? = null; private set

    /** The last converse() failed at send_message (so a retry without the constraint may help). */
    @Volatile private var sendFailed = false

    private fun converseLocked(what: String, system: String, maxTokens: Int, schema: String?, message: (prefaced: Boolean) -> String): String? {
        val l = lib ?: return null
        val e = engine ?: return null
        var sampler: Pointer? = null; var session: Pointer? = null; var cfg: Pointer? = null
        var args: Pointer? = null; var conv: Pointer? = null; var resp: Pointer? = null
        try {
            val o = PointerByReference()
            if (l.litert_lm_sampler_params_create(NativeGemmaPlan.GREEDY, o) == LiteRtStatus.OK) sampler = o.value
            if (l.litert_lm_session_config_create(o) == LiteRtStatus.OK) session = o.value
            session?.let { sc ->
                l.litert_lm_session_config_set_max_output_tokens(sc, maxTokens)
                sampler?.let { l.litert_lm_session_config_set_sampler_params(sc, it) }
            }
            val cc = l.litert_lm_conversation_config_create(o)
            if (cc != LiteRtStatus.OK || o.value == null) { status = "$what failed: ${LiteRtStatus.describe(cc, l.lastError())}"; return null }
            val c = o.value.also { cfg = it }
            session?.let { l.litert_lm_conversation_config_set_session_config(c, it) }
            val prefaced = l.litert_lm_conversation_config_set_messages(c, LiteRtMessages.systemPreface(system)) == LiteRtStatus.OK
            var constrained = schema != null && l.litert_lm_conversation_config_set_enable_constrained_decoding(c, true) == LiteRtStatus.OK
            var rc = l.litert_lm_conversation_create(e, c, o)
            if (rc != LiteRtStatus.OK && constrained) {
                l.litert_lm_conversation_config_set_enable_constrained_decoding(c, false); constrained = false
                rc = l.litert_lm_conversation_create(e, c, o)
            }
            if (rc != LiteRtStatus.OK || o.value == null) { status = "$what failed: ${LiteRtStatus.describe(rc, l.lastError())}"; return null }
            conv = o.value
            if (l.litert_lm_conversation_optional_args_create(o) == LiteRtStatus.OK) args = o.value
            args?.let { a ->
                l.litert_lm_conversation_optional_args_set_max_output_tokens(a, maxTokens)
                if (constrained && schema != null &&
                    l.litert_lm_conversation_optional_args_set_constraint(a, NativeGemmaPlan.CONSTRAINT_JSON_SCHEMA, schema) != LiteRtStatus.OK) constrained = false
            }
            val ro = PointerByReference()
            val sent = l.litert_lm_conversation_send_message(conv!!, message(prefaced), "{}", args, ro)
            if (sent != LiteRtStatus.OK || ro.value == null) {
                sendFailed = schema != null
                status = "$what failed: ${LiteRtStatus.describe(sent, l.lastError())}"
                return null
            }
            resp = ro.value
            val so = PointerByReference()
            if (l.litert_lm_json_response_get_string(resp!!, so) != LiteRtStatus.OK || so.value == null) { status = "$what failed: no reply text"; return null }
            return LiteRtMessages.replyText(so.value.getString(0, "UTF-8"))
        } catch (t: Throwable) {
            status = "$what failed: ${t.javaClass.simpleName}"
            return null
        } finally {
            resp?.let(l::litert_lm_json_response_delete)
            conv?.let(l::litert_lm_conversation_delete)
            args?.let(l::litert_lm_conversation_optional_args_delete)
            cfg?.let(l::litert_lm_conversation_config_delete)
            session?.let(l::litert_lm_session_config_delete)
            sampler?.let(l::litert_lm_sampler_params_delete)
        }
    }

    override fun close() {
        synchronized(lock) {
            val l = lib
            engine?.let { l?.litert_lm_engine_delete(it) }
            settings?.let { l?.litert_lm_engine_settings_delete(it) }
            engine = null; settings = null; vision = false; status = "not loaded"
        }
    }

    companion object {
        /** Both native libraries are in this APK (tools/apk-nosdk packs them; the Gradle build has neither). */
        fun present(ctx: Context): Boolean {
            val dir = ctx.applicationInfo.nativeLibraryDir ?: return false
            return File(dir, "lib" + LiteRtLm.LIB + ".so").isFile && File(dir, "libjnidispatch.so").isFile
        }
    }
}
