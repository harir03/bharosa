package app.bharosa.core.setup

import app.bharosa.core.access.Box
import app.bharosa.core.access.Found
import app.bharosa.core.access.Finder
import app.bharosa.core.access.Guard
import app.bharosa.core.access.GuideEnd
import app.bharosa.core.access.GuideJob
import app.bharosa.core.access.GuideNext
import app.bharosa.core.access.Node
import app.bharosa.core.access.Refusal
import app.bharosa.core.access.Screen
import app.bharosa.core.access.TapJob
import app.bharosa.core.access.TapNext
import app.bharosa.core.access.TapWant
import app.bharosa.core.access.WindowKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A page of clickable rows, each a text and, when given, a switch. */
private fun page(pkg: String, title: String, vararg rows: Pair<String, Boolean?>, extra: List<Node> = emptyList()): Screen {
    val nodes = mutableListOf(
        Node(className = "FrameLayout", box = Box(0, 0, 1080, 2400)),
        Node(text = title, parent = 0, box = Box(40, 120, 900, 200)),
    )
    rows.forEachIndexed { i, (label, checked) ->
        val top = 300 + i * 150
        val row = nodes.size
        nodes += Node(clickable = true, parent = 0, box = Box(0, top, 1080, top + 140))
        nodes += Node(text = label, parent = row, box = Box(40, top + 20, 800, top + 120))
        if (checked != null) nodes += Node(className = "Switch", checkable = true, checked = checked, parent = row, box = Box(900, top + 20, 1040, top + 120))
    }
    nodes += extra.map { it.copy(parent = 0) }
    return Screen(pkg, WindowKind.APP, false, true, nodes)
}

private const val DIALOG = "com.google.android.permissioncontroller"

class PermissionGuidesTest {

    @Test fun theGuidePointsAtAllowInThePermissionDialogButTheTapJobNeverActsThere() {
        val mic = page(DIALOG, "Allow Bharosa to record audio?", "While using the app" to null, "Only this time" to null, "Don't allow" to null)
        val g = GuideJob(PermissionGuides.dialog(Perm.MIC), 0)
        val s = assertIs<GuideNext.Show>(g.onScreen(mic, 10))
        assertEquals("While using the app", s.target?.label)
        // Without the onboarding flag the same dialog stays refused, for the guide and the tap job.
        assertEquals(Refusal.BLOCKED_APP, Guard.refuse(mic))
        assertIs<Found.Refused>(Finder.find(mic, listOf("While using the app")))
        val tap = TapJob(TapWant(emptyList(), listOf("While using the app"), inPackages = emptySet()), 0)
        assertIs<TapNext.End>(tap.onScreen(mic, 10))
    }

    @Test fun allowIsNotConfusedWithDontAllow() {
        val cal = page("com.android.permissioncontroller", "Allow Bharosa to access your calendar?", "Allow" to null, "Don't allow" to null)
        val g = GuideJob(PermissionGuides.dialog(Perm.CALENDAR), 0)
        assertEquals("Allow", assertIs<GuideNext.Show>(g.onScreen(cal, 1)).target?.label)
    }

    @Test fun systemUiAndTheInstallerStayRefusedEvenForTheOnboardingGuide() {
        for (pkg in listOf("com.android.systemui", "com.android.packageinstaller")) {
            val g = GuideJob(PermissionGuides.dialog(Perm.MIC), 0)
            val e = assertIs<GuideNext.End>(g.onScreen(page(pkg, "x", "Allow" to null), 1))
            assertEquals(GuideEnd.REFUSED, e.end)
        }
        assertNull(Guard.refuse(page(DIALOG, "t", "Allow" to null), pointInPermissionDialog = true))
        assertEquals(Refusal.BLOCKED_APP, Guard.refuse(page("com.android.systemui", "t"), pointInPermissionDialog = true))
    }

    @Test fun aPasswordFieldStillStopsTheDialogGuide() {
        val weird = page(DIALOG, "Allow?", "Allow" to null, extra = listOf(Node(editable = true, password = true, box = Box(0, 0, 10, 10))))
        val e = assertIs<GuideNext.End>(GuideJob(PermissionGuides.dialog(Perm.CONTACTS), 0).onScreen(weird, 1))
        assertEquals(GuideEnd.REFUSED, e.end)
    }

    @Test fun dndWalksFromTheListToTheSwitchToTheConfirm() {
        val g = GuideJob(PermissionGuides.dnd("Bharosa"), 0)
        val list = page("com.android.settings", "Do Not Disturb access", "Bharosa" to null, "Clock" to null)
        assertEquals(0, assertIs<GuideNext.Show>(g.onScreen(list, 1)).step)
        val detail = page("com.android.settings", "Bharosa", "Allow Do Not Disturb" to false)
        val sw = assertIs<GuideNext.Show>(g.onScreen(detail, 2))
        assertEquals(1, sw.step); assertEquals("Allow Do Not Disturb", sw.target?.label)
        val confirm = page("com.android.settings", "Allow Do Not Disturb for Bharosa?", "Allow" to null, "Cancel" to null)
        assertEquals(2, assertIs<GuideNext.Show>(g.onScreen(confirm, 3)).step)
    }

