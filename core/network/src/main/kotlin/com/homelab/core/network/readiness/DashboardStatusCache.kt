package com.homelab.core.network.readiness

import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceKind
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory cache of readiness snapshots with a [TTL_MS] window.
 *
 * Only [ReadinessResult.Ready] and [ReadinessResult.Degraded] are stored: caching
 * [ReadinessResult.Failed] would hide a recovered service from both the polling tick and the
 * "Retry" button until the TTL expires.
 */
@Singleton
class DashboardStatusCache @Inject constructor(
    private val clock: Clock,
) {

    private val entries = ConcurrentHashMap<ServiceKind, CachedReadiness>()

    /** Returns the record, or `null` when there is none or it is older than [TTL_MS]. */
    fun get(kind: ServiceKind): CachedReadiness? {
        val entry = entries[kind] ?: return null
        if (clock.millis() - entry.capturedAtEpochMs >= TTL_MS) {
            entries.remove(kind)
            return null
        }
        return entry
    }

    fun put(kind: ServiceKind, result: ReadinessResult) {
        if (result is ReadinessResult.Failed) return
        entries[kind] = CachedReadiness(result = result, capturedAtEpochMs = clock.millis())
    }

    /** Newest capture moment across services, used by the "stale for N minutes" label. */
    fun latestCapturedAtEpochMs(): Long? = entries.values.maxOfOrNull { it.capturedAtEpochMs }

    fun invalidate(kind: ServiceKind) {
        entries.remove(kind)
    }

    fun clear() {
        entries.clear()
    }

    companion object {
        val TTL_MS = DashboardLimits.CACHE_TTL_MS
    }
}
