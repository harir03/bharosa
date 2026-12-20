package app.bharosa.access

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.view.Display
import app.bharosa.core.access.Guard
import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ImageOpinion
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.check.ScamPrompt
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenBlock
import app.bharosa.core.check.ScreenImagePrompt
import app.bharosa.core.check.ScreenJudge
import app.bharosa.core.check.ScreenVerdict
import app.bharosa.model.CloudEngine
import app.bharosa.model.ModelEngine
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * "Is this real?" / "Is this a scam?" on the screen of any app
 * (core/check/ScreenJudge decides; this class gathers what it needs):
 * - the screen's visible words (access/Snapshot, ScamCheck.textOf: never
 *   typed text, never a screen with a password or PIN field);
 * - a screenshot (AccessibilityService.takeScreenshot, Android 11+), only
 *   when a model that can see is available, or the screen may go to a trusted
 *   person (core ScreenPicture.mayAttach), and the Guard allows the screen
 *   (no OTP, PIN, card or password on it, not a payment or bank app). Bharosa's
 *   own marks are taken down first. It stays in memory, is downscaled to a
 *   JPEG for the model and dropped after;
 * - the model: the on-phone Gemma when it is loaded and can see. The cloud
 *   AI only gets the screenshot when [allowCloudImage] is true (off unless
 *   the caller turns it on), and never the screen's words, as with the
 *   existing scam check. Its answer can only add a warning.
 * The verdict comes back on the main thread for a sheet. Phone-only, untested.
 */
