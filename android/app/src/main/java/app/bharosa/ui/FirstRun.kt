package app.bharosa.ui

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.bharosa.core.flow.Words
import app.bharosa.service

/**
 * First-run screen: the three permissions Bharosa needs, each with one plain
 * sentence of why in Telugu, Hindi and English, and a button that opens the
 * right page. Shown until the person taps Start; remembered in
 * SharedPreferences. Reopened from the Permissions button on the home screen.
 *
 * Phone-only, untested: the Settings pages differ between Android builds
 * (OriginOS included), and the look has not been checked on a screen.
 */
class FirstRun(private val activity: Activity, private val onDone: () -> Unit) {

    companion object {
        const val PREFS = "bharosa"
        const val KEY_DONE = "first_run_done"
        private const val KEY_MIC_ASKED = "mic_asked"
        const val REQ_MIC = 21

        fun done(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DONE, false)
        fun markDone(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply()

        fun hasMic(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        fun hasDndAccess(ctx: Context) = ctx.service<NotificationManager>().isNotificationPolicyAccessGranted
        fun canWriteSettings(ctx: Context) = Settings.System.canWrite(ctx)
    }

    class Item(val title: Words, val why: Words, val granted: () -> Boolean, val open: () -> Unit)

    val items: List<Item> = listOf(
        Item(
            Words("Microphone", "माइक्रोफ़ोन", "మైక్రోఫోన్"),
            Words(
                "So Bharosa can hear you. It listens only after you tap the big button, and nothing leaves the phone.",
                "ताकि भरोसा आपकी बात सुन सके। यह सिर्फ़ बड़ा बटन दबाने के बाद सुनता है, और कुछ भी फ़ोन से बाहर नहीं जाता।",  // needs native check
                "భరోసా మీ మాట వినడానికి. పెద్ద బటన్ నొక్కిన తర్వాతే వింటుంది, ఏదీ ఫోన్ నుండి బయటకు వెళ్ళదు.",              // needs native check
            ),
            { hasMic(activity) },
            ::openMic,
        ),
        Item(
            Words("Do Not Disturb access", "डू नॉट डिस्टर्ब की अनुमति", "డూ నాట్ డిస్టర్బ్ అనుమతి"),  // needs native check
            Words(
                "So Bharosa can turn off Do Not Disturb when calls or messages stop coming.",
                "ताकि कॉल या मैसेज न आएँ तो भरोसा 'डू नॉट डिस्टर्ब' बंद कर सके।",                   // needs native check
                "కాల్స్ లేదా మెసేజులు రాకపోతే భరోసా 'డూ నాట్ డిస్టర్బ్' ఆఫ్ చేయడానికి.",                  // needs native check
            ),
            { hasDndAccess(activity) },
            { open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
        ),
        Item(
            Words("Modify system settings", "सिस्टम सेटिंग बदलने की अनुमति", "సిస్టమ్ సెట్టింగ్‌లు మార్చే అనుమతి"),  // needs native check
            Words(
                "So Bharosa can make the letters bigger and the screen brighter when you ask.",
                "ताकि आपके कहने पर भरोसा अक्षर बड़े और स्क्रीन ज़्यादा रोशन कर सके।",               // needs native check
                "మీరు అడిగినప్పుడు భరోసా అక్షరాలు పెద్దవి, స్క్రీన్ ప్రకాశవంతంగా చేయడానికి.",             // needs native check
            ),
            { canWriteSettings(activity) },
            { open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + activity.packageName))) },
        ),
    )

    private val states = mutableListOf<TextView>()
    private val buttons = mutableListOf<Button>()

    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density).toInt()

    private fun open(i: Intent) {
        try { activity.startActivity(i) } catch (_: ActivityNotFoundException) {
            // Some builds hide the page; the app's own info page is the next best.
            appDetails()
        }
    }

    private fun appDetails() {
        try {
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + activity.packageName)))
        } catch (_: ActivityNotFoundException) { }
    }

    /**
     * The microphone is a runtime permission, so ask in place. Once the person
     * has refused with "don't ask again", Android shows no dialog, so open the
     * app's info page instead, where Permissions → Microphone lives.
     */
    private fun openMic() {
        if (hasMic(activity)) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val askedBefore = prefs.getBoolean(KEY_MIC_ASKED, false)
        if (askedBefore && !activity.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            appDetails()
        } else {
            prefs.edit().putBoolean(KEY_MIC_ASKED, true).apply()
            activity.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
        }
    }

    /** Call from onResume and after a permission result: the person may have just come back from Settings. */
    fun refresh() {
        for ((i, item) in items.withIndex()) {
            val ok = item.granted()
            states.getOrNull(i)?.apply {
                text = if (ok) "✓ అనుమతి ఉంది · अनुमति है · Allowed" else "✗ ఇంకా లేదు · अभी नहीं · Not yet"  // needs native check
                setTextColor(if (ok) Color.rgb(46, 125, 50) else Color.rgb(198, 40, 40))
            }
            buttons.getOrNull(i)?.isEnabled = !ok
        }
    }

    fun view(): View {
        states.clear(); buttons.clear()
        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(24))
        }
        col.addView(TextView(activity).apply { text = "Bharosa"; textSize = 32f; setTypeface(typeface, Typeface.BOLD) })
        col.addView(TextView(activity).apply {
            textSize = 18f
            text = "భరోసా పని చేయడానికి ఈ మూడు అనుమతులు కావాలి.\n" +   // needs native check
                "भरोसा को काम करने के लिए ये तीन अनुमतियाँ चाहिए।\n" +    // needs native check
                "Bharosa needs these three permissions to work."
            setPadding(0, dp(8), 0, dp(8))
        })
        for (item in items) {
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setBackgroundColor(Color.rgb(240, 244, 243))
            }
            card.addView(TextView(activity).apply {
                text = "${item.title.te}  ·  ${item.title.hi}  ·  ${item.title.en}"
                textSize = 20f; setTypeface(typeface, Typeface.BOLD)
            })
            for (line in listOf(item.why.te, item.why.hi, item.why.en)) {
                card.addView(TextView(activity).apply { text = line; textSize = 17f; setPadding(0, dp(4), 0, 0) })
            }
            val state = TextView(activity).apply { textSize = 16f; setPadding(0, dp(8), 0, dp(4)) }
            states += state
            card.addView(state)
            val b = Button(activity).apply {
                text = "అనుమతించు · अनुमति दें · Allow"   // needs native check
                textSize = 20f; isAllCaps = false
                setOnClickListener { item.open() }
            }
            buttons += b
            card.addView(b, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(72)))
            col.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        }
        col.addView(TextView(activity).apply {
            textSize = 15f
            text = "ఏదైనా వదిలేయవచ్చు; అవసరమైనప్పుడు భరోసా ఆ పేజీ తెరుస్తుంది.\n" +   // needs native check
                "आप कोई भी छोड़ सकते हैं; ज़रूरत पड़ने पर भरोसा वह पेज खोलेगा।\n" +   // needs native check
                "You can skip any of these; Bharosa then opens the page when it needs it."
            setPadding(0, dp(12), 0, 0)
        })
        col.addView(Button(activity).apply {
            text = "ప్రారంభించు · शुरू करें · Start"   // needs native check
            textSize = 22f; isAllCaps = false
            setBackgroundColor(Color.rgb(0, 105, 92)); setTextColor(Color.WHITE)
            setOnClickListener { markDone(activity); onDone() }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(90)).apply { topMargin = dp(16) })
        refresh()
        return ScrollView(activity).apply { addView(col) }
    }
}
