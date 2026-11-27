package com.homelab.core.navigation

import androidx.navigation.NavController

/**
 * Navigation abstraction so ViewModels never depend on Compose Navigation.
 * The only implementation lives in `:app`.
 */
interface AppNavigator {
    fun toDashboard()

    fun toChat()

    fun back()
}

/** [AppNavigator] on top of [NavController]. */
class ComposeAppNavigator(
    private val navController: NavController,
) : AppNavigator {

    override fun toDashboard() {
        navController.navigate(DashboardRoute) {
            launchSingleTop = true
        }
    }

    override fun toChat() {
        navController.navigate(ChatRoute) {
            launchSingleTop = true
        }
    }

    override fun back() {
        navController.popBackStack()
    }
}
