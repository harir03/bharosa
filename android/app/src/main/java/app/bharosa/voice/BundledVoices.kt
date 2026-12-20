package app.bharosa.voice

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/**
 * The voices packed inside the APK (offline neural voices run on the phone; nothing to install).
 * The model files come from the Gradle task `prepareBundledVoices` (app/build.gradle.kts), which
 * puts them in assets/voices/<model>/ together with one shared assets/voices/espeak-ng-data/.
 *
 * Telugu has no voice model of its own in the APK: the Telugu voices use the Hindi models and read
 * Telugu text rewritten into Devanagari letters (core TeluguScript). That gives clear Telugu words
 * with a Hindi accent.
 */
object BundledVoices {
    data class Bundled(
        val id: String,
        val lang: String,   // "en", "hi" or "te"
        val label: String,  // plain English, shown in the picker
        val female: Boolean,
    )

    /** Where a voice's files live, and whether its text is rewritten from Telugu script first. */
    internal data class Model(val dir: String, val teluguToDevanagari: Boolean = false)

    const val ASSET_ROOT = "voices"
    const val ESPEAK_DIR = "espeak-ng-data"

    private val voices = listOf(
        Bundled("bharosa-en-1", "en", "Bharosa voice 1", female = true),
        Bundled("bharosa-en-2", "en", "Bharosa voice 2", female = false),
        Bundled("bharosa-hi-1", "hi", "Bharosa voice 3", female = true),
        Bundled("bharosa-hi-2", "hi", "Bharosa voice 4", female = false),
        Bundled("bharosa-te-1", "te", "Bharosa voice 5", female = true),
        Bundled("bharosa-te-2", "te", "Bharosa voice 6", female = false),
    )

    // Folder names must match the voice table in app/build.gradle.kts.
    private val models = mapOf(
        "bharosa-en-1" to Model("en-f"),
        "bharosa-en-2" to Model("en-m"),
        "bharosa-hi-1" to Model("hi-f"),
        "bharosa-hi-2" to Model("hi-m"),
        "bharosa-te-1" to Model("hi-f", teluguToDevanagari = true),
        "bharosa-te-2" to Model("hi-m", teluguToDevanagari = true),
    )

    /** Every voice packed in the APK, English first. Static, no I/O. */
    fun all(): List<Bundled> = voices

    fun forLang(lang: String): List<Bundled> = voices.filter { it.lang == lang }

    fun byId(id: String): Bundled? = voices.firstOrNull { it.id == id }

    internal fun model(id: String): Model? = models[id]

    private val assetChecks = ConcurrentHashMap<String, Boolean>()

    /** True when the native libraries and this voice's files are in the APK (cheap check, no model load). */
    fun available(ctx: Context, id: String): Boolean {
        val m = models[id] ?: return false
        if (!Voices.nativeLibsPresent(ctx)) return false
        return assetChecks.getOrPut(m.dir) { assetsPresent(ctx, m.dir) }
    }

    private fun assetsPresent(ctx: Context, dir: String): Boolean = try {
        val files = ctx.assets.list("$ASSET_ROOT/$dir")?.toSet().orEmpty()
        val espeak = ctx.assets.list("$ASSET_ROOT/$ESPEAK_DIR")?.isNotEmpty() == true
        "model.onnx" in files && "tokens.txt" in files && espeak
    } catch (_: Throwable) {
        false
    }
}
