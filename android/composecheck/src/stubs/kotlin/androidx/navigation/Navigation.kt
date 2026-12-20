@file:Suppress("unused", "UNUSED_PARAMETER")

package androidx.navigation

open class NavDestination { val route: String? get() = TODO() }
class NavBackStackEntry { val destination: NavDestination get() = TODO() }
class PopUpToBuilder { var inclusive: Boolean = false; var saveState: Boolean = false }
class NavOptionsBuilder {
    var launchSingleTop: Boolean = false
    var restoreState: Boolean = false
    fun popUpTo(route: String, popUpToBuilder: PopUpToBuilder.() -> Unit = {}): Unit = TODO()
}
open class NavController {
    fun navigate(route: String, builder: NavOptionsBuilder.() -> Unit): Unit = TODO()
    fun navigate(route: String): Unit = TODO()
    open fun popBackStack(): Boolean = TODO()
    fun popBackStack(route: String, inclusive: Boolean, saveState: Boolean = false): Boolean = TODO()
    fun getBackStackEntry(route: String): NavBackStackEntry = TODO()
}
open class NavHostController : NavController()
class NavGraphBuilder
