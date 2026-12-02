package com.homelab.core.network.readiness

import com.homelab.core.model.ConnectionFailure

/**
 * Outcome of a readiness check. Never carries credentials or any other secret: only timing,
 * version and the protection flag of AdGuardHome.
 */
sealed interface ReadinessResult {

    /** `2xx`: the service is alive. [version] and [protectionEnabled] are filled by AdGuardHome only. */
    data class Ready(
        val latencyMs: Long,
        val version: String? = null,
        val protectionEnabled: Boolean? = null,
    ) : ReadinessResult

    /** `5xx`: the process answers, but its backend (models) is unavailable. */
    data class Degraded(val latencyMs: Long, val code: Int) : ReadinessResult

    /** Any typed transport failure or a `4xx` answer. */
    data class Failed(val failure: ConnectionFailure) : ReadinessResult
}

/** Immutable cache record of a readiness result and the moment it was captured. */
data class CachedReadiness(
    val result: ReadinessResult,
    val capturedAtEpochMs: Long,
)
