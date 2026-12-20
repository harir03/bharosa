package app.bharosa.core.setup

import app.bharosa.core.access.GuideWant
import app.bharosa.core.fix.Tri

/**
 * The cursor-guided onboarding (Hari, 20 Dec): every permission is asked,
 * and instead of leaving the person on a Settings page to find the switch, a
 * pointer shows exactly where to tap, with the step spoken.
 *
 * The order makes the cursor work as early as possible. Before the
 * accessibility service is on, Bharosa cannot read Settings screens, so
 * accessibility comes first: Bharosa explains it with a spoken picture guide
 * before leaving (find Bharosa in the list, tap it, turn it on), opens the
 * accessibility list on every Android version (the page for one service is a
 * system API apps can't open; Settings is asked to highlight Bharosa's row,
 * which some phones ignore), shows a hint over Settings when "display over
 * other apps" already happens to be allowed, and notices by itself when the
 * switch goes on. Every
 * later step points the real cursor at the exact control (core GuideJob).
 *
 * Each step is spoken and captioned, has Again and Skip, and moves on by
 * itself when Android reports the permission granted (the app polls and
 * calls [poll]). Steps already granted, or not on this phone, are passed
 * over without a word. The last step lists what is on and off.
 *
 * Pure state machine; app/setup/OnboardingController drives it. The words
 * are in [PlanWords].
 */
enum class PlanStep(val kind: PlanKind, val optional: Boolean, val perm: Perm?) {
    LANGUAGE(PlanKind.CHOICE, false, null),
    ACCESSIBILITY(PlanKind.ACCESS_FIRST, true, Perm.ACCESSIBILITY),
    MIC(PlanKind.DIALOG, false, Perm.MIC),
    NOTIFICATIONS(PlanKind.DIALOG, true, Perm.NOTIFICATIONS),
    CALENDAR(PlanKind.DIALOG, true, Perm.CALENDAR),
    CONTACTS(PlanKind.DIALOG, true, Perm.CONTACTS),
    DND(PlanKind.SETTINGS_PAGE, false, Perm.DND),
    WRITE_SETTINGS(PlanKind.SETTINGS_PAGE, false, Perm.WRITE_SETTINGS),
    NOTIFICATION_LISTENER(PlanKind.SETTINGS_PAGE, true, Perm.NOTIFICATION_LISTENER),
    OVERLAY(PlanKind.SETTINGS_PAGE, true, Perm.OVERLAY),
    BATTERY(PlanKind.SETTINGS_PAGE, true, Perm.BATTERY),
    DOWNLOADS(PlanKind.DOWNLOADS, false, null),
    /** Placeholder: the trusted-people screen is built separately; this step only holds its place. */
    TRUSTED_PEOPLE(PlanKind.PLACEHOLDER, true, null),
    SUMMARY(PlanKind.FINISH, false, null);

    /** 1-based, as in "Step 2 of 14". */
    val number: Int get() = ordinal + 1
}

enum class PlanKind { CHOICE, ACCESS_FIRST, DIALOG, SETTINGS_PAGE, DOWNLOADS, PLACEHOLDER, FINISH }

enum class StepState { WAITING, GRANTED, SKIPPED, UNAVAILABLE, DONE }

/** Where the person is within a step. */
enum class Phase {
    /** In Bharosa: the step is explained and spoken. */
    INTRO,
    /** On the Settings page or the dialog; Bharosa waits for the permission. */
    AWAY,
    /** Accessibility only: came back without it on, on Android 13+ (a sideloaded app's switch is greyed out until "Allow restricted settings"). */
    RESTRICTED_HELP,
}

/** What the phone shows now, read by the app before each call. */
data class PhoneState(
    val granted: Set<Perm>,
    /** Not on this phone or in this build (notifications below Android 13, notification access with no listener in the app). */
    val unavailable: Set<Perm> = emptySet(),
    /** The accessibility service is bound, so the cursor can read Settings and point. */
    val cursorReady: Boolean = false,
    val sdk: Int = 36,
)

