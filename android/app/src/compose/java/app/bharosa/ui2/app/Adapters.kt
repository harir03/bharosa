package app.bharosa.ui2.app

import android.app.Activity
import android.content.Intent
import android.os.Handler
import android.os.Looper
import app.bharosa.Lang
import app.bharosa.Recipes
import app.bharosa.core.RecipeId
import app.bharosa.core.access.pick
import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenVerdict
import app.bharosa.core.fix.Tri
import app.bharosa.core.flow.ActivityLog
import app.bharosa.core.flow.Words
import app.bharosa.core.setup.ItemState
import app.bharosa.core.setup.PlanStep
import app.bharosa.core.setup.PlanWords
import app.bharosa.core.setup.SetupId
import app.bharosa.core.setup.SetupItem
import app.bharosa.core.setup.SetupItems
import app.bharosa.core.setup.SetupWords
import app.bharosa.core.setup.StepView
import app.bharosa.core.trusted.Relation
import app.bharosa.core.ui.CheckVerdict
import app.bharosa.core.ui.ScreenWords
import app.bharosa.core.ui.TrustedAsk
import app.bharosa.setup.PhoneProbe
import app.bharosa.trusted.AskTrusted
import app.bharosa.trusted.ContactPick
import app.bharosa.ui.FirstRun
import app.bharosa.ui2.contracts.ActivityFeed
import app.bharosa.ui2.contracts.AskResult
import app.bharosa.ui2.contracts.Channel
import app.bharosa.ui2.contracts.CheckOutcome
import app.bharosa.ui2.contracts.Checked
import app.bharosa.ui2.contracts.DownloadItem
import app.bharosa.ui2.contracts.DownloadState
import app.bharosa.ui2.contracts.FeedEntry
import app.bharosa.ui2.contracts.GuideCard
import app.bharosa.ui2.contracts.OnboardingController
import app.bharosa.ui2.contracts.PermissionItem
import app.bharosa.ui2.contracts.ScreenCheck
import app.bharosa.ui2.contracts.SetupStep
import app.bharosa.ui2.contracts.TrustedPeople
import app.bharosa.ui2.contracts.TrustedPerson
import app.bharosa.ui2.contracts.Unsubscribe
import java.io.File

/*
 * The new screens' contracts (ui2/contracts/Contracts.kt) over the full parts:
 * "What I did" over ui/ActivityFeed, guided setup over setup/OnboardingController
 * (cursor guide, SetupRunner downloads), trusted people over trusted/AskTrusted,
 * and the screen check over access/BharosaAccess.checkScreen. Phone-only, untested.
 */

/** Listeners for an adapter, called on the main thread. */
private class Listeners {
    private val all = mutableListOf<() -> Unit>()
    fun add(l: () -> Unit): Unsubscribe { all += l; return Unsubscribe { all -= l } }
    fun fire() = all.toList().forEach { it() }
}

private fun Tri.words() = Words(en, hi, te)

// ---- what I did ----------------------------------------------------------------------

/**
 * "What I did today" (ui/ActivityFeed over files/steps.jsonl): changes, pages
 * opened, warnings, refusals and messages prepared, newest first. Undo goes
 * through the flow's own undo (a change over 30 minutes old asks a yes first);
 * Open runs the recipe again, which asks a yes before it opens the page.
 * The log is read off the main thread; [entries] gives the last read.
 */
class FeedAdapter(file: File, canUndo: () -> Boolean, undo: () -> Unit, private val rerun: (RecipeId) -> Unit) : ActivityFeed {
    private val feed = app.bharosa.ui.ActivityFeed(file, canUndo, undo)
    private val listeners = Listeners()
    private val main = Handler(Looper.getMainLooper())
    private var rows: List<app.bharosa.ui.ActivityFeed.Row> = emptyList()
    private var shown: List<FeedEntry> = emptyList()

    private fun id(e: ActivityLog.Entry) = "${e.atMillis}:${e.kind}:${e.recipe}"

    override fun entries(limit: Int): List<FeedEntry> = shown.take(limit)

    override fun refresh() {
        feed.load(Lang.EN) { r ->
            rows = r
            shown = r.map { row ->
                val e = row.entry
                val label = e.recipe?.let { runCatching { RecipeId.valueOf(it) }.getOrNull() }?.let { Recipes.labels[it] }?.let { Words(it.en, it.hi, it.te) }
                FeedEntry(id(e), e.atMillis, ActivityLog.title(e, label), e.heard, ActivityLog.status(e),
                    changed = e.kind == ActivityLog.Kind.CHANGED && !e.undone, canUndo = row.canUndo, canOpen = row.canOpen)
            }
            listeners.fire()
        }
    }

