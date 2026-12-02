package com.homelab.feature.dashboard.domain

import com.homelab.core.model.ServiceKind
import kotlinx.coroutines.flow.Flow

/**
 * Vertical slice of the dashboard. The screen depends on this contract only, so the Demo/Real
 * switch and the readiness transport stay implementation details of the data layer.
 */
interface DashboardRepository {
    val demoMode: Flow<Boolean>

    /** Services whose `baseUrl` is not blank **and** that have a stored secret. */
    val configuredServices: Flow<Set<ServiceKind>>

    /** A fresh cache hit (< `DASHBOARD_CACHE_TTL_MS`) or a parallel probe; never throws. */
    suspend fun loadSnapshot(): DashboardSnapshot
}
