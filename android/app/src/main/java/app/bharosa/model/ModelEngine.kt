package app.bharosa.model

import android.content.Context

/**
 * The on-phone model behind ladder rung 1 (core/model/Gemma.kt). The
 * Gradle build includes GemmaEngine (LiteRT-LM from Google's Maven); the
 * cloud fallback APK (tools/apk-nosdk) cannot fetch LiteRT-LM, leaves that
 * one file out, and runs keywords only. So the app finds the engine by name
 * and works the same without it.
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

    companion object {
        /** The engine MainActivity loaded, shared with the accessibility service (same process). */
        @Volatile var shared: ModelEngine? = null

        fun create(ctx: Context): ModelEngine? = try {
            Class.forName("app.bharosa.model.GemmaEngine").getConstructor(Context::class.java).newInstance(ctx) as ModelEngine
        } catch (_: ReflectiveOperationException) { null } catch (_: LinkageError) { null }
    }
}
