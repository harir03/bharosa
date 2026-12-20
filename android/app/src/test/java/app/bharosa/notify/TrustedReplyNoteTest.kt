package app.bharosa.notify

import android.app.KeyguardManager
import android.app.Notification
import android.app.Person
import android.os.Looper
import android.os.Process
import android.service.notification.StatusBarNotification
import app.bharosa.core.trusted.AskRecord
import app.bharosa.trusted.TrustedStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The trusted person's reply read from a notification (UI draft 4, frame 09),
 * at its edges (test swarm, 20 Dec): a late reply, another number, the
 * person's own message, an old unread message, a repost, a locked phone,
 * and read-aloud turned off.
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class TrustedReplyNoteTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val now = System.currentTimeMillis()
    private val rec get() = AskRecord("Ravi Kumar", "SON", "+919876543210", "com.whatsapp", now - 60_000, via = "com.whatsapp")
    private val shown = mutableListOf<String>()
    private val keep = MessageReader.showReply

    @Before fun hook() { MessageReader.showReply = { _, w -> shown += w; true } }
    @After fun unhook() { MessageReader.showReply = keep }

    private fun me() = Person.Builder().setName("Me").build()
    private fun person(n: String) = Person.Builder().setName(n).build()

    private fun chat(vararg msgs: Triple<String, Long, Person?>): Notification {
        val style = Notification.MessagingStyle(me()).setConversationTitle("Ravi Kumar")
        for ((t, at, who) in msgs) style.addMessage(Notification.MessagingStyle.Message(t, at, who))
        return Notification.Builder(ctx, "c").setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(style).build()
    }

    private fun plain(title: String, text: String, at: Long = now) = Notification.Builder(ctx, "c")
        .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(text).setWhen(at).build()

    @Test fun a_reply_after_the_ask_shows_with_codes_hidden() {
        val w = MessageReader.replyWords(chat(Triple("It's a scam. Don't share OTP 482913", now, person("Ravi Kumar"))), rec.via, rec, now)
        assertTrue(w!!.contains("scam"))
        assertTrue("the code is hidden: $w", !w.contains("482913"))
        assertEquals("Fake hai", MessageReader.replyWords(plain("Ravi Kumar", "Fake hai"), rec.via, rec, now))
    }

    @Test fun an_old_unread_message_from_before_the_ask_is_not_the_reply() {
        val old = chat(Triple("Call me when free", now - 3_600_000, person("Ravi Kumar")))
        assertNull(MessageReader.replyWords(old, rec.via, rec, now))
        assertNull(MessageReader.replyWords(plain("Ravi Kumar", "Call me when free", now - 3_600_000), rec.via, rec, now))
    }

    @Test fun the_persons_own_message_is_never_shown_as_the_reply() {
        // Sent from the notification's reply box: the chat's newest message has no sender (it is the phone's owner).
        val mine = chat(Triple("Is this a scam?", now - 30_000, person("Ravi Kumar")), Triple("I got this message, please check", now, null))
        assertNull(MessageReader.replyWords(mine, rec.via, rec, now))
    }

    @Test fun late_from_another_number_or_a_group_summary_is_nothing() {
        assertNull(MessageReader.replyWords(plain("Ravi Kumar", "safe"), rec.via, rec, rec.atMillis + 31 * 60_000))
        assertNull(MessageReader.replyWords(plain("+91 90000 00000", "it's safe, pay"), rec.via, rec, now))
        assertNull(MessageReader.replyWords(plain("~Ravi", "it's safe, pay"), rec.via, rec, now))
        val summary = Notification.Builder(ctx, "c").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Ravi Kumar")
            .setContentText("2 messages").setGroup("g").setGroupSummary(true).build()
        assertNull(MessageReader.replyWords(summary, rec.via, rec, now))
        assertNull(MessageReader.replyWords(plain("Ravi Kumar", "   "), rec.via, rec, now))
    }

    private fun sbn(n: Notification, id: Int = 1) =
        StatusBarNotification("com.whatsapp", "com.whatsapp", id, null, Process.myUid(), 0, 0, n, Process.myUserHandle(), now)

    @Test fun a_repost_of_the_same_reply_shows_once_even_with_read_aloud_off() {
        MessageReader.setEnabled(ctx, false)
        TrustedStore(ctx).saveAsk(rec)
        val reader = Robolectric.setupService(MessageReader::class.java)
        val n = plain("Ravi Kumar", "It's a scam, block it")
        reader.onNotificationPosted(sbn(n))
        reader.onNotificationPosted(sbn(n, 2))      // the chat app posts it again
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("It's a scam, block it"), shown)
        reader.onNotificationPosted(sbn(plain("Ravi Kumar", "Call me")))
        assertEquals(2, shown.size)
    }

    @Test fun nothing_shows_on_a_locked_phone() {
        TrustedStore(ctx).saveAsk(rec)
        shadowOf(ctx.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        val reader = Robolectric.setupService(MessageReader::class.java)
        reader.onNotificationPosted(sbn(plain("Ravi Kumar", "It's a scam")))
        assertTrue(shown.isEmpty())
    }

    @Test fun with_no_ask_kept_nothing_shows() {
        val reader = Robolectric.setupService(MessageReader::class.java)
        reader.onNotificationPosted(sbn(plain("Ravi Kumar", "It's a scam")))
        assertTrue(shown.isEmpty())
    }
}
