package app.bharosa.setup

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import app.bharosa.access.BharosaAccess
import app.bharosa.core.access.GuideWant
import app.bharosa.core.access.pick
import app.bharosa.core.fix.Tri
import app.bharosa.core.setup.OnboardingPlan
import app.bharosa.core.setup.Perm
import app.bharosa.core.setup.PermissionGuides
import app.bharosa.core.setup.PlanCmd
import app.bharosa.core.setup.PlanKind
import app.bharosa.core.setup.PlanStep
import app.bharosa.core.setup.SetupItems
import app.bharosa.core.setup.SetupWords
import app.bharosa.core.setup.StepView
import app.bharosa.core.setup.Turn
import java.io.File

/**
 * Drives the cursor-guided onboarding (core/setup/OnboardingPlan) for any
 * screen: the new UI shows [StepView]s and calls the button methods; this
 * class opens the pages, arms the cursor, speaks each step, polls Android
 * for the permission and moves on by itself, and runs the downloads.
 *
 * Wiring (an Activity):
 * ```
 * val ob = OnboardingController(this, "te", speak = { voiceOut.say(lang, it) },
 *     show = { view, items -> render(view, items) }, finish = { goHome() })
 * ob.start()                       // in onCreate
 * ob.resume()                      // in onResume
 * ob.permissionResult(requestCode) // in onRequestPermissionsResult
 * ob.destroy()                     // in onDestroy
 * buttons: ob.language("hi"), ob.primary(), ob.again(), ob.skip(), ob.back(), ob.retry(id)
 * ```
 * The caption to show is [StepView.caption] in the chosen language
 * (Tri.pick); the downloads list is [SetupItems] with [SetupWords].
 *
 * Accessibility, before the cursor can work: the picture guide is spoken in
 * Bharosa first (StepView.picture: find Bharosa, tap it, turn it on), then the
 * accessibility list opens on every Android version (the one-service page is
 * a system API apps can't open; PermissionPages.accessibility asks Settings to
 * highlight Bharosa's row, phone-only), with [SettingsHint] over it when "display over other apps" is
 * already allowed; the moment the service binds, Bharosa comes back to the
 * front by itself. Every later page or dialog gets the real cursor (the
 * service's GuideJob on the exact control). A runtime permission Android no
 * longer asks for ("don't ask again") goes to App info with the cursor on
 * Permissions, the permission and Allow. Phone-only, untested.
 */