    @Test fun samsungAndVivoListsWithASwitchPerAppPointAtBharosasRow() {
        val oneUi = page("com.samsung.android.settings", "Do not disturb permission", "Bharosa" to false, "Bixby" to true)
        val s = assertIs<GuideNext.Show>(GuideJob(PermissionGuides.dnd("Bharosa"), 0).onScreen(oneUi, 1))
        assertEquals("Bharosa", s.target?.label)
        val vivo = page("com.vivo.permissionmanager", "Display over other apps", "Bharosa" to false)
        assertNotNull(assertIs<GuideNext.Show>(GuideJob(PermissionGuides.overlay("Bharosa"), 0).onScreen(vivo, 1)).target)
    }

    @Test fun writeSettingsPageOpenedDirectlyPointsAtTheSwitchAndEndsWhenOn() {
        val g = GuideJob(PermissionGuides.writeSettings("Bharosa"), 0)
        val p = page("com.android.settings", "Modify system settings", "Bharosa" to null, "Allow modifying system settings" to false)
        assertEquals(1, assertIs<GuideNext.Show>(g.onScreen(p, 1)).step)
        val on = page("com.android.settings", "Modify system settings", "Bharosa" to null, "Allow modifying system settings" to true)
        assertEquals(GuideEnd.DONE, assertIs<GuideNext.End>(g.onScreen(on, 2)).end)
    }

    @Test fun olderWordingsAndLooseMatchesStillFindTheSwitch() {
        val g = GuideJob(PermissionGuides.overlay("Bharosa"), 0)
        val p = page("com.android.settings", "Bharosa", "Permit drawing over other apps" to false)
        assertEquals("Permit drawing over other apps", assertIs<GuideNext.Show>(g.onScreen(p, 1)).target?.label)
        val l = GuideJob(PermissionGuides.notificationListener("Bharosa"), 0)
        val q = page("com.android.settings", "Bharosa", "Allow notification access" to false)
        assertEquals(1, assertIs<GuideNext.Show>(l.onScreen(q, 1)).step)
    }

    @Test fun batteryDialogAndTheAppInfoFallback() {
        val dialog = page("com.android.settings", "Let app always run in background?", "Allow" to null, "Don't allow" to null)
        assertEquals("Allow", assertIs<GuideNext.Show>(GuideJob(PermissionGuides.battery(), 0).onScreen(dialog, 1)).target?.label)
        val info = PermissionGuides.batteryAppInfo("Bharosa")
        assertEquals(listOf("Bharosa"), info.mustShow)
    }

    @Test fun appInfoGuideForADeniedPermissionGoesPermissionsThenTheRowThenAllow() {
        val g = GuideJob(PermissionGuides.appInfo(Perm.MIC), 0)
        val info = page("com.android.settings", "App info", "Notifications" to null, "Permissions" to null, "Storage" to null)
        assertEquals(0, assertIs<GuideNext.Show>(g.onScreen(info, 1)).step)
        val perms = page("com.android.settings", "App permissions", "Microphone" to null, "Calendar" to null)
        assertEquals("Microphone", assertIs<GuideNext.Show>(g.onScreen(perms, 2)).target?.label)
        val mic = page("com.android.settings", "Microphone permission", "Allow only while using the app" to false, "Ask every time" to false, "Don't allow" to true)
        assertEquals(2, assertIs<GuideNext.Show>(g.onScreen(mic, 3)).step)
    }

    @Test fun everyStepWithAPageHasAGuideAndEveryLineIsInThreeScripts() {
        for (s in PlanStep.entries) {
            val g = PermissionGuides.forStep(s, "Bharosa")
            if (s.kind == PlanKind.DIALOG || s.kind == PlanKind.SETTINGS_PAGE) {
                val w = assertNotNull(g, "$s")
                for (st in w.steps) assertTrue(st.say.hi.any { it in '\u0900'..'\u097F' } && st.say.te.any { it in '\u0C00'..'\u0C7F' }, "$s: ${st.say}")
            } else assertNull(g, "$s")
        }
    }
}

class OnboardingGuideWaitsForThePageTest {
    private val own = Screen(Guard.OWN_PACKAGE, WindowKind.APP, false, true, listOf(Node(text = "Bharosa", box = Box(0, 0, 10, 10))))

    @Test fun bharosaStillInFrontBeforeThePageOpensIsAWaitNotAnEnd() {
        for (s in PlanStep.entries) {
            val w = PermissionGuides.forStep(s, "Bharosa") ?: continue
            assertTrue(w.waitForPage, "$s")
            val g = GuideJob(w, 0)
            assertIs<GuideNext.Wait>(g.onScreen(own, 10), "$s")
        }
        assertTrue(PermissionGuides.batteryAppInfo("Bharosa").waitForPage)
    }

    @Test fun afterAStepShowedBackInBharosaEndsTheGuide() {
        val g = GuideJob(PermissionGuides.dialog(Perm.MIC), 0)
        g.onScreen(page(DIALOG, "Allow Bharosa to record audio?", "While using the app" to null), 5)
        assertEquals(GuideEnd.LEFT, assertIs<GuideNext.End>(g.onScreen(own, 10)).end)
    }
}
