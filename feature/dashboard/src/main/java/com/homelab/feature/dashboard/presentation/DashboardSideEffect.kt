package com.homelab.feature.dashboard.presentation

import com.homelab.core.model.ServiceKind

/** One-off events of the dashboard. */
sealed interface DashboardSideEffect {
    data class NavigateToConnection(val kind: ServiceKind? = null) : DashboardSideEffect

    data object ShowOfflineMessage : DashboardSideEffect
}