    override fun undo(id: String) {
        val row = rows.firstOrNull { id(it.entry) == id } ?: return
        feed.undo(row)
        // The undo is written to the log on its own thread; read it again once it is there.
        main.postDelayed({ refresh() }, 600)
    }

    override fun open(id: String) {
        val row = rows.firstOrNull { id(it.entry) == id } ?: return
        feed.openTarget(row)?.let(rerun)
    }

    override fun observe(onChange: () -> Unit): Unsubscribe = listeners.add(onChange)
}

// ---- guided setup ----------------------------------------------------------------------

/**
 * Setup over the cursor-guided onboarding (setup/OnboardingController,
 * core/setup/OnboardingPlan). The permissions step walks the permissions one
 * by one: each is said and captioned, its page or dialog opens with the
 * pointer on the switch (once the accessibility service is on), and it moves
 * on by itself when Android reports it granted. The downloads step runs
 * setup/SetupRunner (the phone's own services fetch everything) with real
 * progress. The screen's own steps stay the frame; the guide moves the
 * screen on when it finishes a step by itself ([step]).
 */
class GuidedSetup(
    private val act: Activity,
    /** Shows and says one line (the session's caption and voice). */
    private val speak: (String) -> Unit,
    /** The Gemma file finished downloading. */
    private val onModelFile: (File) -> Unit,
) : OnboardingController {
    private val listeners = Listeners()
    private var ctl: app.bharosa.setup.OnboardingController? = null
    private var view: StepView? = null
    private var items: SetupItems? = null
    private var lang = "en"
    /** While true the guide's lines are not said (a start that is followed at once by a button press). */
    private var muted = false
    /** [guideOne]: the one step guided; the guide ends when it leaves it. */
    private var only: PlanStep? = null

    private fun stepOf(p: PlanStep): SetupStep = when {
        p == PlanStep.LANGUAGE -> SetupStep.LANGUAGE
        p.perm != null -> SetupStep.PERMISSIONS
        p == PlanStep.DOWNLOADS -> SetupStep.DOWNLOADS
        p == PlanStep.TRUSTED_PEOPLE -> SetupStep.TRUSTED
        else -> SetupStep.DONE
    }

    private fun begin(at: PlanStep, quiet: Boolean, one: PlanStep? = null) {
        end()
        only = one
        var made: app.bharosa.setup.OnboardingController? = null
        val c = app.bharosa.setup.OnboardingController(act, lang,
            speak = { line ->
                val o = only
                if (!muted && (o == null || made?.plan?.current == o)) speak(line)
            },
            show = { v, it -> made?.let { m -> shown(m, v, it) } },
            finish = {},
            onModelFile = onModelFile,
            startAt = at,
        )
        made = c
        ctl = c
        muted = quiet
        try { c.start() } finally { muted = false }
    }

    private fun shown(c: app.bharosa.setup.OnboardingController, v: StepView, it: SetupItems?) {
        if (c !== ctl) return
        view = v
        if (it != null) items = it
        val o = only
        if (o != null && v.step != o) {
            // One permission on its own: it came on (or was skipped); say so, and stop here.
            if (o.perm?.let { p -> PhoneProbe.granted(act, p) } == true) speak(PlanWords.granted(o).pick(lang))
            end()
        }
        listeners.fire()
    }

    private fun end() {
        ctl?.destroy()
        ctl = null
        view = null
        only = null
    }

    override fun permissions(): List<PermissionItem> {
        val p = PhoneProbe.read(act)
        return PlanStep.entries.filter { it.perm != null && it.perm !in p.unavailable }.map {
            PermissionItem(it.name, PlanWords.title(it).words(), PlanWords.why(it).words(), it.perm in p.granted, it.optional)
        }
    }

    override fun guide(key: String) {
        val step = runCatching { PlanStep.valueOf(key) }.getOrNull() ?: return
        val perm = step.perm ?: return
        if (PhoneProbe.granted(act, perm)) return
        val c = ctl
        if (c != null && only == null && c.plan.current == step) { c.primary(); return }
        // Straight to that step: its intro is not said; the page opens with its own line.
        begin(step, quiet = true)
        ctl?.primary()
    }

    override fun guideOne(key: String, langTag: String) {
        val step = runCatching { PlanStep.valueOf(key) }.getOrNull() ?: return
        val perm = step.perm ?: return
        if (PhoneProbe.granted(act, perm)) return
        lang = langTag.take(2)
        begin(step, quiet = true, one = step)
        ctl?.primary()
    }

    override fun enter(step: SetupStep, langTag: String) {
        lang = langTag.take(2)
        val now = ctl?.plan?.current?.let(::stepOf)
        if (only == null && now == step) { listeners.fire(); return }
        when (step) {
            SetupStep.PERMISSIONS -> {
                val p = PhoneProbe.read(act)
                val waiting = PlanStep.entries.firstOrNull { it.perm != null && it.perm !in p.granted && it.perm !in p.unavailable }
                if (waiting == null) { end(); speak(ScreenWords.ALL_ALLOWED.get(lang)) } else begin(waiting, quiet = false)
            }
            SetupStep.DOWNLOADS -> begin(PlanStep.DOWNLOADS, quiet = false)
            else -> end()
        }
        listeners.fire()
    }

    override fun step(): SetupStep? = if (only != null) null else ctl?.plan?.current?.let(::stepOf)

    override fun current(): GuideCard? {
        val v = view ?: return null
        if (ctl == null || only != null || (v.step.perm == null && v.step != PlanStep.DOWNLOADS)) return null
        return GuideCard(v.step.name, v.title.words(), v.caption.words(), v.primary?.words(), v.showAgain, v.showSkip, v.picture.map { it.words() })
    }

    override fun primary() { ctl?.primary() }
    override fun again() { ctl?.again() }
    override fun skip() { ctl?.skip() }

    override fun downloads(langTag: String): List<DownloadItem> {
        val list = items
        return SetupId.entries.map { id ->
            val i = list?.get(id) ?: SetupItem(id)
            val line = SetupWords.line(i).words()
            val state = when (i.state) {
                ItemState.UNKNOWN, ItemState.CHECKING, ItemState.WORKING -> DownloadState.RUNNING
                ItemState.NEEDED -> DownloadState.WAITING
                ItemState.READY, ItemState.DONE -> DownloadState.DONE
                ItemState.FAILED -> DownloadState.FAILED
                ItemState.NOT_POSSIBLE, ItemState.SKIPPED -> DownloadState.NOT_ON_PHONE
            }
            val note = when (i.state) {
                ItemState.FAILED, ItemState.NOT_POSSIBLE, ItemState.SKIPPED, ItemState.CHECKING, ItemState.UNKNOWN -> line
                ItemState.WORKING -> line.takeIf { i.progress == null }
                else -> null
            }
            DownloadItem(id.name, SetupWords.label(id).words(), state, i.progress, null, note)
        }
    }

    /** "Download everything" was pressed on this downloads step. */
    val downloadsStarted: Boolean get() = ctl?.plan?.let { it.current == PlanStep.DOWNLOADS && it.downloadsStarted } == true

    override fun startDownload(key: String) {
        if (ctl?.plan?.current != PlanStep.DOWNLOADS) begin(PlanStep.DOWNLOADS, quiet = true)
        val c = ctl ?: return
        if (!c.plan.downloadsStarted) c.primary()
        else runCatching { SetupId.valueOf(key) }.getOrNull()?.let { c.retry(it) }
    }

    override val finished: Boolean get() = FirstRun.done(act)
    /** No guide (and so no SetupRunner) is running now. */
    val idle: Boolean get() = ctl == null
    override fun finish() { end(); FirstRun.markDone(act); listeners.fire() }
    override fun observe(onChange: () -> Unit): Unsubscribe = listeners.add(onChange)

    // From the activity.
    fun resume() { ctl?.resume() }
    fun permissionResult(requestCode: Int) { ctl?.permissionResult(requestCode) }
    fun destroy() = end()
}

