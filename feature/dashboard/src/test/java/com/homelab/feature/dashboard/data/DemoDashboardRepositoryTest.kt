package com.homelab.feature.dashboard.data

import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.domain.ServiceReadiness
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class DemoDashboardRepositoryTest {

    private val settings = mockk<SettingsRepository>().apply {
        every { demoMode } returns flowOf(true)
    }

    private val repository = DemoDashboardRepository(settings)

    @Test
    fun `reports both services as configured`() = runTest {
        assertEquals(ServiceKind.entries.toSet(), repository.configuredServices.first())
    }

    @Test
    fun `answers a fake success after the artificial delay`() = runTest {
        val snapshot = repository.loadSnapshot()

        assertEquals(ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS, testScheduler.currentTime)
        assertEquals(listOf(ServiceKind.LITELLM, ServiceKind.ADGUARD_HOME), snapshot.services.map { it.kind })
        snapshot.services.forEach { health ->
            assertEquals(ServiceReadiness.READY, health.readiness)
            assertEquals(ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS, health.latencyMs)
            assertEquals(DemoDashboardRepository.DEMO_VERSION, health.version)
            assertEquals(true, health.protectionEnabled)
        }
        assertFalse(snapshot.fromCache)
        assertFalse(snapshot.isOffline)
    }

    @Test
    fun `exposes the demo flag from settings`() = runTest {
        assertEquals(true, repository.demoMode.first())
    }
}