sealed class PlanCmd {
    data class Say(val words: Tri) : PlanCmd()
    /**
     * Open [step]'s page or dialog. [guide] (the cursor) is armed first when
     * not null; with no cursor yet the step is only spoken and captioned.
     * Accessibility: the list opens on every Android version (the one-service
     * page is a system API Bharosa may not open); [highlight] also asks
     * Settings to highlight Bharosa's row there (undocumented, phone-only),
     * [hint] shows the hint over Settings ("display over other apps" is
     * allowed), [appInfo] opens App info for "Allow restricted settings".
     */
    data class Open(
        val step: PlanStep,
        val guide: GuideWant?,
        val highlight: Boolean = false,
        val hint: Boolean = false,
        val appInfo: Boolean = false,
    ) : PlanCmd()
    /** Take the cursor and hint down. */
    object StopGuide : PlanCmd()
    /** Granted (or skipped) while on Settings: bring Bharosa back to the front. */
    object BringBack : PlanCmd()
    object StartDownloads : PlanCmd()
    object Finish : PlanCmd()
}

data class SummaryRow(val step: PlanStep, val on: Boolean, val needed: Boolean, val line: Tri)

data class StepView(
    val step: PlanStep,
    val number: Int,
    val total: Int,
    val phase: Phase,
    val title: Tri,
    val why: Tri,
    /** The line under the title now (the step's instruction, "not yet", the restricted-settings help). */
    val caption: Tri,
    /** The one big button; null on the language step (the choices are the buttons). */
    val primary: Tri?,
    val showAgain: Boolean,
    val showSkip: Boolean,
    val showBack: Boolean,
    /** The spoken picture guide for accessibility, one line a picture. */
    val picture: List<Tri>,
    /** Only on the last step: what is on and off. */
    val summary: List<SummaryRow>,
)

data class Turn(val view: StepView, val cmds: List<PlanCmd>)

