package com.homelab.core.model

/**
 * Limits of the dashboard: polling, cache and the readiness timeout profile. Declared once so
 * `:core:network` and `:feature:dashboard` cannot drift apart.
 */
object DashboardLimits {
    const val POLL_INTERVAL_MS = 30_000L
    const val REFRESH_ON_RESUME_MAX_AGE_MS = 15_000L
    const val CACHE_TTL_MS = 60_000L
    const val STALE_AFTER_MS = 120_000L
    const val READINESS_CONNECT_TIMEOUT_MS = 3_000L
    const val READINESS_READ_TIMEOUT_MS = 5_000L
    const val READINESS_WRITE_TIMEOUT_MS = 3_000L

    /** Number of attempts (same semantics as [ConnectionLimits.MAX_RETRIES_CONNECTION]). */
    const val MAX_RETRIES = 1
    const val MAX_PARALLEL_PROBES = 2
    const val MAX_SERVICE_CARDS = 4
}
