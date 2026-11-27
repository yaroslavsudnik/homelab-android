package com.homelab.feature.connection.data

import app.cash.turbine.test
import com.homelab.core.common.demo.DemoModeGate
import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import com.homelab.feature.connection.domain.ConnectionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConnectionRepositoryRouterTest {

    private val gate = FakeGate(isDemo = true)
    private val real = FakeRepository(isDemo = false)
    private val demo = FakeRepository(isDemo = true)
    private val router = ConnectionRepositoryRouter(gate = gate, real = real, demo = demo)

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
    fun `switches the settings source in runtime`() = runTest {
        router.observeSettings().test {
            assertEquals(DEMO_SETTINGS, awaitItem())
            gate.isDemo.value = false
            assertEquals(REAL_SETTINGS, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `routes connection checks to the demo repository while demo is on`() = runTest {
        assertEquals(DEMO_SUCCESS, router.testConnection(ServiceKind.LITELLM, "", null))
        assertEquals(1, demo.calls)
        assertEquals(0, real.calls)
    }

    @Test
    fun `routes connection checks to the real repository after the flip`() = runTest {
        gate.isDemo.value = false

        assertEquals(REAL_SUCCESS, router.testConnection(ServiceKind.LITELLM, "", null))
        assertEquals(1, real.calls)
        assertEquals(0, demo.calls)
    }

    @Test
    fun `writes go to the active implementation`() = runTest {
        router.saveService(ServiceKind.LITELLM, "https://litellm.example.com")
        assertEquals(1, demo.savedServices)

        gate.isDemo.value = false
        router.saveService(ServiceKind.ADGUARD_HOME, "https://adguard.example.com")
        assertEquals(1, real.savedServices)
    }

    private class FakeGate(isDemo: Boolean) : DemoModeGate {
        override val isDemo = MutableStateFlow(isDemo)
    }

    private class FakeRepository(private val isDemo: Boolean) : ConnectionRepository {
        var calls = 0
        var savedServices = 0

        override val demoMode: Flow<Boolean> = flowOf(isDemo)

        override fun observeSettings(): Flow<ConnectionSettings> =
            flowOf(if (isDemo) DEMO_SETTINGS else REAL_SETTINGS)

        override suspend fun saveService(kind: ServiceKind, baseUrl: String, username: String) {
            savedServices++
        }

        override suspend fun saveSecret(kind: ServiceKind, secret: String) = Unit

        override suspend fun clearService(kind: ServiceKind) = Unit

        override suspend fun testConnection(
            kind: ServiceKind,
            draftUrl: String,
            draftSecret: String?,
        ): ConnectionTestResult {
            calls++
            return if (isDemo) DEMO_SUCCESS else REAL_SUCCESS
        }

        override suspend fun setDemoMode(enabled: Boolean) = Unit
    }

    private companion object {
        val DEMO_SETTINGS = ConnectionSettings(demoModeEnabled = true)
        val REAL_SETTINGS = ConnectionSettings(demoModeEnabled = false)
        val DEMO_SUCCESS = ConnectionTestResult.Success(latencyMs = 800)
        val REAL_SUCCESS = ConnectionTestResult.Success(latencyMs = 12)
    }
}
