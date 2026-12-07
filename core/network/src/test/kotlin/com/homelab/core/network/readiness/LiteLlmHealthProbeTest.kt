package com.homelab.core.network.readiness

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.DashboardLimits
import com.homelab.core.network.NetworkTimeoutConfig
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.litellm.LiteLlmApi
import com.homelab.core.network.testing.testRetrofit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertInstanceOf

class LiteLlmHealthProbeTest {

    private val server = MockWebServer()

    private lateinit var probe: LiteLlmHealthProbe

    @BeforeEach
    fun setUp() {
        server.start()
        probe = LiteLlmHealthProbe(
            api = testRetrofit().create(LiteLlmApi::class.java),
            retryPolicy = readinessRetryPolicy(),
        )
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `reports ready on readiness response without authorization header`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"status":"healthy"}"""))

        val result = probe.probe(server.url("/").toString())

        assertInstanceOf<ReadinessResult.Ready>(result)
        val request = server.takeRequest()
        assertEquals(READINESS_PATH, request.path)
        assertNull(request.getHeader("Authorization"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `reports degraded on server error and makes a single attempt`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))

        val result = probe.probe(server.url("/").toString())

        val degraded = assertInstanceOf<ReadinessResult.Degraded>(result)
        assertEquals(503, degraded.code)
        assertEquals(1, server.requestCount)
        assertEquals(READINESS_PATH, server.takeRequest().path)
    }

    @Test
    fun `reports unauthorized and forbidden without fallback`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(MockResponse().setResponseCode(403))

        assertEquals(
            ReadinessResult.Failed(ConnectionFailure.Unauthorized),
            probe.probe(server.url("/").toString()),
        )
        assertEquals(
            ReadinessResult.Failed(ConnectionFailure.Forbidden),
            probe.probe(server.url("/").toString()),
        )

        assertEquals(2, server.requestCount)
        assertEquals(READINESS_PATH, server.takeRequest().path)
        assertEquals(READINESS_PATH, server.takeRequest().path)
    }

    @Test
    fun `falls back to liveliness when readiness answers not found`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(404).setHeadersDelay(DELAY_MS, TimeUnit.MILLISECONDS),
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeadersDelay(DELAY_MS, TimeUnit.MILLISECONDS)
                .setBody("""{"status":"healthy"}"""),
        )

        val result = probe.probe(server.url("/").toString())

        val ready = assertInstanceOf<ReadinessResult.Ready>(result)
        assertTrue(
            ready.latencyMs >= 2 * DELAY_MS,
            "latency must sum both requests, was ${ready.latencyMs} ms",
        )
        assertEquals(2, server.requestCount)

        val readinessRequest = server.takeRequest()
        assertEquals(READINESS_PATH, readinessRequest.path)
        assertNull(readinessRequest.getHeader("Authorization"))

        val livelinessRequest = server.takeRequest()
        assertEquals(LIVELINESS_PATH, livelinessRequest.path)
        assertNull(livelinessRequest.getHeader("Authorization"))
    }

    @Test
    fun `reports degraded when liveliness answers service unavailable`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(503))

        val result = probe.probe(server.url("/").toString())

        val degraded = assertInstanceOf<ReadinessResult.Degraded>(result)
        assertEquals(503, degraded.code)
        assertEquals(2, server.requestCount)
        assertEquals(READINESS_PATH, server.takeRequest().path)
        assertEquals(LIVELINESS_PATH, server.takeRequest().path)
    }

    @Test
    fun `reports failed not found when liveliness also answers not found`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(404))

        val result = probe.probe(server.url("/").toString())

        assertEquals(ReadinessResult.Failed(ConnectionFailure.NotFound), result)
        assertEquals(2, server.requestCount)
        assertEquals(READINESS_PATH, server.takeRequest().path)
        assertEquals(LIVELINESS_PATH, server.takeRequest().path)
    }

    @Test
    fun `reports failed rate limited`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))

        val result = probe.probe(server.url("/").toString())

        assertEquals(ReadinessResult.Failed(ConnectionFailure.RateLimited), result)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `reports timeout when the service does not answer`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        probe = LiteLlmHealthProbe(
            api = testRetrofit(timeouts = SHORT_TIMEOUTS).create(LiteLlmApi::class.java),
            retryPolicy = readinessRetryPolicy(),
        )

        val result = probe.probe(server.url("/").toString())

        assertEquals(ReadinessResult.Failed(ConnectionFailure.Timeout), result)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `normalizes a trailing slash of the base url`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200))

        probe.probe(server.url("/").toString().trimEnd('/') + "///")

        assertEquals(READINESS_PATH, server.takeRequest().path)
    }

    private fun readinessRetryPolicy() = RetryPolicy(
        maxAttempts = DashboardLimits.MAX_RETRIES,
        baseDelayMs = 1,
    )

    private companion object {
        const val READINESS_PATH = "/health/readiness"
        const val LIVELINESS_PATH = "/health/liveliness"
        const val DELAY_MS = 100L

        val SHORT_TIMEOUTS = NetworkTimeoutConfig(connectMs = 500, readMs = 300, writeMs = 500)
    }
}
