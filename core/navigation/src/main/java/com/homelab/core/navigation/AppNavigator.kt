package com.homelab.core.navigation

import androidx.navigation.NavController
import com.homelab.core.model.ServiceKind

/**
 * Navigation abstraction so ViewModels never depend on Compose Navigation.
 * The only implementation lives in `:app`.
 */
interface AppNavigator {
    fun toDashboard()

    fun toChat()

    /**
     * Opens the connection screen. [kind] is a reserved focus point of a single service:
     * [ConnectionRoute] is a `data object`, so the argument is not carried to the destination yet.
     */
    fun toConnection(kind: ServiceKind? = null)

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

    override fun toConnection(kind: ServiceKind?) {
        navController.navigate(ConnectionRoute) {
            launchSingleTop = true
        }
    }

    override fun back() {
        navController.popBackStack()
    }
}
