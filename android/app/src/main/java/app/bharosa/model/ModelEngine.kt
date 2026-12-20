package app.bharosa.model

import android.content.Context

/**
 * The on-phone model behind ladder rung 1 (core/model/Gemma.kt). The
 * Gradle build includes GemmaEngine (LiteRT-LM's Kotlin AAR from Google's
 * Maven). The cloud fallback APK (tools/apk-nosdk) cannot fetch that AAR and
 * leaves GemmaEngine out; it packs LiteRT-LM's C library and JNA instead and
 * runs NativeGemmaEngine. With neither (or no model file) the app runs on
 * keywords, the same as before. So the app finds the engine by name.
 */
interface ModelEngine {
    /** "not loaded", "no model file at …", "loading", "ready (GPU)", "failed: …". */
    val status: String
    val ready: Boolean
    /** Blocking, seconds: call off the main thread. */
    fun load(): Boolean
    /** Blocking: the model's raw reply for one sentence, or null on any failure. */
    fun ask(text: String): String?

    /**
     * Blocking: one reply to [user] under [system], constrained to [schema],
     * for the step runner (core/drive/StepPrompt). Null on any failure.
     */
    fun askWith(system: String, user: String, schema: String, maxTokens: Int): String? = null

    /** The loaded model can take a photo (its vision encoder started). False for text-only engines. */
    val sees: Boolean get() = false

    /**
     * Blocking: a plain-text reply to [user] about one photo ([jpeg], already
     * downscaled), under [system], at most [maxTokens]; for "point the camera
     * and tell me how to use this" (explain/CameraExplain). Null on any
     * failure or when the model cannot see.
     */
    fun askImage(system: String, user: String, jpeg: ByteArray, maxTokens: Int): String? = null

    fun close()

    /**
     * How fast the last reply came: output tokens per second (core/model/TokenRate),
     * estimated from the reply text where the engine reports no count. Null before any reply.
     */
    val lastRate: app.bharosa.core.model.TokenRate? get() = null

    companion object {
        /** The engine MainActivity loaded, shared with the accessibility service (same process). */
        @Volatile var shared: ModelEngine? = null

        /**
         * The on-phone model when its file is on the phone (GemmaEngine when it is
         * compiled in, else NativeGemmaEngine when its libraries are in the APK);
         * else the cloud AI when it is on (20 Dec, labelled, uses the internet);
         * else the on-phone engine waiting for a file, or null.
         */
        fun create(ctx: Context): ModelEngine? {
            val local = byName("app.bharosa.model.GemmaEngine", ctx)
                ?: if (NativeGemmaEngine.present(ctx)) byName("app.bharosa.model.NativeGemmaEngine", ctx) else null
            if (local != null && PickedModel(ctx).there) return local
            if (CloudEngine.enabled(ctx)) return CloudEngine(ctx)
            return local
        }

        /** Readout name of an engine: the on-phone Gemma, or the labelled cloud AI. */
        fun label(m: ModelEngine?): String = if (m is CloudEngine) app.bharosa.core.model.CloudAi.NAME else app.bharosa.core.model.GemmaPrompt.MODEL

        private fun byName(cls: String, ctx: Context): ModelEngine? = try {
            Class.forName(cls).getConstructor(Context::class.java).newInstance(ctx) as ModelEngine
        } catch (_: ReflectiveOperationException) { null } catch (_: LinkageError) { null }
    }
}
