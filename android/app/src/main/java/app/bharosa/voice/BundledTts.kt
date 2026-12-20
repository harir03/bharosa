package app.bharosa.voice

/**
 * STUB (voice/vfix): the offline voices packed inside the APK. The real file (voice/vbundle)
 * replaces this one at merge with the same API; here nothing is packed, so every place that
 * speaks falls back to the phone's own TextToSpeech.
 */
object BundledVoices {
    data class Bundled(val id: String, val lang: String /* "en","hi","te" */, val label: String, val female: Boolean)

    fun all(): List<Bundled> = listOf(
        Bundled("bundled_en", "en", "Bharosa voice", true),
        Bundled("bundled_hi", "hi", "Bharosa voice", true),
        Bundled("bundled_te", "te", "Bharosa voice", true),
    )

    fun forLang(lang: String): List<Bundled> = all().filter { it.lang == lang.trim().lowercase().take(2) }

    @Suppress("UNUSED_PARAMETER")
    fun available(ctx: android.content.Context, id: String): Boolean = false
}

@Suppress("UNUSED_PARAMETER")
class BundledTts(ctx: android.content.Context) {
    fun speak(id: String, text: String, speed: Float = 1f, onDone: () -> Unit = {}): Boolean = false
    fun sample(id: String, onDone: () -> Unit = {}): Boolean = false
    fun stop() {}
    val speaking: Boolean get() = false
    fun release() {}
}