// ---- trusted people ----------------------------------------------------------------------

/**
 * Trusted people over trusted/AskTrusted: the list in its store (on the phone
 * only), picked with the system contact picker (no contacts permission), and
 * the ask: WhatsApp with the photo when there is one, else SMS, addressed to
 * the person. The elder reads it and presses Send; nothing is sent here.
 */
class TrustedAdapter(private val act: Activity, private val langTag: () -> String) : TrustedPeople {
    private val asker = AskTrusted(act)
    private val listeners = Listeners()
    /** A check to ask about once the contact picker gives a person. */
    private var afterPick: CheckOutcome? = null
    /** The ask that waited for the picker, once it is opened. */
    var onAsked: (AskResult) -> Unit = {}

    private fun people() = asker.store.load().people

    override fun list(): List<TrustedPerson> = people().map { p ->
        TrustedPerson(p.waNumber, p.name, if (p.relation == Relation.OTHER) null else p.relation.say.get(langTag()),
            if (p.channel == app.bharosa.core.trusted.Channel.WHATSAPP) Channel.WHATSAPP else Channel.SMS)
    }

    private fun index(id: String) = people().indexOfFirst { it.waNumber == id }

    override fun addFromContacts() { afterPick = null; pick() }

    private fun pick(): Boolean = try {
        @Suppress("DEPRECATION") act.startActivityForResult(ContactPick.intent(), ContactPick.REQ); true
    } catch (_: RuntimeException) { false }

