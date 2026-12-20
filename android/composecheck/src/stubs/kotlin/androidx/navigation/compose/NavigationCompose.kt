@file:Suppress("unused", "UNUSED_PARAMETER")

package androidx.navigation.compose

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController

@Composable fun rememberNavController(): NavHostController = TODO()

@Composable
fun NavHost(navController: NavHostController, startDestination: String, modifier: Modifier = Modifier, builder: NavGraphBuilder.() -> Unit): Unit = TODO()

fun NavGraphBuilder.composable(route: String, content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit): Unit = TODO()

@Composable fun NavController.currentBackStackEntryAsState(): State<NavBackStackEntry?> = TODO()
