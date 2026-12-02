package com.homelab.core.network.readiness

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceKind
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DashboardStatusCacheTest {

    private val clock = MutableClock(START_MS)

    private val cache = DashboardStatusCache(clock)

    @Test
    fun `keeps a ready snapshot for the ttl window`() {
        val ready = ReadinessResult.Ready(latencyMs = 12)

        cache.put(ServiceKind.LITELLM, ready)
        clock.now += DashboardLimits.CACHE_TTL_MS - 1

        assertEquals(CachedReadiness(ready, START_MS), cache.get(ServiceKind.LITELLM))
    }

    @Test
    fun `drops a snapshot after the ttl window`() {
        cache.put(ServiceKind.LITELLM, ReadinessResult.Ready(latencyMs = 12))
        clock.now += DashboardLimits.CACHE_TTL_MS

        assertNull(cache.get(ServiceKind.LITELLM))
    }

    @Test
    fun `caches a degraded snapshot`() {
        val degraded = ReadinessResult.Degraded(latencyMs = 40, code = 503)

        cache.put(ServiceKind.ADGUARD_HOME, degraded)

        assertEquals(CachedReadiness(degraded, START_MS), cache.get(ServiceKind.ADGUARD_HOME))
    }

    @Test
    fun `never caches a failed snapshot`() {
        cache.put(ServiceKind.LITELLM, ReadinessResult.Failed(ConnectionFailure.Network))

        assertNull(cache.get(ServiceKind.LITELLM))
        assertNull(cache.latestCapturedAtEpochMs())
    }

    @Test
    fun `keeps services apart and reports the latest capture moment`() {
        cache.put(ServiceKind.LITELLM, ReadinessResult.Ready(latencyMs = 5))
        clock.now += 1_000
        cache.put(ServiceKind.ADGUARD_HOME, ReadinessResult.Ready(latencyMs = 7))

        assertEquals(START_MS, cache.get(ServiceKind.LITELLM)?.capturedAtEpochMs)
        assertEquals(START_MS + 1_000, cache.get(ServiceKind.ADGUARD_HOME)?.capturedAtEpochMs)
        assertEquals(START_MS + 1_000, cache.latestCapturedAtEpochMs())
    }

    @Test
    fun `invalidates a single service and clears everything`() {
        cache.put(ServiceKind.LITELLM, ReadinessResult.Ready(latencyMs = 5))
        cache.put(ServiceKind.ADGUARD_HOME, ReadinessResult.Ready(latencyMs = 7))

        cache.invalidate(ServiceKind.LITELLM)
        assertNull(cache.get(ServiceKind.LITELLM))
        assertEquals(START_MS, cache.get(ServiceKind.ADGUARD_HOME)?.capturedAtEpochMs)

        cache.clear()
        assertNull(cache.get(ServiceKind.ADGUARD_HOME))
        assertNull(cache.latestCapturedAtEpochMs())
    }

    private class MutableClock(var now: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(now)

        override fun millis(): Long = now
    }

    private companion object {
        const val START_MS = 1_000_000L
    }
}
