package app.bharosa.core.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LanguagePackTest {
    @Test fun statesFollowWhatAndroidReports() {
        assertEquals(PackState.READY, LanguagePack.speechState("en-IN", listOf("en-US"), emptyList(), emptyList(), emptyList()))
        assertEquals(PackState.DOWNLOADING, LanguagePack.speechState("hi-IN", emptyList(), listOf("hi-IN"), listOf("hi-IN"), emptyList()))
        assertEquals(PackState.CAN_DOWNLOAD, LanguagePack.speechState("te-IN", emptyList(), emptyList(), listOf("te_IN"), listOf("te-IN")))
        assertEquals(PackState.ONLINE_ONLY, LanguagePack.speechState("te-IN", emptyList(), emptyList(), emptyList(), listOf("te")))
        assertEquals(PackState.NOT_SUPPORTED, LanguagePack.speechState("te-IN", listOf("ta-IN"), emptyList(), emptyList(), emptyList()))
        // "tel" is not Telugu's two-letter tag "te".
        assertEquals(PackState.NOT_SUPPORTED, LanguagePack.speechState("te-IN", listOf("tel"), emptyList(), emptyList(), emptyList()))
    }

    @Test fun onlyMissingThingsGetADownloadButton() {
        assertTrue(LanguagePack.speechLine(PackState.CAN_DOWNLOAD).second)
        assertFalse(LanguagePack.speechLine(PackState.READY).second)
        assertFalse(LanguagePack.speechLine(PackState.ONLINE_ONLY).second)
        assertTrue(LanguagePack.voiceLine(false).second)
        assertFalse(LanguagePack.voiceLine(true).second)
        for (s in PackState.entries) assertTrue(LanguagePack.speechLine(s).first.te.isNotBlank())
    }
}
