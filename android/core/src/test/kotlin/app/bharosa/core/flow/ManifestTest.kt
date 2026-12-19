package app.bharosa.core.flow

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import org.w3c.dom.Element

/**
 * Static checks of app/src/main/AndroidManifest.xml and the backup rules, on
 * the JVM. They do not replace aapt or lint (laptop only): they check the
 * XML parses and says what the build relies on.
 */
class ManifestTest {
    private val android = "http://schemas.android.com/apk/res/android"

    private fun file(rel: String): File =
        listOf(File("../$rel"), File(rel)).firstOrNull { it.isFile } ?: fail("$rel not found from ${File(".").absolutePath}")

    private fun parse(rel: String) = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        .newDocumentBuilder().parse(file(rel)).documentElement

    private fun Element.all(tag: String): List<Element> =
        getElementsByTagName(tag).let { nl -> (0 until nl.length).map { nl.item(it) as Element } }

    private val manifest by lazy { parse("app/src/main/AndroidManifest.xml") }

    @Test fun noInternetAndNoBackup() {
        val tools = "http://schemas.android.com/tools"
        val all = manifest.all("uses-permission")
        // INTERNET may appear only as tools:node="remove" (it strips the one the LiteRT-LM library asks for).
        val perms = all.filter { it.getAttributeNS(tools, "node") != "remove" }.map { it.getAttributeNS(android, "name") }
        assertTrue(perms.none { it.endsWith(".INTERNET") }, "$perms")
        val removed = all.filter { it.getAttributeNS(tools, "node") == "remove" }.map { it.getAttributeNS(android, "name") }
        assertEquals(listOf("android.permission.INTERNET"), removed)
        val app = manifest.all("application").single()
        assertEquals("false", app.getAttributeNS(android, "allowBackup"))
        assertEquals("@xml/data_extraction_rules", app.getAttributeNS(android, "dataExtractionRules"))
    }

    /** Review B3: a FONT_SCALE fix (and dark mode, display size) must not recreate the Activity mid-request. */
    @Test fun mainActivityHandlesItsOwnConfigChanges() {
        val act = manifest.all("activity").single { it.getAttributeNS(android, "name") == ".MainActivity" }
        val changes = act.getAttributeNS(android, "configChanges").split('|').toSet()
        val needed = setOf("fontScale", "density", "uiMode", "locale", "layoutDirection", "orientation",
            "screenSize", "screenLayout", "smallestScreenSize", "keyboardHidden")
        assertTrue(changes.containsAll(needed), "missing from configChanges: ${needed - changes}")
        val main = file("app/src/main/java/app/bharosa/MainActivity.kt").readText()
        assertTrue(main.contains("override fun onConfigurationChanged("), "MainActivity must redraw on a config change")
        assertTrue(main.contains("main.removeCallbacksAndMessages(null)"), "onDestroy must drop posted callbacks")
    }

    @Test fun queriesCoverEveryPackageTheMatcherCanName() {
        val queried = manifest.all("queries").single().all("package").map { it.getAttributeNS(android, "name") }.toSet()
        val matcher = file("core/src/main/kotlin/app/bharosa/core/Matcher.kt").readText()
        val names = matcher.substringAfter("private val appNames").substringBefore("\n    )")
        val pkgs = Regex("\"((?:com|org|in|net)\\.[a-z0-9_.]+)\"").findAll(names).map { it.groupValues[1] }.toSet()
        assertTrue(pkgs.size >= 4, "parsed $pkgs")
        assertTrue(queried.containsAll(pkgs), "missing from <queries>: ${pkgs - queried}")
        assertTrue("com.google.android.apps.maps" in queried)
    }

    @Test fun backupRulesExcludeEveryDomainFromCloudAndTransfer() {
        val rules = parse("app/src/main/res/xml/data_extraction_rules.xml")
        assertEquals("data-extraction-rules", rules.tagName)
        val domains = setOf("root", "file", "database", "sharedpref", "external")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val s = rules.all(section).single()
            assertTrue(s.all("include").isEmpty(), "$section has an include")
            val ex = s.all("exclude")
            assertEquals(domains, ex.map { it.getAttribute("domain") }.toSet(), section)
            assertTrue(ex.all { it.getAttribute("path") == "." }, section)
        }
    }
}