internal class ScreenCheck(
    private val svc: BharosaAccess,
    private val ask: ScreenAsk,
    private val allowCloudImage: Boolean,
    private val onVerdict: (ScreenVerdict) -> Unit,
) {
    companion object {
        private const val MODEL_WAIT_MS = 12_000L
        private const val MAX_SIDE = 1024
        private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "bharosa-screen-check").apply { isDaemon = true } }
    }

    @Volatile private var over = false

    fun stop() { over = true }

    private fun deliver(v: ScreenVerdict) {
        if (over) return
        over = true
        svc.main.post { onVerdict(v) }
    }

    /**
     * The app could not be brought back: check the words read from it when
     * the floating mic was tapped ([BharosaAccess.frontWords]), with no picture.
     */
    fun runWords(pkg: String, text: String?, privateScreen: Boolean) {
        when {
            privateScreen -> deliver(ScreenJudge.blocked(pkg, ask, ScreenBlock.PRIVATE_SCREEN))
            text == null -> deliver(ScreenJudge.blocked(pkg, ask, ScreenBlock.NOTHING_ON_IT))
            else -> { val m = ModelEngine.current(svc); finish(pkg, text, null, m != null && m !is CloudEngine && m.ready, m) }
        }
    }

    /** Check the screen in [snap] (the app to check is in front now). */
    fun run(snap: Snap) {
        val screen = snap.screen
        val pkg = screen.pkg
        if (pkg.isEmpty() || pkg == svc.packageName || pkg in Guard.BLOCKED_PACKAGES || screen.locked || !screen.screenOn) {
            deliver(ScreenJudge.blocked(pkg, ask, ScreenBlock.NO_APP)); return
        }
        val text = ScamCheck.textOf(screen)
        val label = try { svc.packageManager.getApplicationLabel(svc.packageManager.getApplicationInfo(pkg, 0)).toString() } catch (_: Exception) { null }
        val m = ModelEngine.current(svc)
        val local = m != null && m !is CloudEngine && m.ready
        val sees = m != null && m.ready && m.sees && (m !is CloudEngine || allowCloudImage)
        val refusal = Guard.refuse(screen)
        val money = app.bharosa.core.explain.ExplainTour.moneyApp(pkg, label)
        // 20 Dec: the screenshot may also go to a trusted person with the message, but only from a
        // screen that can hold no code, card, account or password (core ScreenPicture.mayAttach).
        val attach = app.bharosa.core.trusted.ScreenPicture.mayAttach(refusal, money, text)
        val shoot = (sees || attach) && Build.VERSION.SDK_INT >= 30 && refusal == null && !money
        if (text == null && !shoot) {
            val pwd = screen.nodes.any { it.visible && (it.password || Guard.sensitiveInput(it.inputType)) }
            deliver(ScreenJudge.blocked(pkg, ask, if (pwd) ScreenBlock.PRIVATE_SCREEN else ScreenBlock.NOTHING_ON_IT)); return
        }
        if (!shoot) { finish(pkg, text, null, local, m); return }
        svc.hideMarksForShot()
        svc.main.postDelayed({ shot { bmp -> svc.showMarksAfterShot(); finish(pkg, text, bmp, local, m, look = sees, keep = attach) } }, 120)
    }

    private fun shot(done: (Bitmap?) -> Unit) {
        if (Build.VERSION.SDK_INT < 30) { done(null); return }
        try {
            svc.takeScreenshot(Display.DEFAULT_DISPLAY, svc.mainExecutor, object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(r: AccessibilityService.ScreenshotResult) {
                    val hb = r.hardwareBuffer
                    val bmp = try {
                        Bitmap.wrapHardwareBuffer(hb, r.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                    } catch (_: RuntimeException) { null } finally { try { hb.close() } catch (_: RuntimeException) { } }
                    done(bmp)
                }
                override fun onFailure(errorCode: Int) { done(null) }
            })
        } catch (_: RuntimeException) { done(null) }
    }

    private fun jpeg(b: Bitmap): ByteArray {
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(b.width, b.height))
        val small = if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt(), (b.height * scale).toInt(), true) else b
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (small !== b) small.recycle()
        return out.toByteArray()
    }

    /** [look]: the model may look at the screenshot; [keep]: it may go to a trusted person (ScreenVerdict.picture). */
    private fun finish(pkg: String, text: String?, bmp: Bitmap?, local: Boolean, m: ModelEngine?, look: Boolean = true, keep: Boolean = false) {
        if (over) { bmp?.recycle(); return }
        val name = ModelEngine.label(m)
        worker.execute {
            var image: ByteArray? = null
            try { if (bmp != null) image = jpeg(bmp) } catch (_: RuntimeException) { } finally { bmp?.recycle() }
            // The screenshot is a fresh picture: it never carries AI labels, and AiCheck says so.
            val labels = image?.takeIf { look }?.let { AiCheck.check(it) }
            val asks = mutableListOf<Future<*>>()
            var textModel: ScamCheck.Verdict? = null
            var opinion: ImageOpinion? = null
            val pool = Executors.newFixedThreadPool(2) { r -> Thread(r).apply { isDaemon = true } }
            try {
                if (text != null && local && ask != ScreenAsk.AI_IMAGE && m != null) asks += pool.submit {
                    textModel = ScamPrompt.parse(m.askWith(ScamPrompt.SYSTEM, ScamPrompt.user(text), ScamPrompt.SCHEMA, ScamPrompt.MAX_OUTPUT_TOKENS))
                }
                val img = image?.takeIf { look }
                if (img != null && m != null) asks += pool.submit {
                    opinion = ScreenImagePrompt.parse(m.askImage(ScreenImagePrompt.SYSTEM, ScreenImagePrompt.user(ask), img, ScreenImagePrompt.MAX_OUTPUT_TOKENS))
                }
                val deadline = SystemClock.elapsedRealtime() + MODEL_WAIT_MS
                for (f in asks) try { f.get((deadline - SystemClock.elapsedRealtime()).coerceAtLeast(1), TimeUnit.MILLISECONDS) } catch (_: Exception) { f.cancel(true) }
            } finally { pool.shutdownNow() }
            deliver(ScreenJudge.judge(pkg, ask, text, labels, opinion, if (opinion != null) name else null, textModel)
                .copy(picture = image?.takeIf { keep }))
        }
    }
}
