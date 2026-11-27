package com.homelab.feature.connection.data

import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import io.mockk.mockk
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertInstanceOf

class DemoConnectionRepositoryTest {

    private val repository = DemoConnectionRepository(settings = mockk<SettingsRepository>(relaxed = true))

    @Test
    fun `succeeds after the artificial delay without network access`() = runTest {
        val result = repository.testConnection(
            kind = ServiceKind.LITELLM,
            draftUrl = "",
            draftSecret = null,
        )

        val success = assertInstanceOf<ConnectionTestResult.Success>(result)
        assertEquals(ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS, success.latencyMs)
        assertEquals(ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS, currentTime)
    }

    @Test
    fun `succeeds for every service`() = runTest {
        ServiceKind.entries.forEach { kind ->
            assertInstanceOf<ConnectionTestResult.Success>(
                repository.testConnection(kind, "", null),
            )
        }
    }
}
