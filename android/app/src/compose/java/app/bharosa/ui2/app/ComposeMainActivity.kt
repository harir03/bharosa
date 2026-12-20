package app.bharosa.ui2.app

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import app.bharosa.ui2.state.UiStore

/** Keeps the screen state through a rotation or a font-size change. */
class UiViewModel : ViewModel() { val store = UiStore() }

/**
 * The launcher in the Gradle build (manifest overlay app/src/compose/AndroidManifest.xml).
 * The old screen, app.bharosa.MainActivity, stays declared and reachable by name;
 * Bharosa's own ways in open this one (app.bharosa.Entry.home) and their
 * extras and Share intents arrive as an [EntryRequest] (EntryIntents.kt).
 * Everything a request does goes through [Session], which reuses the same Flow,
 * voices, recipes and meters as MainActivity. Phone-only, untested.
 */
class ComposeMainActivity : ComponentActivity() {
    private lateinit var session: Session

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = ViewModelProvider(this)[UiViewModel::class.java].store
        session = Session(this, store)
        session.restore(savedInstanceState)
        setContent { AppRoot(store, session) }
        // The ways in (EntryIntents.kt): side key, tile, widget, floating mic, assistant sheet, Share.
        if (savedInstanceState == null) EntryIntents.take(intent)?.let { session.handle(it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        EntryIntents.take(intent)?.let { session.handle(it) }
    }

    override fun onResume() { super.onResume(); session.resumed() }
    override fun onPause() { session.paused(); super.onPause() }
    override fun onDestroy() { session.destroy(); super.onDestroy() }

    /** A headset's button starts and stops listening while Bharosa is in front (entry/HeadsetButton). */
    // super is androidx.core's ComponentActivity.dispatchKeyEvent, marked library-internal; overriding
    // Activity.dispatchKeyEvent and calling super is the normal pattern, so lint's RestrictedApi is a false alarm here.
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean = session.onKey(event) || super.dispatchKeyEvent(event)
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); session.save(outState) }

    /** configChanges in the manifest (as MainActivity): a font-size fix must not restart the request. Compose redraws by itself. */
    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig) }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        session.onResult(requestCode, resultCode, data)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        session.onPermission(requestCode)
    }
}
