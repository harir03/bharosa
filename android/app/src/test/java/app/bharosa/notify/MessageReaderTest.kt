package app.bharosa.notify

import android.app.Notification
import android.os.Looper
import android.os.Process
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

/** Review O10: a TextToSpeech that failed to start is not kept; the next message tries a new one. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class MessageReaderTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @After fun clean() { ShadowTextToSpeech.reset() }

    private fun message(key: Int, text: String): StatusBarNotification {
        val n = Notification.Builder(ctx, "c")
            .setContentTitle("Ravi")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        return StatusBarNotification("com.whatsapp", "com.whatsapp", key, null, Process.myUid(), 0, 0, n, Process.myUserHandle(), 0L)
    }

    @Test fun failedStartIsShutAndTheNextMessageMakesANewEngine() {
        MessageReader.setEnabled(ctx, true)
        val reader = Robolectric.setupService(MessageReader::class.java)

        reader.onNotificationPosted(message(1, "Are you coming for lunch"))
        shadowOf(Looper.getMainLooper()).idle()
        val first = ShadowTextToSpeech.getLastTextToSpeechInstance()
        assertNotNull("the first message starts a TextToSpeech", first)
        shadowOf(first).onInitListener.onInit(TextToSpeech.ERROR)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("a TextToSpeech that failed to start is shut down", shadowOf(first).isShutdown)

        reader.onNotificationPosted(message(2, "I am at the gate"))
        shadowOf(Looper.getMainLooper()).idle()
        val second = ShadowTextToSpeech.getLastTextToSpeechInstance()
        assertNotSame("the next message tries a new TextToSpeech", first, second)
    }
}
