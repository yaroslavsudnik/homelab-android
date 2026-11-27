package com.homelab.core.network

import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory cache of successful checks, so returning to the screen within
 * [TTL_MS] shows `Connected` without another request.
 */
@Singleton
class ConnectionStatusCache @Inject constructor(
    private val clock: Clock,
) {

    private val entries = ConcurrentHashMap<ServiceKind, Entry>()

    fun get(kind: ServiceKind): ConnectionTestResult.Success? {
        val entry = entries[kind] ?: return null
        if (clock.millis() - entry.storedAtEpochMs >= TTL_MS) {
            entries.remove(kind)
            return null
        }
        return entry.result
    }

    fun put(kind: ServiceKind, result: ConnectionTestResult.Success) {
        entries[kind] = Entry(result = result, storedAtEpochMs = clock.millis())
    }

    fun invalidate(kind: ServiceKind) {
        entries.remove(kind)
    }

    fun clear() {
        entries.clear()
    }

    private data class Entry(
        val result: ConnectionTestResult.Success,
        val storedAtEpochMs: Long,
    )

    companion object {
        val TTL_MS = ConnectionLimits.CONNECTION_CHECK_CACHE_TTL_MS
    }
}
