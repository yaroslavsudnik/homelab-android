package com.homelab.feature.dashboard.domain

/**
 * Readiness of a single service card. UI mapping (labels, chips) lives in the presentation
 * layer, so this enum stays free of Android dependencies.
 */
enum class ServiceReadiness {
    UNKNOWN,
    READY,
    DEGRADED,
    ERROR,
}
