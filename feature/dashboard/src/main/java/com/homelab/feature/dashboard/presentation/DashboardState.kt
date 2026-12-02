package com.homelab.feature.dashboard.presentation

import androidx.compose.runtime.Immutable
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ServiceKind

/**
 * Single state of the dashboard. The four base states of the screen are:
 * - initial loading: [isInitialLoading] is `true` until the first snapshot arrives;
 * - empty: no service is configured ([ServiceCardUi.configured] is `false` for every card);
 * - content: at least one card is configured and has a readiness result;
 * - error: a card is in [ServiceStatusUi.Error] or [ServiceStatusUi.Degraded].
 */
@Immutable
data class DashboardState(
    val demoMode: Boolean = true,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val cards: List<ServiceCardUi> = emptyList(),
    val capturedAtEpochMs: Long? = null,
)

/** Readiness card of a single service. Order is fixed by [ServiceKind]. */
@Immutable
data class ServiceCardUi(
    val kind: ServiceKind,
    val configured: Boolean = false,
    val status: ServiceStatusUi = ServiceStatusUi.Idle,
    val latencyMs: Long? = null,
    val failure: ConnectionFailure? = null,
    val version: String? = null,
    val protectionEnabled: Boolean? = null,
    val keyVerifiedAtEpochMs: Long? = null,
)

/** Status chip of a single service card. */
@Immutable
sealed interface ServiceStatusUi {
    data object Idle : ServiceStatusUi

    data object Checking : ServiceStatusUi

    data object Connected : ServiceStatusUi

    data object Degraded : ServiceStatusUi

    data object Error : ServiceStatusUi
}
