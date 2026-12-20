package app.bharosa.ui2.app

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.bharosa.core.ui.Phase
import app.bharosa.ui2.Frame
import app.bharosa.ui2.kit.LocalIcons
import app.bharosa.ui2.kit.Tab
import app.bharosa.ui2.screens.DidTab
import app.bharosa.ui2.screens.HomeTab
import app.bharosa.ui2.screens.SettingsTab
import app.bharosa.ui2.screens.SetupScreen
import app.bharosa.ui2.screens.TasksTab
import app.bharosa.ui2.screens.TrustedScreen
import app.bharosa.ui2.screens.VoiceScreen
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.theme.BharosaTheme

/** Routes of the new UI (navigation-compose). */
object Routes {
    const val HOME = "home"
    const val TASKS = "tasks"
    const val DID = "did"
    const val SETTINGS = "settings"
    const val TRUSTED = "trusted"
    const val SETUP = "setup"
    /** Settings > Voice. */
    const val VOICE = "voice"

    fun of(t: Tab) = when (t) { Tab.HOME -> HOME; Tab.TASKS -> TASKS; Tab.DID -> DID; Tab.SETTINGS -> SETTINGS }
    fun tab(route: String?) = when (route) { HOME -> Tab.HOME; TASKS -> Tab.TASKS; DID -> Tab.DID; SETTINGS, TRUSTED, VOICE -> Tab.SETTINGS; else -> null }
}

/** Goes to a tab the way bottom bars do: one copy of each tab, Home at the bottom of the back stack. */
private fun NavHostController.toTab(route: String) = navigate(route) {
    popUpTo(Routes.HOME) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Shows the screen the session asked for ([want]); [from] is the route shown now. */
internal fun NavHostController.goTo(want: String, from: String?) = when {
    want == Routes.SETUP || want == Routes.TRUSTED || want == Routes.VOICE -> navigate(want) { launchSingleTop = true }
    from == Routes.SETUP -> leaveSetup(want)
    else -> toTab(want)
}

/**
 * Leaving setup: setup leaves the back stack, so Back does not return to it. Setup run again from
 * Settings has Home under it already: go back to that Home (review O15: a second Home was pushed on
 * Settings, so Back from Home went to Settings). On the first run setup is the start: it is replaced.
 */
private fun NavHostController.leaveSetup(want: String) {
    val homeBelow = try { getBackStackEntry(Routes.HOME); true } catch (_: IllegalArgumentException) { false }
    if (!homeBelow) { navigate(want) { popUpTo(Routes.SETUP) { inclusive = true }; launchSingleTop = true }; return }
    popBackStack(Routes.HOME, inclusive = false)
    if (want != Routes.HOME) toTab(want)
}

@Composable
fun AppRoot(s: UiStore, a: UiActions) {
    val nav = rememberNavController()
    // Fixed once: the graph's start must not change while it is shown.
    val start = remember { if (s.setupDone) Routes.HOME else Routes.SETUP }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    // The session asks for a screen (setup again, All tasks when nothing was understood).
    LaunchedEffect(s.route) {
        val want = s.route ?: return@LaunchedEffect
        s.route = null
        nav.goTo(want, from = route)
    }
    // A request on screen is the home tab's; a new one shows there.
    LaunchedEffect(s.phase) { if (s.phase != Phase.IDLE && route != Routes.HOME && route != Routes.SETUP && route != null) nav.toTab(Routes.HOME) }
    CompositionLocalProvider(LocalIcons provides LucideIcons) {
        BharosaTheme(PaperFonts) {
            Frame(s, a, Routes.tab(route), { nav.toTab(Routes.of(it)) }, showBar = route != Routes.SETUP) {
                NavHost(nav, startDestination = start) {
                    composable(Routes.HOME) { HomeTab(s, a) }
                    composable(Routes.TASKS) { TasksTab(s, a) }
                    composable(Routes.DID) { DidTab(s, a) }
                    composable(Routes.SETTINGS) { SettingsTab(s, a) { nav.navigate(Routes.TRUSTED) } }
                    composable(Routes.TRUSTED) { TrustedScreen(s, a) { nav.popBackStack() } }
                    composable(Routes.VOICE) { VoiceScreen(s, a) { nav.popBackStack() } }
                    composable(Routes.SETUP) { SetupScreen(s, a) }
                }
                // After the NavHost (review, 20 Dec): Back goes to the handler composed last, so placed before
                // the NavHost it lost to the NavHost's own Back on any tab but Home and the sheet stayed open.
                BackHandler(enabled = s.result != null) { a.closeResult() }
            }
        }
    }
}
