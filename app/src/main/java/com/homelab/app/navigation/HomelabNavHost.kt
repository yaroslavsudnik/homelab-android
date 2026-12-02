package com.homelab.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.homelab.app.R
import com.homelab.core.designsystem.component.ComingSoonScreen
import com.homelab.core.navigation.ChatRoute
import com.homelab.core.navigation.ComposeAppNavigator
import com.homelab.core.navigation.ConnectionRoute
import com.homelab.core.navigation.DashboardRoute
import com.homelab.feature.connection.ui.ConnectionRoute as ConnectionScreenRoute
import com.homelab.feature.dashboard.ui.DashboardRoute as DashboardScreenRoute

/**
 * The only place where concrete feature screens are known: `:core:navigation` keeps routes
 * only, so features never depend on each other. The shell owns the three-tab bottom bar.
 */
@Composable
fun HomelabNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val navigator = remember(navController) { ComposeAppNavigator(navController) }
    val backStackEntry by navController.currentBackStackEntryAsState()

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AppBottomBar(
                selected = backStackEntry.toAppTab(),
                onSelect = navController::switchTab,
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ConnectionRoute,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<ConnectionRoute> {
                ConnectionScreenRoute(navigator = navigator)
            }
            composable<DashboardRoute> {
                DashboardScreenRoute(navigator = navigator)
            }
            composable<ChatRoute> {
                ComingSoonScreen(title = stringResource(R.string.chat_title))
            }
        }
    }
}

/** Selected tab of the shell, derived from the current destination. */
private fun NavBackStackEntry?.toAppTab(): AppTab {
    val destination = this?.destination ?: return AppTab.CONNECTION
    return when {
        destination.hasRoute(ConnectionRoute::class) -> AppTab.CONNECTION
        destination.hasRoute(ChatRoute::class) -> AppTab.CHAT
        else -> AppTab.DASHBOARD
    }
}

/** Switches the tab while keeping a single copy of each tab in the back stack. */
private fun NavHostController.switchTab(tab: AppTab) {
    val route: Any = when (tab) {
        AppTab.DASHBOARD -> DashboardRoute
        AppTab.CHAT -> ChatRoute
        AppTab.CONNECTION -> ConnectionRoute
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
