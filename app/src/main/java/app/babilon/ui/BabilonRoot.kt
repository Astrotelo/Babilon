package app.babilon.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Hoy", Icons.Filled.Home),
    VIDEOS("videos", "Videos", Icons.Filled.VideoLibrary),
    REVIEW("review", "Repaso", Icons.Filled.Style),
    SETTINGS("settings", "Ajustes", Icons.Filled.Settings),
}

@Composable
fun BabilonRoot(sharedLink: String?, onSharedLinkHandled: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showNavigation = route?.startsWith("player") != true

    LaunchedEffect(sharedLink) {
        if (sharedLink != null) nav.goToTab(Tab.VIDEOS)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        Scaffold(
            bottomBar = {
                if (showNavigation && !wide) {
                    NavigationBar {
                        Tab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = route == tab.route,
                                onClick = { nav.goToTab(tab) },
                                icon = { Icon(tab.icon, null) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (showNavigation && wide) {
                    NavigationRail {
                        Tab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = route == tab.route,
                                onClick = { nav.goToTab(tab) },
                                icon = { Icon(tab.icon, null) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                ),
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    NavHost(nav, startDestination = Tab.HOME.route) {
                        composable(Tab.HOME.route) {
                            HomeScreen(
                                onReview = { nav.goToTab(Tab.REVIEW) },
                                onOpenVideo = { nav.navigate("player/$it") },
                                onOpenVideos = { nav.goToTab(Tab.VIDEOS) },
                            )
                        }
                        composable(Tab.VIDEOS.route) {
                            VideosScreen(sharedLink, onSharedLinkHandled, onOpenVideo = { nav.navigate("player/$it") })
                        }
                        composable(Tab.REVIEW.route) { ReviewScreen(onOpenVideos = { nav.goToTab(Tab.VIDEOS) }) }
                        composable(Tab.SETTINGS.route) { SettingsScreen() }
                        composable("player/{id}") { backStack ->
                            PlayerScreen(backStack.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}

private fun NavHostController.goToTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
