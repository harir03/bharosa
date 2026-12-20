package app.bharosa.assist

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.voice.VoiceInteractionSession
import android.view.KeyEvent
import android.view.View
import app.bharosa.Ear
import app.bharosa.Entry
import app.bharosa.Lang
import app.bharosa.core.entry.EntryWords
import app.bharosa.core.entry.ScreenRead
import app.bharosa.core.voice.Engine
import app.bharosa.entry.HeadsetButton
import app.bharosa.voice.SherpaSpeechIn

/**
 * The sheet that opens when the side key is held with Bharosa as the digital
 * assistant. It starts listening at once and, from what Android hands every
 * assistant, keeps the words of the screen behind it (never a password or PIN
 * screen) and a small picture of it, so "is this a scam?" or "is this made by
 * AI?" are about that screen. What was said goes to the main screen (Entry.home), which runs
 * it like any spoken request: every change still waits for a yes there.
 * Nothing on the lock screen. Phone-only, untested.
 */
class BharosaSession(ctx: Context) : VoiceInteractionSession(ctx) {
    private val main = Handler(Looper.getMainLooper())
    private var lang: Lang = Lang.EN
    private var sheet: Sheet? = null
    private var ear: Ear? = null
    private var headset: HeadsetButton? = null
    /** The screen behind the sheet, once Android hands it over (shortly after the sheet shows). */
    @Volatile private var read: ScreenRead? = null
    @Volatile private var shot: ByteArray? = null
    private var listening = false
    private var shown = false

    override fun onCreateContentView(): View {
        lang = Entry.lang(context)
        return Sheet(context, lang, onMic = ::micTapped, onOpen = ::openBharosa, onClose = ::hide).also { sheet = it }.root
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        shown = true
        read = null; shot = null
        sheet?.attach()
        if (locked()) { sheet?.idle(EntryWords.LOCKED); return }
        headset = HeadsetButton(context) { start -> if (start) listen() else stopListening() }.also { it.on() }
        listen()
    }

    override fun onHide() {
        shown = false
        stopListening()
        headset?.off(); headset = null
        sheet?.detach()
        main.removeCallbacksAndMessages(null)
        super.onHide()
    }

    override fun onDestroy() {
        ear?.stop(); ear = null
        super.onDestroy()
    }

    override fun onHandleAssist(state: AssistState) {
        if (!state.isFocused || locked()) return
        val s = state.assistStructure ?: return
        read = try { AssistRead.read(s, context.packageName) } catch (_: RuntimeException) { null }
        if (read?.privateScreen == true) shot = null
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        screenshot ?: return
        if (locked()) return
        Thread {
            val j = AssistRead.jpeg(screenshot)
            main.post { if (shown && read?.privateScreen != true) shot = j }
        }.start()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        headset?.onKey(event) == true || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        headset?.onKey(event) == true || super.onKeyUp(keyCode, event)

    private fun locked(): Boolean = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    private fun micTapped() { if (locked()) return; if (listening) stopListening() else listen() }

    private fun listen() {
        if (!shown || listening) return
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            sheet?.idle(EntryWords.NO_MIC); return
        }
        // Bharosa's own offline recognizer (sherpa-onnx) is large: when it serves this language,
        // listening happens in Bharosa itself rather than loading it a second time here.
        val probe = SherpaSpeechIn(context, {})
        val sherpa = try { probe.choice(lang).engine == Engine.SHERPA } catch (_: Throwable) { false } finally { probe.release() }
        val e = ear ?: Ear(context) {}.also { ear = it }
        if (sherpa || !e.available) { handOver(listenThere = true); return }
        listening = true
        sheet?.listening()
        e.listen(lang) { text ->
            listening = false
            if (!shown) return@listen
            if (text.isNullOrBlank()) { sheet?.idle(EntryWords.NOT_HEARD); return@listen }
            sheet?.heard(text)
            handOver(said = text)
        }
    }

    private fun stopListening() {
        if (!listening) return
        listening = false
        ear?.stop()
        sheet?.idle()
    }

    private fun openBharosa() = handOver(listenThere = false)

    /**
     * Opens Bharosa: with the words said here, or listening there (its own
     * recognizer), or just open. The screen read here goes along for the checks,
     * after a short wait if Android hasn't handed it over yet.
     */
    private fun handOver(said: String? = null, listenThere: Boolean = false) {
        stopListening()
        // "Is this a scam?" / "is this made by AI?" (UI draft 4, frame 05): with Bharosa's accessibility
        // service on, the check stays over the app, in its check sheet, instead of opening Bharosa.
        val ask = said?.let { app.bharosa.core.check.ScreenJudge.ask(it) }
        if (ask != null && !locked() && app.bharosa.access.BharosaAccess.connected() &&
            app.bharosa.access.BharosaAccess.checkScreen(ask, lang.tag, returnToBharosa = false, overApp = true, heard = said) { }) {
            hide(); return
        }
        val go = {
            Entry.keepScreen(read, shot)
            val i = when {
                said != null -> Entry.heard(context, said, read)
                listenThere -> Entry.listen(context, Entry.FROM_ASSISTANT)
                else -> Entry.open(context)
            }
            try { context.startActivity(i) } catch (_: RuntimeException) {
                try { startAssistantActivity(i) } catch (_: RuntimeException) { }
            }
            hide()
        }
        if (read == null && !locked()) main.postDelayed({ go() }, WAIT_FOR_SCREEN_MS) else go()
    }

    companion object {
        /** How long to wait for Android's copy of the screen before going on without it. */
        private const val WAIT_FOR_SCREEN_MS = 500L
    }
}
