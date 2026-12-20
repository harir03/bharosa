package app.bharosa.access

import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import app.bharosa.core.access.pick
import app.bharosa.core.check.ScreenVerdict
import app.bharosa.core.overlay.CheckViews
import app.bharosa.core.overlay.OverlayCards
import app.bharosa.core.overlay.OverlayWords
import app.bharosa.core.overlay.Paper
import app.bharosa.core.overlay.SheetView
import app.bharosa.core.overlay.Who
import app.bharosa.core.trusted.AskRecord
import app.bharosa.core.trusted.Relation
import app.bharosa.core.trusted.ScreenPicture
import app.bharosa.core.trusted.TrustedMessage
import app.bharosa.trusted.AskTrusted
import app.bharosa.trusted.TrustedStore

/**
 * The check sheet over another app (UI draft 4, frames 05 to 09): the app
 * dims, a paper sheet rises from the bottom with the Bharosa header and a
 * small Close box. Tapping the dimmed app closes it. One window, drawn by
 * the accessibility service. Phone-only, untested.
 */
internal class CheckSheet(private val svc: BharosaAccess) {
    private val paper = PaperPaint(svc)
    private val win = OverWindow(svc)
    private val d = svc.resources.displayMetrics.density
    private var root: FrameLayout? = null
    private var cardView: PaperCardView? = null
    private var last: Pair<SheetView, (String) -> Unit>? = null
    private var away = false
    /** Called when the person closes the sheet (Close, or a tap on the dimmed app). */
    var onClosed: () -> Unit = {}

    val shown get() = win.shown || away

