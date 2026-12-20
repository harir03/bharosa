package app.bharosa.core.ui

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Both builds open one main screen from everywhere: the no-SDK APK
 * (src/main/AndroidManifest.xml alone) and the Gradle build (src/main with the
 * Compose overlay laid over it). The overlay is applied here the way the
 * manifest merger does for what it uses (tools:node="remove" on a filter,
 * tools:replace on an attribute, new elements added), then each build must have
 * exactly one launcher, one side-key target, one "Check with Bharosa" text
 * share, one "Read aloud" text share, one picture share and one recording share, all on that build's
 * main screen. Not the real merger (no Android SDK here).
 */
class EntryRoutingTest {
    private fun file(rel: String): File = listOf(File("../$rel"), File(rel), File("../../$rel")).firstOrNull { it.exists() } ?: fail("$rel not found")
    private val android = "http://schemas.android.com/apk/res/android"
    private val tools = "http://schemas.android.com/tools"
    private val pkg = "app.bharosa"
    private val compose = "app.bharosa.ui2.app.ComposeMainActivity"
    private val old = "app.bharosa.MainActivity"

    private data class Filter(val actions: Set<String>, val categories: Set<String>, val mimes: Set<String>, val label: String?)
    private class Comp(val alias: Boolean, var target: String?, var label: String?, val filters: MutableList<Filter>)

    private fun full(n: String) = if (n.startsWith(".")) pkg + n else n
    private fun Element.a(n: String): String? = getAttributeNS(android, n).takeIf { it.isNotEmpty() }
    private fun Element.t(n: String): String? = getAttributeNS(tools, n).takeIf { it.isNotEmpty() }
    private fun Element.kids(tag: String): List<Element> = (0 until childNodes.length).map { childNodes.item(it) }.filterIsInstance<Element>().filter { it.tagName == tag }
    private fun Element.filter() = Filter(
        kids("action").mapNotNull { it.a("name") }.toSet(),
        kids("category").mapNotNull { it.a("name") }.toSet(),
        kids("data").mapNotNull { it.a("mimeType") }.toSet(),
        a("label"),
    )
    private fun same(x: Filter, y: Filter) = x.actions == y.actions && x.categories == y.categories && x.mimes == y.mimes

    /** The application's activities and aliases, in order, by full class name. */
    private fun components(rel: String): List<Pair<String, Element>> {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val app = f.newDocumentBuilder().parse(file(rel)).documentElement.kids("application").single()
        return (0 until app.childNodes.length).map { app.childNodes.item(it) }.filterIsInstance<Element>()
            .filter { it.tagName == "activity" || it.tagName == "activity-alias" }
            .map { full(it.a("name") ?: fail("no name in $rel")) to it }
    }

    private fun build(withOverlay: Boolean): Map<String, Comp> {
        val out = linkedMapOf<String, Comp>()
        for ((name, e) in components("app/src/main/AndroidManifest.xml")) {
            out[name] = Comp(e.tagName == "activity-alias", e.a("targetActivity")?.let(::full), e.a("label"), e.kids("intent-filter").map { it.filter() }.toMutableList())
        }
        if (!withOverlay) return out
        for ((name, e) in components("app/src/compose/AndroidManifest.xml")) {
            val c = out[name]
            if (c == null) {
                out[name] = Comp(e.tagName == "activity-alias", e.a("targetActivity")?.let(::full), e.a("label"), e.kids("intent-filter").map { it.filter() }.toMutableList())
                continue
            }
            val replace = e.t("replace")?.split(',')?.map { it.trim().removePrefix("android:") }.orEmpty()
            e.a("targetActivity")?.let(::full)?.let { t ->
                if (c.target != null && c.target != t && "targetActivity" !in replace) fail("$name: targetActivity differs without tools:replace (merger error)")
                c.target = t
            }
            e.a("label")?.let { l ->
                if (c.label != null && c.label != l && "label" !in replace) fail("$name: label differs without tools:replace (merger error)")
                c.label = l
            }
            for (fe in e.kids("intent-filter")) {
                val f = fe.filter()
                if (fe.t("node") == "remove") { assertTrue(c.filters.removeAll { same(it, f) }, "$name: removes a filter src/main does not have") }
                else c.filters += f
            }
        }
        return out
    }

    /** The activity each component opens (an alias opens its target), for filters matching [m]. */
    private fun targets(cs: Map<String, Comp>, m: (Filter) -> Boolean): List<Pair<String, String?>> =
        cs.flatMap { (n, c) -> c.filters.filter(m).map { (c.target ?: n) to (it.label ?: c.label) } }

