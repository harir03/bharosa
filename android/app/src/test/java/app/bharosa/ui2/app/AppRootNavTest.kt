package app.bharosa.ui2.app

import androidx.navigation.NavGraph
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The back stack after the session asks for a screen (AppRoot's goTo); review O15. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class AppRootNavTest {
    private fun nav(start: String): NavHostController {
        val nav = NavHostController(RuntimeEnvironment.getApplication())
        nav.navigatorProvider.addNavigator(ComposeNavigator())
        nav.graph = nav.createGraph(startDestination = start) {
            for (r in listOf(Routes.HOME, Routes.TASKS, Routes.DID, Routes.SETTINGS, Routes.TRUSTED, Routes.SETUP, Routes.VOICE)) composable(r) { }
        }
        return nav
    }

    private fun NavHostController.stack() = currentBackStack.value.map { it.destination }.filter { it !is NavGraph }.map { it.route }
    private fun NavHostController.route() = currentDestination?.route

    @Test fun firstRunSetupFinishedLeavesOnlyHome() {
        val n = nav(Routes.SETUP)
        n.goTo(Routes.HOME, from = n.route())
        assertEquals(listOf(Routes.HOME), n.stack())
    }

    @Test fun setupRunAgainFromSettingsGoesBackToTheHomeUnderIt() {
        val n = nav(Routes.HOME)
        n.goTo(Routes.SETTINGS, from = n.route())
        n.goTo(Routes.SETUP, from = n.route())
        assertEquals(listOf(Routes.HOME, Routes.SETTINGS, Routes.SETUP), n.stack())
        n.goTo(Routes.HOME, from = n.route())
        assertEquals("Back from Home must not go to Settings", listOf(Routes.HOME), n.stack())
    }

    @Test fun leavingSetupRunAgainForAnotherTabKeepsHomeAtTheBottom() {
        val n = nav(Routes.HOME)
        n.goTo(Routes.SETTINGS, from = n.route())
        n.goTo(Routes.SETUP, from = n.route())
        n.goTo(Routes.TASKS, from = n.route())
        assertEquals(listOf(Routes.HOME, Routes.TASKS), n.stack())
    }
}
