package com.homelab.feature.dashboard.data

import app.cash.turbine.test
import com.homelab.core.common.demo.DemoModeGate
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.domain.DashboardRepository
import com.homelab.feature.dashboard.domain.DashboardSnapshot
import com.homelab.feature.dashboard.domain.ServiceHealth
import com.homelab.feature.dashboard.domain.ServiceReadiness
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DashboardRepositoryRouterTest {

    private val gate = FakeGate(isDemo = true)
    private val real = FakeRepository(latencyMs = REAL_LATENCY_MS, configured = setOf(ServiceKind.LITELLM))
    private val demo = FakeRepository(latencyMs = DEMO_LATENCY_MS, configured = ServiceKind.entries.toSet())
    private val router = DashboardRepositoryRouter(gate = gate, real = real, demo = demo)

    @Test
    fun `exposes the gate state as demo mode`() = runTest {
        router.demoMode.test {
            assertTrue(awaitItem())
            gate.isDemo.value = false
            assertFalse(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `switches the configured services source in runtime`() = runTest {
        router.configuredServices.test {
            assertEquals(demo.configured, awaitItem())
            gate.isDemo.value = false
            assertEquals(real.configured, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `routes snapshots to the demo repository while demo is on`() = runTest {
        val snapshot = router.loadSnapshot()

        assertEquals(DEMO_LATENCY_MS, snapshot.services.single().latencyMs)
        assertEquals(1, demo.calls)
        assertEquals(0, real.calls)
    }

    @Test
    fun `routes snapshots to the real repository after the flip`() = runTest {
        gate.isDemo.value = false

        val snapshot = router.loadSnapshot()

        assertEquals(REAL_LATENCY_MS, snapshot.services.single().latencyMs)
        assertEquals(1, real.calls)
        assertEquals(0, demo.calls)
    }

    private class FakeGate(isDemo: Boolean) : DemoModeGate {
        override val isDemo = MutableStateFlow(isDemo)
    }

    private class FakeRepository(
        private val latencyMs: Long,
        val configured: Set<ServiceKind>,
    ) : DashboardRepository {
        var calls = 0

        override val demoMode: Flow<Boolean> = flowOf(latencyMs == DEMO_LATENCY_MS)

        override val configuredServices: Flow<Set<ServiceKind>> = flowOf(configured)

        override suspend fun loadSnapshot(): DashboardSnapshot {
            calls++
            return DashboardSnapshot(
                capturedAtEpochMs = 1_700_000_000_000L,
                services = listOf(
                    ServiceHealth(
                        kind = ServiceKind.LITELLM,
                        readiness = ServiceReadiness.READY,
                        latencyMs = latencyMs,
                    ),
                ),
            )
        }
    }

    private companion object {
        const val REAL_LATENCY_MS = 12L
        const val DEMO_LATENCY_MS = 800L
    }
}