class OnboardingPlan(
    private val appName: String = "Bharosa",
    startAt: PlanStep = PlanStep.LANGUAGE,
) {
    companion object {
        val STEPS: List<PlanStep> = PlanStep.entries
        val TOTAL: Int get() = STEPS.size
        /**
         * Android 13 (API 33): a sideloaded app's accessibility switch is greyed out until
         * "Allow restricted settings" in App info. Only the help after a return uses it;
         * the page and the words are the accessibility list's on every version.
         */
        const val RESTRICTED_SDK = 33
    }

    private val states = STEPS.associateWith { StepState.WAITING }.toMutableMap()
    var current: PlanStep = startAt; private set
    var phase: Phase = Phase.INTRO; private set
    /** Downloads started on the downloads step (its button then reads Next). */
    var downloadsStarted = false; private set
    private var caption: Tri? = null

    fun state(s: PlanStep): StepState = states.getValue(s)

    /** First call: open at [current] (passing over steps already granted). */
    fun begin(p: PhoneState): Turn = turn(p, enter(current, p))

    /** The language was chosen on step 1. */
    fun languageChosen(p: PhoneState): Turn {
        if (current != PlanStep.LANGUAGE) return turn(p, emptyList())
        states[PlanStep.LANGUAGE] = StepState.DONE
        return turn(p, enter(next(PlanStep.LANGUAGE), p))
    }

    /** The big button. */
    fun primary(p: PhoneState): Turn {
        val s = current
        return when (s.kind) {
            PlanKind.CHOICE -> turn(p, emptyList())
            PlanKind.ACCESS_FIRST, PlanKind.DIALOG, PlanKind.SETTINGS_PAGE -> {
                if (s.perm in p.granted) return poll(p)
                turn(p, open(s, p))
            }
            PlanKind.DOWNLOADS -> if (!downloadsStarted) {
                downloadsStarted = true
                turn(p, listOf(PlanCmd.StartDownloads))
            } else {
                states[s] = StepState.DONE
                turn(p, enter(next(s), p))
            }
            PlanKind.PLACEHOLDER -> { states[s] = StepState.DONE; turn(p, enter(next(s), p)) }
            PlanKind.FINISH -> { states[s] = StepState.DONE; turn(p, listOf(PlanCmd.Finish)) }
        }
    }

    /** Again: say the step again and, when away or already pressed once, open the page and point again. */
    fun again(p: PhoneState): Turn {
        val s = current
        val away = s.perm != null && (phase == Phase.AWAY || phase == Phase.RESTRICTED_HELP)
        return if (away) turn(p, open(s, p)) else turn(p, listOf(PlanCmd.Say(intro(s, p))))
    }

    /** Skip: nothing is remembered as refused; the summary shows it as off. */
    fun skip(p: PhoneState): Turn {
        val s = current
        if (s.kind == PlanKind.CHOICE || s.kind == PlanKind.FINISH) return turn(p, emptyList())
        val wasAway = phase != Phase.INTRO
        states[s] = StepState.SKIPPED
        val cmds = mutableListOf<PlanCmd>(PlanCmd.StopGuide)
        if (wasAway) cmds += PlanCmd.BringBack
        return turn(p, cmds + enter(next(s), p))
    }

    /** Back: the step before that the person can still do something on. */
    fun back(p: PhoneState): Turn {
        var i = current.ordinal - 1
        while (i > 0 && STEPS[i].let { states[it] == StepState.UNAVAILABLE || states[it] == StepState.GRANTED || it.perm in p.granted }) i--
        val to = STEPS[maxOf(i, 0)]
        states[to] = StepState.WAITING
        val cmds = mutableListOf<PlanCmd>(PlanCmd.StopGuide)
        current = to; phase = Phase.INTRO; caption = null
        cmds += PlanCmd.Say(intro(to, p))
        return turn(p, cmds)
    }

    /**
     * Poll (every second or so while a permission step shows, and when
     * Bharosa comes back): the step's permission granted moves on by itself,
     * from Settings too (Bharosa is brought back to the front).
     */
    fun poll(p: PhoneState): Turn {
        val s = current
        val perm = s.perm ?: return turn(p, emptyList())
        if (perm !in p.granted) return turn(p, emptyList())
        states[s] = StepState.GRANTED
        val cmds = mutableListOf<PlanCmd>(PlanCmd.StopGuide)
        if (phase != Phase.INTRO) cmds += PlanCmd.BringBack
        cmds += PlanCmd.Say(PlanWords.granted(s))
        return turn(p, cmds + enter(next(s), p))
    }

    /** Bharosa is in front again (onResume, or the dialog's answer) and the permission is still off. */
    fun returned(p: PhoneState): Turn {
        val s = current
        if (s.perm != null && s.perm in p.granted) return poll(p)
        if (phase != Phase.AWAY) return turn(p, emptyList())
        val cmds = mutableListOf<PlanCmd>(PlanCmd.StopGuide)
        if (s == PlanStep.ACCESSIBILITY && p.sdk >= RESTRICTED_SDK) {
            phase = Phase.RESTRICTED_HELP
            caption = PlanWords.RESTRICTED_HELP
            cmds += PlanCmd.Say(PlanWords.RESTRICTED_HELP)
        } else {
            phase = Phase.INTRO
            caption = PlanWords.NOT_YET
            cmds += PlanCmd.Say(PlanWords.NOT_YET)
        }
        return turn(p, cmds)
    }

    /** The downloads step settled (every item done, failed or skipped): say [said] (what is ready, what failed) and move on. */
    fun downloadsSettled(p: PhoneState, said: Tri = PlanWords.DOWNLOADS_DONE): Turn {
        if (current != PlanStep.DOWNLOADS) return turn(p, emptyList())
        states[PlanStep.DOWNLOADS] = StepState.DONE
        return turn(p, listOf(PlanCmd.Say(said)) + enter(next(PlanStep.DOWNLOADS), p))
    }

    fun view(p: PhoneState): StepView {
        val s = current
        val granted = s.perm != null && s.perm in p.granted
        val primary: Tri? = when (s.kind) {
            PlanKind.CHOICE -> null
            PlanKind.ACCESS_FIRST, PlanKind.SETTINGS_PAGE ->
                if (granted) PlanWords.NEXT else if (phase == Phase.RESTRICTED_HELP) PlanWords.OPEN_APP_INFO else PlanWords.OPEN_SETTING
            PlanKind.DIALOG -> if (granted) PlanWords.NEXT else PlanWords.ALLOW
            PlanKind.DOWNLOADS -> if (downloadsStarted) PlanWords.NEXT else PlanWords.DOWNLOAD_ALL
            PlanKind.PLACEHOLDER -> PlanWords.NEXT
            PlanKind.FINISH -> PlanWords.START
        }
        val canSkip = s.kind != PlanKind.CHOICE && s.kind != PlanKind.FINISH && !granted
        return StepView(
            step = s, number = s.number, total = TOTAL, phase = phase,
            title = PlanWords.title(s), why = PlanWords.why(s),
            caption = caption ?: instruction(s, p),
            primary = primary,
            showAgain = s.kind != PlanKind.FINISH,
            showSkip = canSkip,
            showBack = s != PlanStep.LANGUAGE,
            picture = if (s == PlanStep.ACCESSIBILITY) PlanWords.accessPicture(appName) else emptyList(),
            summary = if (s == PlanStep.SUMMARY) summary(p) else emptyList(),
        )
    }

    /** What is on and off, for the last step: every permission on this phone, needed ones first among the off. */
    fun summary(p: PhoneState): List<SummaryRow> =
        STEPS.filter { it.perm != null && it.perm !in p.unavailable }.map { s ->
            val on = s.perm in p.granted
            SummaryRow(s, on, !s.optional, PlanWords.summaryLine(s, on))
        }

    /** Needed permissions still off (said on the last step). */
    fun missingNeeded(p: PhoneState): List<PlanStep> = summary(p).filter { !it.on && it.needed }.map { it.step }

    // ---- inside ---------------------------------------------------------------

    private fun next(s: PlanStep): PlanStep = STEPS.getOrElse(s.ordinal + 1) { PlanStep.SUMMARY }

    /** Go to [start], passing over steps granted or not on this phone; say the step. */
    private fun enter(start: PlanStep, p: PhoneState): List<PlanCmd> {
        var s = start
        while (true) {
            val perm = s.perm
            when {
                perm != null && perm in p.unavailable -> states[s] = StepState.UNAVAILABLE
                perm != null && perm in p.granted -> states[s] = StepState.GRANTED
                else -> break
            }
            if (s == PlanStep.SUMMARY) break
            s = next(s)
        }
        current = s; phase = Phase.INTRO; caption = null
        if (s == PlanStep.DOWNLOADS) downloadsStarted = false
        val say = if (s == PlanStep.SUMMARY) PlanWords.summarySay(missingNeeded(p)) else intro(s, p)
        return listOf(PlanCmd.Say(say))
    }

    private fun open(s: PlanStep, p: PhoneState): List<PlanCmd> {
        val restricted = phase == Phase.RESTRICTED_HELP
        phase = Phase.AWAY
        caption = null
        return when (s.kind) {
            PlanKind.ACCESS_FIRST ->
                if (restricted) listOf(PlanCmd.Say(PlanWords.RESTRICTED_GO), PlanCmd.Open(s, null, appInfo = true, hint = Perm.OVERLAY in p.granted))
                else listOf(PlanCmd.Say(PlanWords.accessGo(appName)),
                    PlanCmd.Open(s, null, highlight = true, hint = Perm.OVERLAY in p.granted))
            else -> {
                // With the service on, the cursor points and the service speaks each step where it shows
                // (so nothing is said here, and two voices never overlap); without it, the path is spoken before leaving.
                val guide = if (p.cursorReady) PermissionGuides.forStep(s, appName) else null
                val say = when {
                    guide != null -> null
                    s.kind == PlanKind.DIALOG -> PlanWords.dialogSay(s.perm!!)
                    else -> instruction(s, p)
                }
                listOfNotNull(say?.let { PlanCmd.Say(it) }, PlanCmd.Open(s, guide))
            }
        }
    }

    private fun intro(s: PlanStep, p: PhoneState): Tri = PlanWords.intro(s, p.cursorReady, appName)

    private fun instruction(s: PlanStep, p: PhoneState): Tri = PlanWords.instruction(s, p.cursorReady, appName)

    private fun turn(p: PhoneState, cmds: List<PlanCmd>) = Turn(view(p), cmds)
}
