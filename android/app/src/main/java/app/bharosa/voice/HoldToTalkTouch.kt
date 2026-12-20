package app.bharosa.voice

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.accessibility.AccessibilityEvent
import app.bharosa.core.voice.HoldToTalk

/**
 * Press and hold the mic to talk, let go to send; a short tap still starts
 * listening (it ends on silence), and a tap while listening stops it. The
 * timing is core's [HoldToTalk]. TalkBack's double-tap arrives as a click,
 * which toggles listening, so the button works without touch as well.
 *
 * Phone-only, untested.
 */
class HoldToTalkTouch(
    private val listening: () -> Boolean,
    private val speaking: () -> Boolean,
    /** Barge-in: stop Bharosa's speech first. */
    private val onHush: () -> Unit,
    private val onStart: () -> Unit,
    /** A hold was released: send what was heard. */
    private val onSend: () -> Unit,
    /** A tap while listening: stop. */
    private val onStop: () -> Unit,
    /** True once the press counts as a hold (show "let go to send"), false when it ends. */
    private val onHolding: (Boolean) -> Unit = {},
) : View.OnTouchListener {
    private val logic = HoldToTalk()
    private var holdCheck: Runnable? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(v: View, e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val acts = logic.down(e.eventTime, listening(), speaking())
                if (acts.isEmpty() && !logic.pressed) return true
                v.isPressed = true
                for (a in acts) run(a)
                val check = Runnable { if (logic.pressed) { onHolding(true); v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) } }
                holdCheck = check
                if (HoldToTalk.Act.START in acts) v.postDelayed(check, logic.holdMs)
            }
            MotionEvent.ACTION_UP -> end(v, logic.up(e.eventTime), tapped = true)
            MotionEvent.ACTION_CANCEL -> end(v, logic.cancel(e.eventTime), tapped = false)
        }
        return true
    }

    private fun end(v: View, act: HoldToTalk.Act?, tapped: Boolean) {
        v.isPressed = false
        holdCheck?.let { v.removeCallbacks(it) }
        holdCheck = null
        onHolding(false)
        if (act == null) return
        if (tapped && (act == HoldToTalk.Act.KEEP || act == HoldToTalk.Act.STOP)) {
            v.playSoundEffect(SoundEffectConstants.CLICK)
            v.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED)
        }
        run(act)
    }

    private fun run(a: HoldToTalk.Act) {
        when (a) {
            HoldToTalk.Act.HUSH -> onHush()
            HoldToTalk.Act.START -> onStart()
            HoldToTalk.Act.SEND -> onSend()
            HoldToTalk.Act.STOP -> onStop()
            HoldToTalk.Act.KEEP -> {}
        }
    }

    /** The toggle for a click that did not come from touch (TalkBack, a keyboard). */
    fun click() {
        if (listening()) onStop() else { if (speaking()) onHush(); onStart() }
    }

    companion object {
        /** Puts hold-to-talk on [v]; its click (accessibility) toggles listening. */
        fun attach(v: View, t: HoldToTalkTouch): HoldToTalkTouch {
            v.setOnTouchListener(t)
            v.setOnClickListener { t.click() }
            return t
        }
    }
}
