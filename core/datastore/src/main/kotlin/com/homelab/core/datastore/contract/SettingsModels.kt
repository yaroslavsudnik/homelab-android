package com.homelab.core.datastore.contract

import com.homelab.core.model.ServiceKind

/** Persisted configuration of a single service; secrets are referenced by [hasSecret] only. */
data class ServiceSettings(
    val kind: ServiceKind,
    val baseUrl: String = "",
    val username: String = "",
    val hasSecret: Boolean = false,
    val lastVerifiedAtEpochMs: Long? = null,
)

data class ConnectionSettings(
    val demoModeEnabled: Boolean = DEMO_MODE_ENABLED_BY_DEFAULT,
    val services: Map<ServiceKind, ServiceSettings> = emptyMap(),
)
