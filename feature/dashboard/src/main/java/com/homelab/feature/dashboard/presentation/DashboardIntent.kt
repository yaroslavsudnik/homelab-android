package com.homelab.feature.dashboard.presentation

import com.homelab.core.model.ServiceKind

/** Everything the user can do on the dashboard. */
sealed interface DashboardIntent {
    data object Refresh : DashboardIntent

    data object OpenConfigureConnection : DashboardIntent

    data class OpenConnection(val kind: ServiceKind) : DashboardIntent
}
