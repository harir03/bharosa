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
 * The old screen, app.bharosa.MainActivity, stays declared and reachable by name.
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
        session.onIntent(intent, first = savedInstanceState == null)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        session.onIntent(intent, first = true)
    }

    override fun onResume() { super.onResume(); session.resumed() }
    override fun onPause() { session.paused(); super.onPause() }
    override fun onDestroy() { session.destroy(); super.onDestroy() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); session.save(outState) }

    /** configChanges in the manifest (as MainActivity): a font-size fix must not restart the request. Compose redraws by itself. */
    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig) }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        session.onResult(requestCode, resultCode, data)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        session.onPermission(requestCode)
    }
}