class OnboardingController(
    private val activity: Activity,
    /** "te", "hi" or "en": what every line is shown and spoken in. */
    lang: String,
    /** Speaks one line in [lang] (the screen's own voice). */
    private val speak: (String) -> Unit,
    /** Called on the main thread after every change: what to draw now. Items are null before the downloads step. */
    private val show: (StepView, SetupItems?) -> Unit,
    /** Start was pressed on the last step. */
    private val finish: () -> Unit,
    /** The Gemma file finished downloading: load the on-phone model from it. */
    private val onModelFile: (File) -> Unit = {},
    startAt: PlanStep = PlanStep.LANGUAGE,
) {
    companion object {
        /** Request codes for the runtime permission dialogs (one per permission). */
        const val REQ_BASE = 640
        private const val PREFS = "onboarding"
        fun requestCode(p: Perm) = REQ_BASE + p.ordinal
    }

    var lang: String = lang
        private set
    private val appName: String = try { activity.applicationInfo.loadLabel(activity.packageManager).toString() } catch (_: RuntimeException) { "Bharosa" }
    val plan = OnboardingPlan(appName, startAt)
    private val main = Handler(Looper.getMainLooper())
    private val hint = SettingsHint(activity)
    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var setup: SetupRunner? = null
    private var destroyed = false
    /** A permission came on while Bharosa was away, before the service could bring it back. */
    private var bringBackPending = false
    private var lastView: StepView? = null

    private val poller = object : Runnable {
        override fun run() {
            if (destroyed) return
            val s = plan.current
            if (s.perm != null) plan.poll(PhoneProbe.read(activity)).let { if (it.cmds.isNotEmpty()) apply(it) }
            if (bringBackPending && BharosaAccess.bringBack()) bringBackPending = false
            main.postDelayed(this, 800)
        }
    }

    private fun Tri.say() = speak(pick(lang))

    fun start() {
        BharosaAccess.lang = lang.take(2)
        // The moment the person turns the service on, come back here by itself.
        BharosaAccess.onBound = {
            if (!destroyed && plan.current == PlanStep.ACCESSIBILITY) {
                BharosaAccess.bringBack()
                apply(plan.poll(PhoneProbe.read(activity)))
            }
        }
        apply(plan.begin(PhoneProbe.read(activity)))
        main.removeCallbacks(poller)
        main.postDelayed(poller, 800)
    }

    /** Step 1: the language picked ("te", "hi", "en"). */
    fun language(tag: String) {
        lang = tag.take(2)
        BharosaAccess.lang = lang
        apply(plan.languageChosen(PhoneProbe.read(activity)))
    }

    fun primary() = apply(plan.primary(PhoneProbe.read(activity)))
    fun again() = apply(plan.again(PhoneProbe.read(activity)))
    fun skip() = apply(plan.skip(PhoneProbe.read(activity)))
    fun back() = apply(plan.back(PhoneProbe.read(activity)))

    /** Try one download again (from the downloads list). */
    fun retry(id: app.bharosa.core.setup.SetupId) { setup?.retry(id) }

    /** From onResume: the person may be back from Settings or a voice page. */
    fun resume() {
        if (destroyed) return
        hint.hide()
        setup?.resume()
        apply(plan.returned(PhoneProbe.read(activity)))
    }

    /** From onRequestPermissionsResult. */
    fun permissionResult(requestCode: Int) {
        if (requestCode < REQ_BASE || requestCode >= REQ_BASE + Perm.entries.size) return
        apply(plan.returned(PhoneProbe.read(activity)))
    }

    fun destroy() {
        destroyed = true
        main.removeCallbacksAndMessages(null)
        hint.hide()
        BharosaAccess.stopGuide()
        if (BharosaAccess.onBound != null) BharosaAccess.onBound = null
        setup?.destroy(); setup = null
    }

    // ---- doing what the plan says --------------------------------------------------

    private fun apply(t: Turn) {
        if (destroyed) return
        for (c in t.cmds) when (c) {
            is PlanCmd.Say -> c.words.say()
            is PlanCmd.Open -> open(c)
            PlanCmd.StopGuide -> { hint.hide(); BharosaAccess.stopGuide() }
            PlanCmd.BringBack -> if (!BharosaAccess.bringBack()) bringBackPending = true
            PlanCmd.StartDownloads -> startDownloads()
            PlanCmd.Finish -> { main.removeCallbacks(poller); finish() }
        }
        if (t.view.step == PlanStep.DOWNLOADS && setup == null) prepareDownloads()
        lastView = t.view
        show(t.view, setup?.items)
    }

    private fun open(c: PlanCmd.Open) {
        val perm = c.step.perm ?: return
        when (c.step.kind) {
            PlanKind.ACCESS_FIRST -> {
                val page = if (c.appInfo) PermissionPages.appInfo(activity) else PermissionPages.accessibility(activity, c.highlight)
                PermissionPages.open(activity, page, PermissionPages.fallbacks(activity, perm))
                if (c.hint) main.postDelayed({
                    val v = plan.view(PhoneProbe.read(activity))
                    hint.show(v.caption.pick(lang), app.bharosa.core.overlay.OverlayWords.STEP_OF.pick(lang).format(v.number, v.total))
                }, 600)
            }
            PlanKind.DIALOG -> askRuntime(perm, c.guide)
            else -> {
                c.guide?.let { arm(it) }
                val opened = PermissionPages.open(activity, PermissionPages.page(activity, perm), emptyList())
                if (opened == null) {
                    // This build has no direct page: App info, with the battery path guided when it is the battery step.
                    if (perm == Perm.BATTERY && c.guide != null) arm(PermissionGuides.batteryAppInfo(appName))
                    PermissionPages.open(activity, null, PermissionPages.fallbacks(activity, perm))
                }
            }
        }
    }

    private fun arm(want: GuideWant) { BharosaAccess.lang = lang; BharosaAccess.guide(want) }

    /**
     * Ask Android in place, with the cursor on the dialog's Allow. Once the
     * person has refused with "don't ask again", Android shows no dialog, so
     * App info opens with the cursor on Permissions > the permission > Allow.
     */
    private fun askRuntime(p: Perm, guide: GuideWant?) {
        val name = PhoneProbe.runtime(p) ?: return
        val key = "asked_" + p.name
        val askedBefore = prefs.getBoolean(key, false)
        if (askedBefore && !activity.shouldShowRequestPermissionRationale(name)) {
            if (guide != null) arm(PermissionGuides.appInfo(p))
            PermissionPages.open(activity, PermissionPages.appInfo(activity), emptyList())
            return
        }
        prefs.edit().putBoolean(key, true).apply()
        guide?.let { arm(it) }
        activity.requestPermissions(arrayOf(name), requestCode(p))
    }

    // ---- downloads ---------------------------------------------------------------------

    private fun prepareDownloads() {
        setup = SetupRunner(activity, onChange = { items ->
            if (destroyed) return@SetupRunner
            lastView?.let { show(it, items) }
            if (items.settled && plan.current == PlanStep.DOWNLOADS && plan.downloadsStarted) {
                apply(plan.downloadsSettled(PhoneProbe.read(activity), SetupWords.settledSay(items)))
            }
        }, onModelFile = onModelFile).also { it.check() }
    }

    private fun startDownloads() {
        if (setup == null) prepareDownloads()
        setup?.start()
    }
}
