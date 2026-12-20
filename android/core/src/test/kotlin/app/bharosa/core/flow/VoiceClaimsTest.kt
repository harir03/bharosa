package app.bharosa.core.flow

import app.bharosa.core.voice.Engine
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/** Review B4: every privacy line on screen must be true for the engine actually used. */
class VoiceClaimsTest {

    @Test fun headerCountsOnlyBharosasOwnCalls() {
        val h = Readout.header(null, null, null, null, null)
        assertTrue(h.startsWith("Bharosa network calls: 0"), h)
        assertFalse(h.contains("Cloud", ignoreCase = true), h)
    }

    @Test fun networkCounterSaysTheRealCountAndWhetherTheCloudIsOn() {
        assertEquals("Bharosa network calls: 0", VoiceClaims.network(0, cloudOn = false))
        assertEquals("Bharosa network calls: 0 (cloud AI on)", VoiceClaims.network(0, cloudOn = true))
        assertEquals("Bharosa network calls: 5 (cloud AI on)", VoiceClaims.network(5, cloudOn = true))
        assertEquals("Bharosa network calls: 5 (cloud AI now off)", VoiceClaims.network(5, cloudOn = false))
    }

    @Test fun netCounterCountsEveryRequestTriedAcrossThreads() {
        val c = NetCounter()
        assertEquals(0, c.total)
        assertEquals(1, c.sent())
        val threads = List(8) { Thread { repeat(250) { c.sent() } } }
        threads.forEach { it.start() }; threads.forEach { it.join() }
        assertEquals(2001, c.total)
    }

    @Test fun sherpaIsOnThePhone() {
        assertEquals("on this phone (sherpa-onnx), audio stays on the phone", VoiceClaims.voiceIn(Engine.SHERPA))
    }

    @Test fun androidRecognizerNeverClaimsOffline() {
        val s = VoiceClaims.voiceIn(Engine.ANDROID)
        assertTrue(s.contains("may use the internet unless airplane mode is on"), s)
        assertFalse(s.contains("offline", ignoreCase = true), s)
        assertFalse(s.contains("stays on the phone"), s)
    }

    @Test fun statusLineNamesTheEngineAndNeverSaysOffline() {
        for (e in Engine.entries) {
            val s = VoiceClaims.status("తెలుగు", e)
            assertTrue(s.startsWith("Language: తెలుగు  ·  Voice in: " + VoiceClaims.voiceIn(e)), s)
            assertFalse(s.contains("Offline"), s)
            assertTrue(s.endsWith("No internet used by Bharosa"), s)
            val c = VoiceClaims.status("తెలుగు", e, "Gemini (cloud AI, uses the internet)", cloud = true)
            assertTrue(c.endsWith("Cloud AI on: requests go over the internet"), c)
        }
    }

    @Test fun heardAndYesLinesCarryTheEngine() {
        assertEquals("voice in: ${VoiceClaims.voiceIn(Engine.ANDROID)}; Android 420 ms",
            VoiceClaims.heardDetail(Engine.ANDROID, "Android 420 ms"))
        assertEquals("voice in: ${VoiceClaims.voiceIn(Engine.SHERPA)}", VoiceClaims.heardDetail(Engine.SHERPA, null))
        assertTrue(VoiceClaims.listeningForYes(Engine.ANDROID).contains("by itself"))
    }

    @Test fun firstRunMicLineSaysWhenTheMicOpensAndWhereAudioMayGo() {
        val w = VoiceClaims.MIC_WHY
        assertTrue(w.en.contains("again by itself"), w.en)
        assertTrue(w.en.contains("may use the internet unless airplane mode is on"), w.en)
        assertFalse(w.en.contains("nothing leaves the phone"), w.en)
        assertFalse(w.en.contains("only after"), w.en)
        for (t in listOf(w.hi, w.te)) {
            assertTrue(t.isNotBlank())
            assertTrue(t.contains("इंटरनेट") || t.contains("ఇంటర్నెట్"), t)
        }
    }

    /** The old claims are gone from the app's own sources (MainActivity, FirstRun). */
    @Test fun oldClaimsAreGoneFromTheScreenCode() {
        val root = listOf(File("../app/src/main/java/app/bharosa"), File("app/src/main/java/app/bharosa"))
            .firstOrNull { it.isDirectory } ?: fail("app sources not found from ${File(".").absolutePath}")
        val main = File(root, "MainActivity.kt").readText()
        val first = File(root, "ui/FirstRun.kt").readText()
        assertFalse(main.contains("·  Offline\""), "MainActivity still shows Offline")
        assertFalse(first.contains("nothing leaves the phone"), "FirstRun still says nothing leaves the phone")
        assertTrue(first.contains("VoiceClaims.MIC_WHY"), "FirstRun uses the checked wording")
    }
}
