package app.bharosa

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import app.bharosa.core.entry.EntryActions
import app.bharosa.core.entry.ScreenRead
import app.bharosa.core.entry.Shortcut
import app.bharosa.core.voice.VoiceHelp
import java.util.Locale
import java.util.UUID

/**
 * The ways into Bharosa, in one place: the side key (assistant sheet), the
 * home-screen widget, the Quick Settings tile, the floating mic and a headset
 * button. Each opens Bharosa's main screen ([home]) with these extras;
 * MainActivity.listenIfAsked reads them with [read], and the Compose screen
 * (Gradle build) reads them through ui2/app/EntryIntents.kt, which calls [read].
 *
 * MainActivity is exported, so any app can start it. A shortcut ([EXTRA_TASK])
 * is only one of Bharosa's own fixed sentences and opening to listen changes
 * nothing, so both are taken from anyone. Words said in the assistant sheet
 * ([EXTRA_HEARD]) and the screen it read ([EXTRA_SCREEN_TEXT]) are taken only
 * with this process's [token], so another app can't put words in Bharosa's
 * mouth or a fake screen in front of the scam check.
 */
object Entry {
    /** Open already listening. Same value as MainActivity.EXTRA_LISTEN. */
    const val EXTRA_LISTEN = "app.bharosa.LISTEN"
    /** What the person said in the assistant sheet. */
    const val EXTRA_HEARD = "app.bharosa.HEARD"
    /** The words of the screen behind the assistant sheet (null on a private screen). */
    const val EXTRA_SCREEN_TEXT = "app.bharosa.SCREEN_TEXT"
    const val EXTRA_SCREEN_PKG = "app.bharosa.SCREEN_PKG"
    const val EXTRA_SCREEN_PRIVATE = "app.bharosa.SCREEN_PRIVATE"
    /** A widget shortcut's id (core/entry/Shortcut). */
    const val EXTRA_TASK = "app.bharosa.TASK"
    /** Where the person came from, for the readout: assistant, widget, tile, bubble, headset. */
    const val EXTRA_FROM = "app.bharosa.FROM"
    const val EXTRA_TOKEN = "app.bharosa.TOKEN"

    const val FROM_ASSISTANT = "assistant"
    const val FROM_WIDGET = "widget"
    const val FROM_TILE = "tile"
    const val FROM_BUBBLE = "bubble"

    /** A fresh secret for each run of the app (process); lost with the process, never written anywhere. */
    private val token: String = UUID.randomUUID().toString()

    /** How long a screen read by the assistant stays usable for "is this a scam?" asked about it. */
    const val SCREEN_FOR_MS = 2 * 60_000L

    @Volatile private var screen: ScreenRead? = null
    @Volatile private var screenAt = 0L
    /** A small JPEG of the screen behind the sheet (never of a private screen), in memory only. */
    @Volatile private var shot: ByteArray? = null

    /** Keeps what the assistant read of the screen, for the checks; replaces the one before. */
    fun keepScreen(read: ScreenRead?, jpeg: ByteArray?) {
        screen = read
        shot = if (read?.privateScreen == true || read?.pictureOk == false) null else jpeg
        screenAt = SystemClock.elapsedRealtime()
    }

    /** The screen the side key was last pressed on, if that was in the last two minutes. */
    fun freshScreen(): ScreenRead? = screen?.takeIf { SystemClock.elapsedRealtime() - screenAt < SCREEN_FOR_MS }

    /** Its picture, under the same rule; null after a private screen. */
    fun freshShot(): ByteArray? = shot?.takeIf { freshScreen() != null }

    fun forgetScreen() { screen = null; shot = null }

    /** The Compose screen's class name; it exists only in the Gradle build (app/src/compose). */
    const val COMPOSE_HOME = "app.bharosa.ui2.app.ComposeMainActivity"

    @Volatile private var homeClass: Class<*>? = null