    /** The contact picker's answer (ContactPick.REQ). */
    fun onPicked(data: Intent?) {
        val wanted = afterPick
        afterPick = null
        val p = ContactPick.person(act, data) ?: return
        val list = asker.store.add(p)
        listeners.fire()
        val check = wanted?.takeIf { fresh(it) } ?: return
        val what = what(check) ?: return
        // The person picked is asked, also when a full list did not take them (index -1; review, 20 Dec).
        val i = list.indexOf(p)
        onAsked(result(asker.open(list.people.getOrNull(i) ?: p, i, what, langTag())))
    }

    override fun move(id: String, up: Boolean) {
        val i = index(id)
        if (i < 0) return
        asker.store.move(i, if (up) i - 1 else i + 1)
        listeners.fire()
    }

    override fun remove(id: String) {
        val i = index(id)
        if (i < 0) return
        asker.store.remove(i)
        listeners.fire()
    }

    override fun isAsk(said: String): Boolean = app.bharosa.core.trusted.TrustedAsk.isAsk(said, asker.store.load())

    override fun ask(check: CheckOutcome, person: TrustedPerson?, said: String?, langTag: String): AskResult {
        val what = what(check) ?: return AskResult.Failed(check.spoken.get(langTag))
        val o = when {
            said != null -> asker.askBySaying(said, what, langTag)
            person != null -> index(person.id).let { i -> if (i < 0) asker.askFirst(what, langTag) else asker.open(people()[i], i, what, langTag) }
            else -> asker.askSomeoneElse(what, langTag)
        }
        if (o is AskTrusted.Outcome.PickContact) {
            afterPick = check
            if (!pick()) { afterPick = null; return AskResult.Failed(o.say) }
        }
        return result(o)
    }

    private fun result(o: AskTrusted.Outcome): AskResult = when (o) {
        is AskTrusted.Outcome.Opened -> AskResult.Opened(o.say, o.log)
        is AskTrusted.Outcome.PickContact -> AskResult.PickContact(o.say)
        is AskTrusted.Outcome.Failed -> AskResult.Failed(o.say)
    }

    private fun fresh(c: CheckOutcome) = System.currentTimeMillis() - c.atMillis < AskTrusted.FRESH_MS

    /** What the message is about: the words checked, or the picture (sent along on WhatsApp). Null when nothing was read. */
    private fun what(c: CheckOutcome): AskTrusted.What? = when (val k = c.checked) {
        // A screen check's screenshot goes along where core ScreenPicture allowed it (c.screenshot).
        is Checked.Message -> AskTrusted.What.Text(k.text, c.scam, c.atMillis, c.screenshot)
        // A picture goes along up to 8 MB (it is saved once for WhatsApp to read); a bigger one is described instead.
        is Checked.Photo -> AskTrusted.What.Photo(k.bytes?.takeIf { it.size <= MAX_ASK_PHOTO_BYTES }, c.photo, c.atMillis)
        // The recording's own copy goes along (up to 64 MB); else the words go and Bharosa says why.
        is Checked.Recording -> c.recording?.let { AskTrusted.What.Recording(k.kind, it, k.file, c.atMillis) }
        Checked.Nothing -> when {
            c.about == TrustedAsk.About.AI_PHOTO && (c.photo != null || c.screenshot != null) -> AskTrusted.What.Photo(null, c.photo, c.atMillis, c.screenshot)
            else -> null
        }
    }

    override fun observe(onChange: () -> Unit): Unsubscribe = listeners.add(onChange)

    private companion object { const val MAX_ASK_PHOTO_BYTES = 8 * 1024 * 1024 }
}

// ---- scam check and AI-or-not ---------------------------------------------------------------

