package com.homelab.core.navigation

import kotlinx.serialization.Serializable

/** Start destination of the app: connection setup and demo mode. */
@Serializable
data object ConnectionRoute

/** Reserved for `:feature:dashboard`. */
@Serializable
data object DashboardRoute

/** Reserved for `:feature:chat`. */
@Serializable
data object ChatRoute
