package com.homelab.feature.dashboard.domain

/**
 * Result of a single polling round. [services] keeps a fixed order (`LITELLM`, `ADGUARD_HOME`)
 * and never exceeds `DashboardLimits.MAX_SERVICE_CARDS`.
 */
data class DashboardSnapshot(
    val capturedAtEpochMs: Long,
    val services: List<ServiceHealth> = emptyList(),
    val isOffline: Boolean = false,
    val fromCache: Boolean = false,
)