    /**
     * Bharosa's main screen in this APK: the Compose screen when it was built in
     * (Gradle build, where the manifest overlay makes it the launcher), else the
     * old MainActivity (the no-SDK APK, which compiles src/main only). Looked up
     * once per process. Every way in (tile, floating mic, widget, assistant sheet,
     * the accessibility service's way back) opens this, so one build never mixes
     * the two screens.
     */
    fun home(ctx: Context): Class<*> = homeClass ?: (
        try { Class.forName(COMPOSE_HOME, false, ctx.classLoader) } catch (_: ClassNotFoundException) { MainActivity::class.java } catch (_: LinkageError) { MainActivity::class.java }
    ).also { homeClass = it }

    /** An intent that brings Bharosa's main screen ([home]) to the front, with nothing asked of it. */
    fun open(ctx: Context): Intent = Intent(ctx, home(ctx))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    private fun base(ctx: Context, from: String) = Intent(ctx, home(ctx))
        .putExtra(EXTRA_FROM, from)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    /**
     * Bharosa, open and listening. Its own action per way in (core EntryActions, review O7): the widget's
     * mic and the tile's PendingIntents were equal by filterEquals, so one overwrote the other's "from".
     */
    fun listen(ctx: Context, from: String): Intent = base(ctx, from).putExtra(EXTRA_LISTEN, true)
        .setAction(EntryActions.listen(from))

    /** Bharosa, handed a widget shortcut's sentence. */
    fun task(ctx: Context, s: Shortcut): Intent = base(ctx, FROM_WIDGET).putExtra(EXTRA_TASK, s.id)
        // One Intent per shortcut, so the launcher keeps three separate taps.
        .setAction(EntryActions.task(s))

    /** Bharosa, handed what was said in the assistant sheet and the screen it read. */
    fun heard(ctx: Context, said: String, read: ScreenRead?): Intent = base(ctx, FROM_ASSISTANT)
        .putExtra(EXTRA_HEARD, said)
        .putExtra(EXTRA_TOKEN, token)
        .apply {
            if (read != null) {
                putExtra(EXTRA_SCREEN_PKG, read.pkg)
                putExtra(EXTRA_SCREEN_PRIVATE, read.privateScreen)
                read.text?.let { putExtra(EXTRA_SCREEN_TEXT, it) }
            }
        }

    /** What an intent asks for: words already said, a shortcut, or only to listen. */
    data class Ask(val from: String, val heard: String?, val task: Shortcut?, val listen: Boolean, val screen: ScreenRead?)

    /** Reads (and checks) an intent; null when it asks for none of these. */
    fun read(i: Intent?): Ask? {
        if (i == null) return null
        val trusted = i.getStringExtra(EXTRA_TOKEN) == token
        val from = i.getStringExtra(EXTRA_FROM)?.takeIf { trusted || it != FROM_ASSISTANT } ?: FROM_TILE
        val heard = if (trusted) i.getStringExtra(EXTRA_HEARD)?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_HEARD) else null
        val read = if (trusted) i.getStringExtra(EXTRA_SCREEN_PKG)?.let {
            ScreenRead(it, i.getStringExtra(EXTRA_SCREEN_TEXT), i.getBooleanExtra(EXTRA_SCREEN_PRIVATE, false))
        } else null
        val task = Shortcut.from(i.getStringExtra(EXTRA_TASK))
        val listen = i.getBooleanExtra(EXTRA_LISTEN, false)
        if (heard == null && task == null && !listen) return null
        return Ask(from, heard, task, listen, read)
    }

    /** Takes the extras off, so a rotation or a return to the app doesn't run them twice. */
    fun clear(i: Intent?) {
        i ?: return
        for (k in listOf(EXTRA_LISTEN, EXTRA_HEARD, EXTRA_SCREEN_TEXT, EXTRA_SCREEN_PKG, EXTRA_SCREEN_PRIVATE, EXTRA_TASK, EXTRA_TOKEN)) i.removeExtra(k)
    }

    /** Bharosa's saved language (the same rule as MainActivity's), for screens shown outside it. */
    fun lang(ctx: Context): Lang {
        val tag = VoiceHelp.startTag(ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("lang", null), Locale.getDefault().language)
        return Lang.entries.first { it.tag.startsWith(tag) }
    }

    /** A sentence longer than this is cut (a recognizer never gives more; an intent might). */
    private const val MAX_HEARD = 500
}
