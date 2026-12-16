package app.bharosa

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.bharosa.core.Confirm
import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One screen: pick a language, tap the mic (or type), and watch the step
 * readout. Every stage writes a line to the readout and to steps.jsonl, so
 * a judge on the mirrored big screen sees what the phone understood and did.
 */
class MainActivity : Activity() {

    private var lang = Lang.TE
    private lateinit var ear: Ear
    private lateinit var mouth: Mouth
    private lateinit var readout: TextView
    private lateinit var status: TextView
    private lateinit var yesNo: LinearLayout
    private lateinit var typed: EditText
    private var awaiting: ((Confirm.Answer) -> Unit)? = null
    private val stepLog by lazy { File(filesDir, "steps.jsonl") }
    private val clock = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ear = Ear(this, ::line)
        mouth = Mouth(this, ::line)
        setContentView(buildUi())
        line("Bharosa ${packageManager.getPackageInfo(packageName, 0).versionName}. No internet permission. Log: ${stepLog.path}")
    }

    override fun onDestroy() {
        ear.stop(); mouth.shutdown()
        super.onDestroy()
    }

    // ---- the flow -------------------------------------------------------

    private fun heard(text: String?, source: String) {
        if (text.isNullOrBlank()) {
            say(Say("I didn't hear that. Please try again, or tap a problem below.",
                "मैंने सुना नहीं। फिर से बोलिए, या नीचे कोई समस्या दबाइए।",
                "నాకు వినిపించలేదు. మళ్ళీ చెప్పండి, లేదా కింద ఒక సమస్య నొక్కండి."))
            return
        }
        line("──── Heard ($source): \"$text\"")
        val heat = thermal()
        val t0 = System.nanoTime()
        val m = Matcher.match(text)
        val ms = (System.nanoTime() - t0) / 1_000_000.0
        // Ladder steps 1 and 2 (Qwen3 on the NPU, CPU fallback) arrive on day 3.
        val step = if (heat >= PowerManager.THERMAL_STATUS_SEVERE) "step 3 (phone hot, model skipped)" else "step 3 (no model loaded yet)"
        if (m == null) {
            line("Picked: nothing (keyword matcher, $step, %.1f ms)".format(ms))
            say(Say("I didn't understand. Please tap your problem below.",
                "मैं समझ नहीं पाया। नीचे अपनी समस्या दबाइए।",
                "నాకు అర్థం కాలేదు. కింద మీ సమస్య నొక్కండి."))
            return
        }
        line("Picked: ${m.recipe} ${m.slots} by keyword matcher, $step, %.1f ms; words ${m.matched}".format(ms))
        run(m.recipe, m.slots)
    }

    private fun run(id: RecipeId, slots: Map<String, String>) {
        val r = Recipes.all.getValue(id)
        val check = r.detect(this, slots)
        check.readout.forEach { line("Check: $it") }
        if (!r.needsYes) { doFix(r, slots); return }
        if (!check.fault) { say(check.say); return }
        line("Waiting for a spoken yes")
        say(check.say) {
            askYes { answer ->
                line("Answer: $answer")
                when (answer) {
                    Confirm.Answer.YES -> doFix(r, slots)
                    Confirm.Answer.NO -> say(Say("Okay, I won't change anything.", "ठीक है, मैं कुछ नहीं बदलूँगा।", "సరే, నేను ఏమీ మార్చను."))
                    Confirm.Answer.UNCLEAR -> say(Say("I'll leave it as it is. Ask me again when you're ready.",
                        "मैं इसे वैसे ही छोड़ रहा हूँ। जब चाहें फिर पूछिए।",
                        "అలాగే వదిలేస్తున్నాను. మీకు కావాలంటే మళ్ళీ అడగండి."))
                }
            }
        }
    }

    private fun doFix(r: Recipe, slots: Map<String, String>) {
        val t0 = System.currentTimeMillis()
        val out = try { r.fix(this, slots) } catch (e: RuntimeException) {
            Outcome(false, "Recipe crashed: ${e.javaClass.simpleName}: ${e.message}",
                Say("Something went wrong. Nothing was changed.", "कुछ गड़बड़ हुई। कुछ नहीं बदला गया।", "ఏదో తప్పు జరిగింది. ఏమీ మారలేదు."))
        }
        line((if (out.done) "Done: " else if (out.opened) "Opened page: " else "Not done: ") + out.readout + " (${System.currentTimeMillis() - t0} ms)")
        say(out.say)
    }

    /** Listens for haan / avunu / yes; the on-screen Yes and No buttons answer too. */
    private fun askYes(then: (Confirm.Answer) -> Unit) {
        awaiting = then
        yesNo.visibility = View.VISIBLE
        if (hasMic() && ear.available) {
            ear.listen(lang) { text ->
                if (awaiting == null) return@listen       // already answered by a tap
                line("Heard answer: \"${text ?: ""}\"")
                answer(Confirm.read(text ?: ""))
            }
        }
    }

    private fun answer(a: Confirm.Answer) {
        val cb = awaiting ?: return
        awaiting = null
        ear.stop()
        yesNo.visibility = View.GONE
        cb(a)
    }

    private fun say(s: Say, then: () -> Unit = {}) {
        val text = s.get(lang)
        if (text.isNotBlank()) line("Says: $text")
        mouth.say(lang, text, then)
    }

    private fun thermal(): Int {
        val s = getSystemService(PowerManager::class.java).currentThermalStatus
        status.text = "Language: ${lang.label}   ·   Heat: ${thermalName(s)}   ·   Offline"
        return s
    }

    private fun thermalName(s: Int) = when (s) {
        PowerManager.THERMAL_STATUS_NONE -> "normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "light"
        PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
        else -> "CRITICAL ($s)"
    }

    private fun line(text: String) {
        runOnUiThread {
            readout.append(clock.format(Date()) + "  " + text + "\n")
        }
        try {
            stepLog.appendText(JSONObject().put("t", System.currentTimeMillis()).put("lang", lang.tag).put("step", text).toString() + "\n")
        } catch (_: Exception) {
        }
    }

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun mic() {
        if (!hasMic()) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1); return }
        if (!ear.available) { line("No speech recognizer on this phone; type or tap instead"); return }
        ear.listen(lang) { heard(it, "voice") }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (hasMic()) mic() else line("Microphone permission refused; type or tap instead")
    }

    // ---- the screen -----------------------------------------------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun bigButton(text: String, color: Int, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 22f
        isAllCaps = false
        setBackgroundColor(color)
        setTextColor(Color.WHITE)
        setPadding(dp(12), dp(16), dp(12), dp(16))
        setOnClickListener { onClick() }
    }

    private fun buildUi(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(24))
        }
        col.addView(TextView(this).apply { text = "Bharosa"; textSize = 32f; setTypeface(typeface, Typeface.BOLD) })
        status = TextView(this).apply { textSize = 14f }
        col.addView(status)

        val langs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (l in Lang.entries) {
            langs.addView(Button(this).apply {
                text = l.label; textSize = 18f; isAllCaps = false
                setOnClickListener { lang = l; thermal(); line("Language: ${l.tag}") }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        col.addView(langs)

        col.addView(bigButton("🎤  మాట్లాడండి · बोलिए · Speak", Color.rgb(0, 105, 92)) { mic() },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(110)).apply { topMargin = dp(12) })

        val typeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        typed = EditText(this).apply {
            hint = "Or type what's wrong"; textSize = 18f; imeOptions = EditorInfo.IME_ACTION_GO; isSingleLine = true
            setOnEditorActionListener { _, _, _ -> go(); true }
        }
        typeRow.addView(typed, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        typeRow.addView(Button(this).apply { text = "Go"; setOnClickListener { go() } })
        col.addView(typeRow)

        yesNo = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; visibility = View.GONE }
        yesNo.addView(bigButton("అవును · हाँ · Yes", Color.rgb(46, 125, 50)) { answer(Confirm.Answer.YES) },
            LinearLayout.LayoutParams(0, dp(90), 1f).apply { rightMargin = dp(8) })
        yesNo.addView(bigButton("వద్దు · नहीं · No", Color.rgb(198, 40, 40)) { answer(Confirm.Answer.NO) },
            LinearLayout.LayoutParams(0, dp(90), 1f))
        col.addView(yesNo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        col.addView(TextView(this).apply { text = "Step readout"; textSize = 16f; setTypeface(typeface, Typeface.BOLD); setPadding(0, dp(16), 0, dp(4)) })
        readout = TextView(this).apply {
            typeface = Typeface.MONOSPACE; textSize = 12f
            setBackgroundColor(Color.rgb(20, 20, 20)); setTextColor(Color.rgb(170, 255, 170))
            setPadding(dp(8), dp(8), dp(8), dp(8)); setTextIsSelectable(true)
        }
        col.addView(readout)

        col.addView(TextView(this).apply { text = "Or tap your problem"; textSize = 16f; setTypeface(typeface, Typeface.BOLD); setPadding(0, dp(16), 0, dp(4)) })
        for ((id, label) in Recipes.labels) {
            col.addView(Button(this).apply {
                textSize = 18f; isAllCaps = false; gravity = Gravity.START or Gravity.CENTER_VERTICAL
                text = "${label.te}  ·  ${label.hi}  ·  ${label.en}"
                setOnClickListener {
                    line("──── Tapped: $id (ladder step 4, big-button list)")
                    run(id, if (id == RecipeId.SET_ALARM) mapOf("hour" to "6", "minute" to "0") else emptyMap())
                }
            })
        }
        thermal()
        return ScrollView(this).apply { addView(col) }
    }

    private fun go() {
        val t = typed.text.toString()
        typed.setText("")
        heard(t, "typed")
    }
}
