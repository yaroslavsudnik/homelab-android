package com.homelab.feature.dashboard.domain

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ServiceKind

/**
 * Read-only health of one service. Contains no secrets by construction: only timing, version
 * and the AdGuardHome protection flag can reach the presentation layer.
 */
data class ServiceHealth(
    val kind: ServiceKind,
    val readiness: ServiceReadiness = ServiceReadiness.UNKNOWN,
    val latencyMs: Long? = null,
    val failure: ConnectionFailure? = null,
    val version: String? = null,
    val protectionEnabled: Boolean? = null,
    val keyVerifiedAtEpochMs: Long? = null,
)
