package com.homelab.core.network.probe

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.api.litellm.LiteLlmApi
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.testing.testRetrofit
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertInstanceOf

class LiteLlmProbeTest {

    private val server = MockWebServer()

    private lateinit var probe: LiteLlmProbe

    @BeforeEach
    fun setUp() {
        server.start()
        probe = LiteLlmProbe(testRetrofit().create(LiteLlmApi::class.java), RetryPolicy(baseDelayMs = 1))
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `requests models with bearer token and reports success`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"data":[{"id":"gpt-4o"},{"id":"claude"}]}"""),
        )

        val result = probe.probe(config(), ServiceCredentials.Bearer(TOKEN))

        val success = assertInstanceOf<ConnectionTestResult.Success>(result)
        assertEquals("models=2", success.detail)
        assertTrue(success.latencyMs >= 0)

        val request = server.takeRequest()
        assertEquals("/v1/models", request.path)
        assertEquals("Bearer $TOKEN", request.getHeader("Authorization"))
    }

    @Test
    fun `fails without credentials and performs no request`() = runTest {
        val result = probe.probe(config(), credentials = null)

        assertEquals(
            ConnectionTestResult.Failure(ConnectionFailure.MissingCredentials),
            result,
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `rejects basic credentials without performing a request`() = runTest {
        val result = probe.probe(config(), ServiceCredentials.Basic("user", "password"))

        assertEquals(
            ConnectionTestResult.Failure(ConnectionFailure.MissingCredentials),
            result,
        )
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `reports failure for an unsuccessful response`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        val result = probe.probe(config(), ServiceCredentials.Bearer(TOKEN))

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.Unauthorized), result)
    }

    @Test
    fun `reports network failure when the server is unreachable`() = runTest {
        server.close()

        val result = probe.probe(config(), ServiceCredentials.Bearer(TOKEN))

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.Network), result)
    }

    private fun config() = ServiceConfig(kind = ServiceKind.LITELLM, baseUrl = server.url("/").toString())

    private companion object {
        const val TOKEN = "sk-test-token"
    }
}