    fun show(v: SheetView, onButton: (String) -> Unit) {
        last = v to onButton
        away = false
        val close = OverlayWords.CLOSE.pick(BharosaAccess.lang)
        val bottom = win.bottomInset() / (d * paperScale(svc))
        val build = { w: Float -> OverlayCards.sheet(paper, w, v, close, bottom) }
        val cv = cardView ?: PaperCardView(svc, paper, build).also {
            cardView = it
            it.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        cv.update(build)
        cv.onHit = { id -> if (id == OverlayCards.ID_CLOSE) closed() else onButton(id) }
        val r = root ?: FrameLayout(svc).apply {
            setBackgroundColor(Paper.SCRIM)
            isClickable = true
            setOnClickListener { closed() }
            addView(cv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        }.also { root = it }
        val scr = win.screen()
        win.show(r, 0, 0, touchable = true, w = scr.width(), h = scr.height())
    }

    /** Off the screen for a screenshot; [back] puts the same sheet back. */
    fun away() { if (win.shown) { win.hide(); root = null; cardView = null; away = true } }
    fun back() { if (away) last?.let { (v, b) -> show(v, b) } }

    private fun closed() { hide(); onClosed() }

    /** Called once the sheet has gone (closed, answered or replaced by Bharosa's own screen). */
    var onHidden: () -> Unit = {}

    fun hide() {
        val was = shown
        win.hide(); root = null; cardView = null; last = null; away = false
        if (was) onHidden()
    }
}

/**
 * "Is this a scam?" asked over another app (the side-key sheet): Bharosa
 * reads the screen there and answers in [CheckSheet], instead of switching
 * to its own screen. The asks to a trusted person go through
 * trusted/AskTrusted as from the app: Bharosa opens WhatsApp or messages
 * with the message ready, after a yes on "Send Ravi this screen?"; the
 * person presses Send. Block only explains how (Bharosa never presses it);
 * Call only opens the dialer. Phone-only, untested.
 */
internal class OverAppCheck(private val svc: BharosaAccess) {
    val sheet = CheckSheet(svc)
    private var verdict: ScreenVerdict? = null
    private var heard: String? = null
    /** The trusted person offered last, for "Someone else". */
    private var offered = -1
    private val lang get() = BharosaAccess.lang

    private fun store() = TrustedStore(svc)
    private fun relation(r: String) = runCatching { Relation.valueOf(r) }.getOrNull()?.takeIf { it != Relation.OTHER }?.say?.get(lang)
    private fun who(i: Int): Who? = store().load().people.getOrNull(i)?.let { Who(it.name, relation(it.relation.name)) }

    /** 05: the question heard, "Reading this screen". */
    fun reading(heard: String?) {
        this.heard = heard; verdict = null; offered = -1
        // Closed while reading: the check stops and nothing comes back over the app.
        sheet.onClosed = { if (verdict == null) svc.stopScreenCheck() }
        sheet.show(CheckViews.reading(heard, lang)) { }
    }

    /** 06 or 07: the verdict, said aloud once. */
    fun show(v: ScreenVerdict) {
        verdict = v
        showVerdict()
        svc.speak(v.say.get(lang))
    }

    private fun showVerdict() {
        val v = verdict ?: return
        sheet.show(CheckViews.verdict(v, who(0), lang), ::press)
    }

    private fun press(id: String) {
        val v = verdict ?: return
        when (id) {
            CheckViews.READ -> svc.speak(v.say.get(lang))
            CheckViews.ASK -> offer(0)
            CheckViews.ELSE -> store().load().after(offered.coerceAtLeast(0))?.let { offer(it) } ?: nobody()
            CheckViews.BLOCK -> { sheet.hide(); svc.howToBlock(null) }
        }
    }

    /** 08: "Send Ravi this screen?" for the person at [i]. */
    private fun offer(i: Int) {
        val v = verdict ?: return
        val w = who(i) ?: return nobody()
        offered = i
        val ask = CheckViews.sendAsk(w, heard, v.picture != null, lang)
        sheet.show(ask) { id -> if (id == CheckViews.YES) send(i) else showVerdict() }
        svc.speak(ask.headline)
    }

    /** The yes: the message opens in WhatsApp or messages for the person to send. */
    private fun send(i: Int) {
        val v = verdict ?: return
        val p = store().load().people.getOrNull(i) ?: return nobody()
        val now = System.currentTimeMillis()
        val shot = v.picture?.let { ScreenPicture.Kept(it, now) }
        val what: AskTrusted.What = when {
            !CheckViews.isAiView(v) && v.text != null -> AskTrusted.What.Text(v.text!!, v.scam, now, shot)
            shot != null -> AskTrusted.What.Photo(null, v.labels, now, shot)
            v.text != null -> AskTrusted.What.Text(v.text!!, v.scam, now, null)
            else -> return svc.speak(v.say.get(lang))
        }
        val asker = AskTrusted(svc).also { it.checkedPkg = v.pkg }
        when (val o = asker.open(p, i, what, lang)) {
            is AskTrusted.Outcome.Opened -> { sheet.hide(); svc.speak(o.say) }
            is AskTrusted.Outcome.PickContact -> { svc.speak(o.say); sheet.hide(); svc.backToBharosa() }
            is AskTrusted.Outcome.Failed -> svc.speak(o.say)
        }
    }

    /** Nobody (else) on the list: Bharosa opens, where a person is picked from contacts. */
    private fun nobody() { svc.speak(TrustedMessage.nobody(lang)); sheet.hide(); svc.backToBharosa() }

    /** 09: the trusted person's reply over whatever is in front. */
    fun reply(r: AskRecord, words: String) {
        val w = Who(r.name, relation(r.relation))
        val time = android.text.format.DateFormat.getTimeFormat(svc).format(java.util.Date(r.atMillis))
        sheet.show(CheckViews.reply(w, time, words, lang)) { id ->
            when (id) {
                CheckViews.BLOCK_NUMBER -> { sheet.hide(); svc.howToBlock(r.pkg.takeIf { it.isNotBlank() }) }
                // Only the dialer opens, with the number in it; the person presses Call.
                CheckViews.CALL -> {
                    sheet.hide()
                    try { svc.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(r.digits))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: RuntimeException) { }
                }
            }
        }
    }
}
