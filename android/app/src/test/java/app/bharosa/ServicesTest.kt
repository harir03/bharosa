package app.bharosa

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Smoke test that Robolectric resolves a system service (first run with the Android SDK, 20 Dec). */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [36])
class ServicesTest {
    @Test fun audioServiceResolvesAndRingerModeRoundTrips() {
        val am = RuntimeEnvironment.getApplication().service<AudioManager>()
        am.ringerMode = AudioManager.RINGER_MODE_SILENT
        assertEquals(AudioManager.RINGER_MODE_SILENT, am.ringerMode)
    }
}
