package app.bharosa.model

import android.content.Context
import app.bharosa.core.model.CloudAi
import app.bharosa.core.model.CloudHealth
import app.bharosa.core.model.GemmaPrompt
import java.net.HttpURLConnection
import java.net.URL

/**
 * The cloud AI engine (core/model/CloudAi): the same prompts the on-phone
 * Gemma gets, posted to Bharosa's own endpoint, which asks Google Gemini.
 * Labelled everywhere as using the internet. Blocking: call off the main thread.
 */
class CloudEngine(@Suppress("unused") private val ctx: Context) : ModelEngine {
    @Volatile override var status: String = "cloud AI, not checked yet"; private set
    override val ready: Boolean get() = true
    override val sees: Boolean get() = true
    @Volatile override var lastRate: app.bharosa.core.model.TokenRate? = null; private set

    /** Nothing to load; the first request shows whether the network and the endpoint answer. */
    override fun load(): Boolean { status = "cloud AI on (uses the internet)"; return true }

    override fun ask(text: String): String? = askWith(GemmaPrompt.SYSTEM, text, GemmaPrompt.SCHEMA, GemmaPrompt.MAX_OUTPUT_TOKENS)

    override fun askWith(system: String, user: String, schema: String, maxTokens: Int): String? =
        post(CloudAi.request(system, user, schema, maxTokens))

    override fun askImage(system: String, user: String, jpeg: ByteArray, maxTokens: Int): String? =
        post(CloudAi.request(system, user, null, maxTokens, android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP)))

    private fun post(body: String): String? {
        val t0 = System.nanoTime()
        val c = try { URL(CloudAi.ENDPOINT).openConnection() as HttpURLConnection } catch (e: Exception) { return fail(CloudHealth.why(e.javaClass.simpleName, e.message)) }
        // Counted before it connects, so the readout's "network calls" and the log never say less than was tried.
        app.bharosa.core.flow.NetCalls.sent()
        return try {
            c.requestMethod = "POST"
            c.connectTimeout = 6_000
            c.readTimeout = (CloudAi.WAIT_MS - 1_000).toInt()
            c.doOutput = true
            c.setRequestProperty("content-type", "application/json; charset=utf-8")
            c.setRequestProperty(CloudAi.APP_HEADER, CloudAi.APP_VALUE)
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            val ms = (System.nanoTime() - t0) / 1e6
            if (code !in 200..299) return fail(CloudAi.error(code, text))
            val reply = CloudAi.reply(text) ?: return fail("empty reply (HTTP $code)")
            status = "cloud AI replied in ${"%.0f".format(ms)} ms (internet)"
            CloudHealth.succeeded(ms, System.currentTimeMillis())
            // A count when the endpoint sends one, else the estimate; the time includes the network.
            lastRate = app.bharosa.core.model.TokenRate.of(reply, ms, "${CloudAi.NAME}, includes network time",
                app.bharosa.core.model.TokenCount.reported(text), System.currentTimeMillis())
            reply
        } catch (e: Exception) {
            fail(CloudHealth.why(e.javaClass.simpleName, e.message))
        } finally { c.disconnect() }
    }

    /** Every failure is kept, with its reason, for Settings and the log ("Cloud AI: last call failed: …"). */
    private fun fail(why: String): String? {
        status = "cloud AI failed: $why"
        CloudHealth.failed(why, System.currentTimeMillis())
        android.util.Log.w("Bharosa", "cloud AI failed: $why")
        return null
    }

    override fun close() {}

    companion object {
        private const val PREFS = "model"
        private const val KEY = "cloud_ai"
        /** On by default (Hari, 20 Dec); the model screen turns it off. */
        fun enabled(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)
        fun setEnabled(ctx: Context, on: Boolean) { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply() }
    }
}
