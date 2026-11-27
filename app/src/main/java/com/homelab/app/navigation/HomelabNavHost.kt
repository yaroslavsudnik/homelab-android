package com.homelab.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.homelab.app.R
import com.homelab.core.designsystem.component.ComingSoonScreen
import com.homelab.core.navigation.ChatRoute
import com.homelab.core.navigation.ConnectionRoute
import com.homelab.core.navigation.DashboardRoute
import com.homelab.feature.connection.ui.ConnectionScreen

/**
 * The only place where concrete feature screens are known: `:core:navigation` keeps routes
 * only, so features never depend on each other.
 */
@Composable
fun HomelabNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = ConnectionRoute,
        modifier = modifier,
    ) {
        composable<ConnectionRoute> {
            ConnectionScreen()
        }
        composable<DashboardRoute> {
            ComingSoonScreen(title = stringResource(R.string.dashboard_title))
        }
        composable<ChatRoute> {
            ComingSoonScreen(title = stringResource(R.string.chat_title))
        }
    }
}
