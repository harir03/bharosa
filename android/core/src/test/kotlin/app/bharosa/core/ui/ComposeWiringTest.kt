package app.bharosa.core.ui

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The new Compose screen is the launcher only in the Gradle build; the no-SDK
 * APK (tools/apk-nosdk) keeps the old screen and never sees Compose code.
 */
class ComposeWiringTest {
    private fun file(rel: String): File = listOf(File("../$rel"), File(rel), File("../../$rel")).firstOrNull { it.exists() } ?: fail("$rel not found")
    private val android = "http://schemas.android.com/apk/res/android"
    private val tools = "http://schemas.android.com/tools"

    private fun activities(rel: String): List<Element> {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = f.newDocumentBuilder().parse(file(rel))
        val list = doc.getElementsByTagName("activity")
        return (0 until list.length).map { list.item(it) as Element }
    }

    private fun Element.filters(): List<Element> = getElementsByTagName("intent-filter").let { l -> (0 until l.length).map { l.item(it) as Element } }
    private fun Element.has(tag: String, name: String): Boolean = getElementsByTagName(tag).let { l -> (0 until l.length).any { (l.item(it) as Element).getAttributeNS(android, "name") == name } }

    @Test fun overlayMakesComposeTheLauncher() {
        val acts = activities("app/src/compose/AndroidManifest.xml").associateBy { it.getAttributeNS(android, "name") }
        val compose = acts.getValue("app.bharosa.ui2.app.ComposeMainActivity")
        assertTrue(compose.filters().any { it.has("category", "android.intent.category.LAUNCHER") })
        assertTrue(compose.filters().any { it.has("action", "android.intent.action.ASSIST") })
        assertTrue(compose.filters().any { it.has("action", "android.intent.action.SEND") })
        assertTrue(compose.filters().any { f -> f.has("action", "android.intent.action.SEND") &&
            f.getElementsByTagName("data").let { l -> (0 until l.length).any { (l.item(it) as Element).getAttributeNS(android, "mimeType") == "audio/*" } } },
            "recordings are shared to the Compose screen")
        val old = acts.getValue("app.bharosa.MainActivity")
        assertTrue(old.filters().isNotEmpty() && old.filters().all { it.getAttributeNS(tools, "node") == "remove" })
        // Same config changes as the old screen, so a font-size fix does not restart a request.
        val mainOld = activities("app/src/main/AndroidManifest.xml").first { it.getAttributeNS(android, "name") == ".MainActivity" }
        val need = mainOld.getAttributeNS(android, "configChanges").split('|').toSet()
        assertEquals(need, compose.getAttributeNS(android, "configChanges").split('|').toSet())
    }

    @Test fun noSdkApkStaysOnTheOldScreen() {
        val mainOld = activities("app/src/main/AndroidManifest.xml")
        assertEquals(listOf(".MainActivity"), mainOld.map { it.getAttributeNS(android, "name") })
        assertTrue(mainOld.single().filters().any { it.has("category", "android.intent.category.LAUNCHER") })
        val nosdk = file("tools/apk-nosdk/build.gradle.kts").readText()
        assertFalse("src/compose" in nosdk)
        val sh = file("tools/apk-nosdk/build.sh").readText()
        assertTrue("\$app/AndroidManifest.xml" in sh && "--dir \"\$app/res\"" in sh, "build.sh reads src/main only")
    }

    @Test fun gradleBuildPointsBothBuildTypesAtTheOverlay() {
        val g = file("app/build.gradle.kts").readText()
        assertTrue("sourceSets[\"debug\"].manifest.srcFile(\"src/compose/AndroidManifest.xml\")" in g)
        assertTrue("sourceSets[\"release\"].manifest.srcFile(\"src/compose/AndroidManifest.xml\")" in g)
        assertTrue("sourceSets[\"main\"].java.srcDir(\"src/compose/java\")" in g)
        assertTrue("org.jetbrains.kotlin.plugin.compose" in g)
    }
}
