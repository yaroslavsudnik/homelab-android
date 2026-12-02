package com.homelab.core.network.readiness

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.adguard.AdGuardApi
import com.homelab.core.network.testing.testRetrofit
import kotlinx.coroutines.test.runTest
import okhttp3.Credentials
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertInstanceOf

class AdGuardStatusProbeTest {

    private val server = MockWebServer()

    private lateinit var probe: AdGuardStatusProbe

    @BeforeEach
    fun setUp() {
        server.start()
        probe = AdGuardStatusProbe(
            api = testRetrofit().create(AdGuardApi::class.java),
            retryPolicy = RetryPolicy(maxAttempts = DashboardLimits.MAX_RETRIES, baseDelayMs = 1),
        )
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `reports ready with version and protection flag`() = runTest {
        server.enqueue(
            jsonResponse("""{"version":"v0.107.52","protection_enabled":true}"""),
        )

        val result = probe.probe(server.url("/").toString(), basic())

        val ready = assertInstanceOf<ReadinessResult.Ready>(result)
        assertEquals("v0.107.52", ready.version)
        assertEquals(true, ready.protectionEnabled)

        val request = server.takeRequest()
        assertEquals("/control/status", request.path)
        assertEquals(Credentials.basic(USERNAME, PASSWORD), request.getHeader("Authorization"))
    }

    @Test
    fun `defaults protection flag to false when the field is absent`() = runTest {
        server.enqueue(jsonResponse("""{"version":"v0.107.52"}"""))

        val result = probe.probe(server.url("/").toString(), basic())

        val ready = assertInstanceOf<ReadinessResult.Ready>(result)
        assertFalse(ready.protectionEnabled ?: false)
        assertTrue(ready.protectionEnabled != null)
    }

    @Test
    fun `reports failed unauthorized without retries`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        val result = probe.probe(server.url("/").toString(), basic())

        assertEquals(ReadinessResult.Failed(ConnectionFailure.Unauthorized), result)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `reports degraded on server error and makes a single attempt`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        val result = probe.probe(server.url("/").toString(), basic())

        val degraded = assertInstanceOf<ReadinessResult.Degraded>(result)
        assertEquals(500, degraded.code)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `reports failed network when the host is unreachable`() = runTest {
        val deadServer = MockWebServer()
        deadServer.start()
        val baseUrl = deadServer.url("/").toString()
        deadServer.close()

        val result = probe.probe(baseUrl, basic())

        assertEquals(ReadinessResult.Failed(ConnectionFailure.Network), result)
    }

    private fun basic() = ServiceCredentials.Basic(USERNAME, PASSWORD)

    private fun jsonResponse(body: String) = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private companion object {
        const val USERNAME = "admin"
        const val PASSWORD = "s3cret"
    }
}