/**
 * The checks: another app's screen through the accessibility service
 * (BharosaAccess.checkScreen: its words through the scam checklist and, with
 * Gemma on the phone, one screenshot for its look, which can only add a
 * warning); a shared message through the checklist and the model's one-word
 * opinion ([opinion], blocking, may be null); a photo's AI labels. [note]
 * writes each result's readout to the step log (never the words).
 */
class CheckAdapter(
    private val act: Activity,
    private val langTag: () -> String,
    private val opinion: (String) -> ScamCheck.Verdict?,
    private val note: (String) -> Unit,
) : ScreenCheck {
    private val main = Handler(Looper.getMainLooper())

    override fun checkScreen(ask: ScreenAsk, done: (CheckOutcome) -> Unit): Boolean =
        app.bharosa.access.BharosaAccess.checkScreen(ask, langTag(), allowCloudImage = false, returnToBharosa = true) { v ->
            v.scam?.let { note("${it.readout} · on the screen of ${v.pkg}") }
            note(v.readout)
            if (!act.isDestroyed) done(outcome(v))
        }

    private fun outcome(v: ScreenVerdict) = CheckOutcome(
        about = if (v.ask == ScreenAsk.AI_IMAGE) TrustedAsk.About.AI_PHOTO else TrustedAsk.About.SCAM,
        checked = v.text?.let { Checked.Message(it, fromScreen = true) } ?: Checked.Nothing,
        verdict = CheckVerdict.of(v), spoken = v.say, scam = v.scam, photo = v.labels,
        // In memory only, for 15 minutes (ScreenPicture.Kept), and only from a screen ScreenPicture allowed.
        screenshot = v.picture?.let { app.bharosa.core.trusted.ScreenPicture.Kept(it, System.currentTimeMillis()) },
    )

    /**
     * A shared voice note, call recording or video (20 Dec): copied into Bharosa's cache
     * and checked off the main thread (trusted/SharedMedia); [done] on the main thread.
     * Null result: the address could not be opened.
     */
    fun checkRecording(uri: android.net.Uri, mime: String, kind: app.bharosa.core.check.MediaKind, caption: String?, done: (CheckOutcome?) -> Unit) {
        Thread {
            val read = try { app.bharosa.trusted.SharedMedia.read(act, uri, mime, kind, caption) } catch (_: Exception) { null }
            main.post {
                if (act.isDestroyed) return@post
                if (read == null) { note("Recording check: could not open the shared recording"); done(null); return@post }
                note(read.result.readout + " · read on this phone")
                val r = read.result
                done(CheckOutcome(TrustedAsk.About.RECORDING, Checked.Recording(kind, r.caption, read.file, mime), CheckVerdict.of(r),
                    app.bharosa.core.check.RecordingCheck.words(r), scam = r.scam, recording = r, atMillis = read.atMillis))
            }
        }.start()
    }

    override fun checkText(text: String, fromScreen: Boolean, done: (CheckOutcome) -> Unit) {
        val rules = ScamCheck.check(text)
        Thread {
            val said = try { opinion(text) } catch (_: Exception) { null }
            val r = ScamCheck.withModel(rules, said)
            main.post {
                note("${r.readout} · from ${if (fromScreen) "the screen" else "a shared message"} · " + if (said != null) "the model on this phone said $said" else "checklist only")
                if (!act.isDestroyed) done(CheckOutcome(TrustedAsk.About.SCAM, Checked.Message(text, fromScreen), CheckVerdict.of(r), ScamCheck.words(r), scam = r))
            }
        }.start()
    }

    override fun checkPhoto(bytes: ByteArray, fromScreen: Boolean, done: (CheckOutcome) -> Unit) {
        val r = AiCheck.check(bytes)
        note("${r.readout} · ${bytes.size / 1024} KB picture, read on this phone")
        done(CheckOutcome(TrustedAsk.About.AI_PHOTO, Checked.Photo(bytes, fromScreen), CheckVerdict.of(r), AiCheck.words(r), photo = r))
    }

    /** "I can't see other apps yet": the screen check's answer when the accessibility service is off. */
    fun needsAccess(ask: ScreenAsk) = CheckOutcome(
        if (ask == ScreenAsk.AI_IMAGE) TrustedAsk.About.AI_PHOTO else TrustedAsk.About.SCAM, Checked.Nothing,
        app.bharosa.core.ui.Verdict(ScreenWords.CANT_CHECK, app.bharosa.core.ui.Tone.PLAIN, listOf(ScreenWords.CHECK_NEEDS_ACCESS)),
        ScreenWords.CHECK_NEEDS_ACCESS)
}
