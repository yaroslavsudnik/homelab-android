package com.homelab.core.network.probe

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.api.adguard.AdGuardApi
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.testing.testRetrofit
import kotlinx.coroutines.test.runTest
import okhttp3.Credentials
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertInstanceOf

class AdGuardProbeTest {

    private val server = MockWebServer()

    private lateinit var probe: AdGuardProbe

    @BeforeEach
    fun setUp() {
        server.start()
        probe = AdGuardProbe(testRetrofit().create(AdGuardApi::class.java), RetryPolicy(baseDelayMs = 1))
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `requests control status with basic auth and reports success`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"version":"v0.107.52","dns_addresses":["94.140.14.14"]}"""),
        )

        val result = probe.probe(config(), ServiceCredentials.Basic(USERNAME, PASSWORD))

        val success = assertInstanceOf<ConnectionTestResult.Success>(result)
        assertEquals("v0.107.52", success.detail)

        val request = server.takeRequest()
        assertEquals("/control/status", request.path)
        assertEquals(Credentials.basic(USERNAME, PASSWORD), request.getHeader("Authorization"))
    }

    @Test
    fun `fails without credentials and performs no request`() = runTest {
        val result = probe.probe(config(), credentials = null)

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.MissingCredentials), result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `rejects bearer credentials without performing a request`() = runTest {
        val result = probe.probe(config(), ServiceCredentials.Bearer("token"))

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.MissingCredentials), result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `reports failure for an unsuccessful response`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403))

        val result = probe.probe(config(), ServiceCredentials.Basic(USERNAME, PASSWORD))

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.Forbidden), result)
    }

    private fun config() = ServiceConfig(
        kind = ServiceKind.ADGUARD_HOME,
        baseUrl = server.url("/").toString(),
        username = USERNAME,
    )

    private companion object {
        const val USERNAME = "admin"
        const val PASSWORD = "s3cret"
    }
}
