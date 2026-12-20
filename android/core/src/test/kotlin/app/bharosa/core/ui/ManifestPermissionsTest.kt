package app.bharosa.core.ui

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * Review (20 Dec): two branches each added READ_CONTACTS, so the merged
 * src/main/AndroidManifest.xml declared it twice. The manifest merger reports
 * a duplicated element for that; each permission is declared once.
 */
class ManifestPermissionsTest {
    private fun file(rel: String): File = listOf(File("../$rel"), File(rel), File("../../$rel")).firstOrNull { it.exists() } ?: fail("$rel not found")
    private val android = "http://schemas.android.com/apk/res/android"

    @Test fun eachPermissionIsDeclaredOnce() {
        for (rel in listOf("app/src/main/AndroidManifest.xml", "app/src/compose/AndroidManifest.xml")) {
            val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            val root = f.newDocumentBuilder().parse(file(rel)).documentElement
            val names = (0 until root.childNodes.length).map { root.childNodes.item(it) }.filterIsInstance<Element>()
                .filter { it.tagName == "uses-permission" }.map { it.getAttributeNS(android, "name") }
            val twice = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
            assertEquals(emptySet(), twice, "declared more than once in $rel")
        }
    }
}
