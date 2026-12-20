package app.bharosa.entry

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import app.bharosa.core.entry.HeadsetKeys
import app.bharosa.core.entry.HeadsetRoute

/**
 * A wired or Bluetooth headset's button, while Bharosa is open or its
 * assistant sheet is up: one press starts listening, the next stops it
 * (rules in core/entry/Headset). Keys reach Bharosa's window first ([onKey]
 * from the Activity or the sheet); the media session catches the presses
 * Android sends to media apps instead. [on] when Bharosa comes to the front,
 * [off] when it leaves, so music apps get their button back.
 * Phone-only, untested.
 */
class HeadsetButton(ctx: Context, private val press: (start: Boolean) -> Unit) {
    private val app = ctx.applicationContext
    private var session: MediaSession? = null
    private var last: Long? = null

    init { MicRoute.install(app) }

    fun on() {
        if (session != null) return
        val s = try { MediaSession(app, "Bharosa") } catch (_: RuntimeException) { return }
        s.setCallback(object : MediaSession.Callback() {
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                @Suppress("DEPRECATION")
                val e = mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                return onKey(e) || super.onMediaButtonEvent(mediaButtonIntent)
            }
        }, Handler(Looper.getMainLooper()))
        s.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP)
            .setState(PlaybackState.STATE_PAUSED, 0, 1f)
            .build())
        try { s.isActive = true } catch (_: RuntimeException) { }
        session = s
    }

    fun off() {
        session?.let { try { it.isActive = false; it.release() } catch (_: RuntimeException) { } }
        session = null
    }

    /** A key event from Bharosa's window or the media session. True when it was a headset key (used up). */
    fun onKey(e: KeyEvent?): Boolean {
        e ?: return false
        if (!HeadsetKeys.isHeadsetKey(e.keyCode)) return false
        val now = SystemClock.uptimeMillis()
        when (HeadsetKeys.act(e.keyCode, e.action == KeyEvent.ACTION_DOWN, e.repeatCount, Level.listening, now, last)) {
            HeadsetKeys.Act.START -> { last = now; press(true) }
            HeadsetKeys.Act.STOP -> { last = now; press(false) }
            HeadsetKeys.Act.NONE -> {}
        }
        return true
    }
}

/**
 * While Bharosa listens, a connected Bluetooth headset's microphone is used
 * (Android 12+), and let go when listening ends. Device choice in
 * core/entry/HeadsetRoute. Phone-only, untested: a Bluetooth link can take a
 * moment to open, so the first word may be missed on some headsets.
 */
object MicRoute {
    @Volatile private var audio: AudioManager? = null
    @Volatile private var routed = false

    fun install(ctx: Context) {
        if (audio != null) return
        audio = ctx.applicationContext.getSystemService(AudioManager::class.java)
        Level.beforeListen = ::begin
        Level.afterListen = ::finish
    }

    private fun begin() {
        if (Build.VERSION.SDK_INT < 31 || routed) return
        val a = audio ?: return
        try {
            val list = a.availableCommunicationDevices
            val id = HeadsetRoute().choose(list.map { HeadsetRoute.Device(it.id, it.type, it.address.orEmpty()) }, a.communicationDevice?.id) ?: return
            val d = list.firstOrNull { it.id == id } ?: return
            if (a.setCommunicationDevice(d)) routed = true
        } catch (_: RuntimeException) { }
    }

    private fun finish() {
        if (!routed) return
        routed = false
        if (Build.VERSION.SDK_INT >= 31) try { audio?.clearCommunicationDevice() } catch (_: RuntimeException) { }
    }
}
