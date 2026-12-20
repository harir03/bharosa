package app.bharosa.notify

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.bharosa.core.notify.ReadAloud
import app.bharosa.core.notify.ReadQueue
import app.bharosa.core.voice.MicGate
import app.bharosa.voice.StopBus
import java.util.Locale

/**
 * Read my messages aloud (built 20 Dec): new WhatsApp and SMS messages are
 * read out as "<sender> says <text>" in the chosen language.
 *
 * OFF by default. It does nothing unless the person turns it on in Bharosa
 * ([setEnabled]) AND gives notification access in Android's settings
 * ([accessSettings]); either one off means silence. The rules of what is
 * never read (codes, passwords, bank and payment alerts, business senders)
 * are core's [ReadAloud]. Nothing is stored or sent: each message is read
 * from the notification once and forgotten. "Stop" (StopBus) stops the line
 * and empties the queue. Not on a call, on silent or vibrate, or in Do Not
 * Disturb.
 *
 * Phone-only, untested.
 */
class MessageReader : NotificationListenerService() {

    private val main = Handler(Looper.getMainLooper())
    private val queue = ReadQueue()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speaking = false
    private var unregister: (() -> Unit)? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        unregister?.invoke()
        unregister = StopBus.register("messages read aloud") { stopReading() }
    }

    override fun onListenerDisconnected() {
        shutdown()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    private fun shutdown() {
        unregister?.invoke(); unregister = null
        queue.clear()
        tts?.shutdown(); tts = null; ttsReady = false; speaking = false
        packed.release()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val n = sbn ?: return
        if (n.packageName == packageName) return
        replyFromAsked(n)
        if (!enabled(this)) return
        if (quietNow()) return
        // Security review (20 Dec): never while one of Bharosa's mics listens, or a sender's
        // "yes, do it" read aloud could be heard as the person's own yes (core/voice/MicGate).
        if (MicGate.shared.listening(SystemClock.elapsedRealtime())) return
        val note = n.notification ?: return
        // An app that hides this message on the lock screen entirely is not read out on a locked phone.
        if (note.visibility == Notification.VISIBILITY_SECRET && locked()) return
        val (sender, text) = senderAndText(note)
        val summary = (note.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val defaultSms = try { Telephony.Sms.getDefaultSmsPackage(this) } catch (_: RuntimeException) { null }
        val d = ReadAloud.decide(n.packageName, sender, text, lang(this), defaultSms, summary)
        if (d !is ReadAloud.Decision.Read) return
        main.post {
            if (queue.offer(n.key + "|" + text.hashCode(), d.line)) pump()
        }
    }

    /**
     * UI draft 4, frame 09: a message from the trusted person Bharosa opened a message
     * to in the last half hour (core TrustedReply) shows over the app, with Block (only
     * explained) and Call (only the dialer). Never on a locked phone; nothing is sent.
     */
    private fun replyFromAsked(n: StatusBarNotification) {
        try {
            if (locked()) return
            val rec = app.bharosa.trusted.TrustedStore(this).lastAsk() ?: return
            val words = replyWords(n.notification ?: return, n.packageName, rec, System.currentTimeMillis()) ?: return
            // A chat app posts the same message again and again (another chat, a read receipt):
            // a reply the person has already seen does not come back over the app.
            val key = "${rec.atMillis}|$words"
            if (key == lastReply) return
            if (showReply(rec, words)) lastReply = key
        } catch (_: RuntimeException) { }
    }

    /** The last reply shown over the app, so a repost of it does not show it again. */
    private var lastReply: String? = null

    private fun quietNow(): Boolean {
        val am = getSystemService(AudioManager::class.java)
        val nm = getSystemService(NotificationManager::class.java)
        val inCall = am?.mode == AudioManager.MODE_IN_CALL || am?.mode == AudioManager.MODE_IN_COMMUNICATION || am?.mode == AudioManager.MODE_RINGTONE
        val dnd = (nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL) > NotificationManager.INTERRUPTION_FILTER_ALL
        return ReadAloud.quietTime(am?.ringerMode == AudioManager.RINGER_MODE_NORMAL, inCall, dnd)
    }

    /** The voice packed in the APK, when it is the voice for the language (falls back to the phone's voice). */
    private val packed by lazy { app.bharosa.voice.PackedSpeaker(this) }
    /** A line the packed voice could not say: the phone's voice says it next. */
    private var held: app.bharosa.core.flow.Words? = null

    /** Main thread: say the next line once the last one is over. */
    private fun pump() {
        if (speaking) return
        // A packed voice needs no engine: say the line in it when it is the voice for the language.
        if (held == null && !quietNow() && !MicGate.shared.listening(SystemClock.elapsedRealtime())) {
            val tag = lang(this)
            if (app.bharosa.voice.SpokenVoice.packedFor(this, tag) != null) {
                val line = queue.next() ?: return
                speaking = true
                if (packed.speak(tag, line.get(tag)) { main.post { speaking = false; pump() } }) return
                speaking = false
                held = line   // the packed voice failed: the phone's voice says it (silent fallback)
            }
        }
        val t = tts
        if (t == null) {
            var made: TextToSpeech? = null
            made = TextToSpeech(this) { status -> main.post { started(made, status) } }
            tts = made
            made.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { main.post { speaking = false; pump() } }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { main.post { speaking = false; pump() } }
                override fun onStop(utteranceId: String?, interrupted: Boolean) { main.post { speaking = false } }
            })
            return
        }
        if (!ttsReady || quietNow()) { if (quietNow()) { queue.clear(); held = null }; return }
        if (MicGate.shared.listening(SystemClock.elapsedRealtime())) { queue.clear(); held = null; return }
        val line = held?.also { held = null } ?: queue.next() ?: return
        val tag = lang(this)
        val locale = Locale.forLanguageTag(tag)
        val r = app.bharosa.voice.SpokenVoice.apply(this, t, locale)   // with the voice and speed the person chose
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) { pump(); return }
        speaking = true
        val attrs = Bundle().apply { putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_NOTIFICATION) }
        // Review O10: a line that fails to start is skipped and the next one tried now, not at the next notification.
        if (t.speak(line.get(tag), TextToSpeech.QUEUE_ADD, attrs, "m" + System.nanoTime()) != TextToSpeech.SUCCESS) { speaking = false; pump() }
    }

    /**
     * Main thread: TextToSpeech [e] answered its start-up. On a failure it is shut down and forgotten
     * (review O10: it was kept, so no message was read again until the service was bound again); the
     * next message makes a new one. An answer from an engine already replaced or shut down is ignored.
     */
    private fun started(e: TextToSpeech?, status: Int) {
        if (e == null || tts !== e) return
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) { pump(); return }
        queue.clear()
        try { e.shutdown() } catch (_: RuntimeException) { }
        tts = null
    }

    private fun locked(): Boolean = getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true

    private fun stopReading() {
        queue.clear()
        held = null
        speaking = false
        packed.stop()
        try { tts?.stop() } catch (_: RuntimeException) { }
    }

    companion object {
        private const val PREFS = "read_messages"
        private const val KEY_ON = "on"

        /** The person's own switch in Bharosa. Off by default. */
        fun enabled(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, false)

        fun setEnabled(ctx: Context, on: Boolean) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply()
        }

        /** Android's notification access for this listener (the second switch). */
        fun hasAccess(ctx: Context): Boolean = try {
            ctx.getSystemService(NotificationManager::class.java)
                ?.isNotificationListenerAccessGranted(ComponentName(ctx, MessageReader::class.java)) == true
        } catch (_: RuntimeException) { false }

        /** The settings page where the person allows notification access for Bharosa. */
        fun accessSettings(ctx: Context): Intent =
            if (Build.VERSION.SDK_INT >= 30) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(ctx, MessageReader::class.java).flattenToString())
            else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

        /** The chosen language tag, as the home screen saved it ("en-IN" when unset: a fresh install is in English). */
        fun lang(ctx: Context): String = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("lang", null) ?: "en-IN"

        /** Shows the reply over the app (BharosaAccess); a test puts its own in. False when nothing showed. */
        internal var showReply: (app.bharosa.core.trusted.AskRecord, String) -> Boolean = app.bharosa.access.BharosaAccess::showReply

        /**
         * UI draft 4, frame 09: the words of [n] to show as the answer of the person asked in [rec], or null.
         * Never a group summary, never the phone owner's own message (a chat's message with no sender), never
         * a message sent before the ask (an old unread one in the same chat, posted again). Any code in it is
         * hidden, as in every message passed on (core TrustedMessage.quote).
         */
        @Suppress("DEPRECATION")
        fun replyWords(n: Notification, fromPkg: String?, rec: app.bharosa.core.trusted.AskRecord, nowMs: Long): String? {
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null
            val extras = n.extras ?: return null
            val last = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle
            if (last != null && !last.getCharSequence("text")?.toString().isNullOrBlank()) {
                val from = last.getCharSequence("sender")?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    ?: (if (Build.VERSION.SDK_INT >= 28) (last.getParcelable("sender_person") as? android.app.Person)?.name?.toString()?.trim() else null)
                if (from.isNullOrEmpty()) return null
                val time = last.getLong("time", 0L)
                if (time in 1 until rec.atMillis) return null
            } else if (n.`when` in 1 until rec.atMillis) return null
            val (sender, text) = senderAndText(n)
            if (text.isNullOrBlank() || !app.bharosa.core.trusted.TrustedReply.fromAsked(sender, fromPkg, rec, nowMs)) return null
            return app.bharosa.core.trusted.TrustedMessage.quote(text).take(400)
        }

        /**
         * Who sent it and what it says. A chat's newest message (and its
         * sender) when the app posts a conversation; else the title and text.
         */
        @Suppress("DEPRECATION")
        fun senderAndText(n: Notification): Pair<String?, String?> {
            val extras = n.extras ?: Bundle.EMPTY
            val title = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString()?.trim()
            val last = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle
            if (last != null) {
                val text = last.getCharSequence("text")?.toString()?.trim()
                val from = last.getCharSequence("sender")?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    ?: (if (Build.VERSION.SDK_INT >= 28) (last.getParcelable("sender_person") as? android.app.Person)?.name?.toString()?.trim() else null)
                val group = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
                val who = when {
                    from.isNullOrEmpty() -> title
                    group != null && group != from -> "$from, $group"
                    else -> from
                }
                if (!text.isNullOrEmpty()) return who to text
            }
            val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim()
            return title to body
        }
    }
}