    private fun checkBuild(cs: Map<String, Comp>, home: String) {
        val launcher = targets(cs) { "android.intent.action.MAIN" in it.actions && "android.intent.category.LAUNCHER" in it.categories }
        assertEquals(listOf(home), launcher.map { it.first }, "one launcher")
        assertEquals(listOf(home), targets(cs) { "android.intent.action.ASSIST" in it.actions }.map { it.first }, "one side-key target")
        assertEquals(listOf(home), targets(cs) { "android.intent.action.VOICE_COMMAND" in it.actions }.map { it.first }, "one voice-command target")
        val text = targets(cs) { "android.intent.action.SEND" in it.actions && "text/plain" in it.mimes }
        assertEquals(listOf("@string/share_check", "@string/share_read"), text.map { it.second }.sortedBy { it }, "one check and one read-aloud text share")
        assertTrue(text.all { it.first == home }, "text shares open $home: $text")
        val pic = targets(cs) { "android.intent.action.SEND" in it.actions && it.mimes.any { m -> m.startsWith("image/") } }
        assertEquals(listOf(home to "@string/share_check"), pic, "one picture share")
        // A voice note, call recording or video (20 Dec): one share target, on the same screen.
        val sound = targets(cs) { "android.intent.action.SEND" in it.actions && "audio/*" in it.mimes }
        assertEquals(listOf(home to "@string/share_check"), sound, "one recording share")
        val video = targets(cs) { "android.intent.action.SEND" in it.actions && "video/*" in it.mimes }
        assertEquals(listOf(home to "@string/share_check"), video, "one video share")
        // Every alias points at a declared activity.
        for ((n, c) in cs) if (c.alias) assertTrue(cs[c.target]?.alias == false, "$n targets ${c.target}, not a declared activity")
    }

    @Test fun noSdkApkRoutesEverythingToTheOldScreen() = checkBuild(build(withOverlay = false), old)

    @Test fun gradleBuildRoutesEverythingToTheComposeScreen() {
        val cs = build(withOverlay = true)
        checkBuild(cs, compose)
        assertTrue(cs.getValue(old).filters.isEmpty(), "the old screen keeps no filters in the Gradle build")
    }

    @Test fun overlayDeclaresTheAliasAfterItsTarget() {
        val names = components("app/src/compose/AndroidManifest.xml").map { it.first }
        val alias = names.indexOf("app.bharosa.ReadAloud")
        assertTrue(alias > names.indexOf(compose) && names.indexOf(compose) >= 0, "ReadAloud after ComposeMainActivity: $names")
    }

    @Test fun waysInOpenEntryHomeNotMainActivityByClass() {
        val src = file("app/src/main/java/app/bharosa")
        val byClass = src.walkTopDown().filter { it.isFile && it.extension == "kt" && it.name != "MainActivity.kt" && it.name != "Entry.kt" }
            .filter { "MainActivity::class" in it.readText() || "bharosa.MainActivity" in it.readText() }.map { it.name }.toList()
        assertEquals(emptyList(), byClass, "open the main screen with Entry.home / Entry.open")
        val entry = file("app/src/main/java/app/bharosa/Entry.kt").readText()
        assertTrue("const val COMPOSE_HOME = \"$compose\"" in entry)
        assertTrue("Intent(ctx, home(ctx))" in entry)
        assertTrue(file("app/src/compose/java/app/bharosa/ui2/app/ComposeMainActivity.kt").exists())
        // Both screens recognise the Read aloud alias by the same name end.
        val intents = file("app/src/compose/java/app/bharosa/ui2/app/EntryIntents.kt").readText()
        assertTrue("READ_ALOUD_ALIAS = \".ReadAloud\"" in intents)
        assertTrue("endsWith(\".ReadAloud\")" in file("app/src/main/java/app/bharosa/MainActivity.kt").readText())
        // The Compose screen hands every intent to the session through EntryIntents.
        val act = file("app/src/compose/java/app/bharosa/ui2/app/ComposeMainActivity.kt").readText()
        assertEquals(2, Regex("""EntryIntents\.take\(intent\)\?\.let \{ session\.handle\(it\) \}""").findAll(act).count(), "onCreate and onNewIntent")
    }

    /** The recordings and screenshots for a trusted person: a provider nobody can open without Bharosa's one-time grant. */
    @Test fun askFilesProviderIsPrivateAndGrantOnly() {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val appEl = f.newDocumentBuilder().parse(file("app/src/main/AndroidManifest.xml")).documentElement.kids("application").single()
        val p = appEl.kids("provider").single { it.a("name") == ".trusted.AskFileProvider" }
        assertEquals("false", p.a("exported"))
        assertEquals("true", p.a("grantUriPermissions"))
        assertEquals("app.bharosa.askfiles", p.a("authorities"))
        assertTrue("const val AUTHORITY = \"app.bharosa.askfiles\"" in file("app/src/main/java/app/bharosa/trusted/AskFileProvider.kt").readText())
        // Its own authority is Bharosa's, so a shared address can never point back into it (core SharedUri).
        assertTrue(!app.bharosa.core.entry.SharedUri.acceptable("content", "app.bharosa.askfiles", "app.bharosa"))
    }
}
