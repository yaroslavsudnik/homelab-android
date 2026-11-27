package com.homelab.core.network

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.api.adguard.AdGuardApi
import com.homelab.core.network.api.litellm.LiteLlmApi
import com.homelab.core.network.probe.AdGuardProbe
import com.homelab.core.network.probe.LiteLlmProbe
import com.homelab.core.network.testing.FAST_TIMEOUTS
import com.homelab.core.network.testing.testRetrofit
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.Credentials
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertInstanceOf

/** End-to-end checks of probes, retry accounting and the status cache against a real socket. */
class ProbeMappingMockWebServerTest {

    private val server = MockWebServer()

    @BeforeEach
    fun setUp() {
        server.start()
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `maps success of both services`() = runTest {
        server.enqueue(jsonResponse("""{"data":[{"id":"gpt-4o"}]}"""))
        server.enqueue(jsonResponse("""{"version":"v0.107.52"}"""))

        val liteLlm = assertInstanceOf<ConnectionTestResult.Success>(
            liteLlmProbe().probe(liteLlmConfig(), ServiceCredentials.Bearer(TOKEN)),
        )
        val adGuard = assertInstanceOf<ConnectionTestResult.Success>(
            adGuardProbe().probe(adGuardConfig(), ServiceCredentials.Basic(USERNAME, PASSWORD)),
        )

        assertEquals("models=1", liteLlm.detail)
        assertEquals("v0.107.52", adGuard.detail)

        val first = server.takeRequest()
        assertEquals("/v1/models", first.path)
        assertEquals("Bearer $TOKEN", first.getHeader("Authorization"))

        val second = server.takeRequest()
        assertEquals("/control/status", second.path)
        assertEquals(Credentials.basic(USERNAME, PASSWORD), second.getHeader("Authorization"))
    }

    @Test
    fun `maps client error codes and never retries them`() = runTest {
        val cases = listOf(
            401 to ConnectionFailure.Unauthorized,
            403 to ConnectionFailure.Forbidden,
            404 to ConnectionFailure.NotFound,
            429 to ConnectionFailure.RateLimited,
        )

        cases.forEachIndexed { index, (code, failure) ->
            server.enqueue(MockResponse().setResponseCode(code))

            val result = liteLlmProbe().probe(liteLlmConfig(), ServiceCredentials.Bearer(TOKEN))

            assertEquals(ConnectionTestResult.Failure(failure), result)
            assertEquals(index + 1, server.requestCount, "code $code must be requested once")
        }
    }

    @Test
    fun `maps adguard client error codes without retrying`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(
            ConnectionTestResult.Failure(ConnectionFailure.Unauthorized),
            adGuardProbe().probe(adGuardConfig(), ServiceCredentials.Basic(USERNAME, PASSWORD)),
        )
        assertEquals(1, server.requestCount)

        server.enqueue(MockResponse().setResponseCode(403))
        assertEquals(
            ConnectionTestResult.Failure(ConnectionFailure.Forbidden),
            adGuardProbe().probe(adGuardConfig(), ServiceCredentials.Basic(USERNAME, PASSWORD)),
        )
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `retries server errors three times`() = runTest {
        repeat(3) { server.enqueue(MockResponse().setResponseCode(503)) }

        val result = liteLlmProbe().probe(liteLlmConfig(), ServiceCredentials.Bearer(TOKEN))

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.ServerError(503)), result)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `retries io failures three times`() = runTest {
        server.close()

        val result = liteLlmProbe().probe(liteLlmConfig(), ServiceCredentials.Bearer(TOKEN))

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.Network), result)
    }

    @Test
    fun `maps a silent server to timeout`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

        val probe = LiteLlmProbe(
            testRetrofit(timeouts = FAST_TIMEOUTS.copy(readMs = 300)).create(LiteLlmApi::class.java),
            RetryPolicy(maxAttempts = 1),
        )

        val result = probe.probe(liteLlmConfig(), ServiceCredentials.Bearer(TOKEN))

        assertEquals(ConnectionTestResult.Failure(ConnectionFailure.Timeout), result)
    }

    @Test
    fun `keeps a success for the whole cache ttl`() {
        val clock = MutableClock(1_000_000)
        val cache = ConnectionStatusCache(clock)
        val success = ConnectionTestResult.Success(latencyMs = 15)

        assertEquals(300_000L, ConnectionStatusCache.TTL_MS)
        cache.put(ServiceKind.ADGUARD_HOME, success)

        clock.now += 299_999
        assertEquals(success, cache.get(ServiceKind.ADGUARD_HOME))

        clock.now += 1
        assertEquals(null, cache.get(ServiceKind.ADGUARD_HOME))
    }

    @Test
    fun `never prints credentials to the http log`() {
        server.enqueue(jsonResponse("""{"data":[]}"""))
        server.enqueue(jsonResponse("""{"version":"v0.107.52"}"""))

        val retrofit = testRetrofit(debugLogging = true)
        val liteLlm = LiteLlmProbe(retrofit.create(LiteLlmApi::class.java), RetryPolicy(baseDelayMs = 1))
        val adGuard = AdGuardProbe(retrofit.create(AdGuardApi::class.java), RetryPolicy(baseDelayMs = 1))

        val log = captureHttpLog {
            liteLlm.probe(liteLlmConfig(), ServiceCredentials.Bearer(TOKEN))
            adGuard.probe(adGuardConfig(), ServiceCredentials.Basic(USERNAME, PASSWORD))
        }

        assertTrue(log.contains("--> GET"), "http logging must be enabled in this test")
        assertTrue(!log.contains(TOKEN), "bearer token leaked into the log")
        assertTrue(!log.contains(PASSWORD), "password leaked into the log")
        assertTrue(
            !log.contains(Credentials.basic(USERNAME, PASSWORD)),
            "basic credentials leaked into the log",
        )
    }

    private fun liteLlmProbe() = LiteLlmProbe(
        testRetrofit().create(LiteLlmApi::class.java),
        RetryPolicy(baseDelayMs = 1),
    )

    private fun adGuardProbe() = AdGuardProbe(
        testRetrofit().create(AdGuardApi::class.java),
        RetryPolicy(baseDelayMs = 1),
    )

    private fun liteLlmConfig() = ServiceConfig(
        kind = ServiceKind.LITELLM,
        baseUrl = server.url("/").toString(),
    )

    private fun adGuardConfig() = ServiceConfig(
        kind = ServiceKind.ADGUARD_HOME,
        baseUrl = server.url("/").toString(),
        username = USERNAME,
    )

    private fun jsonResponse(body: String): MockResponse = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private fun captureHttpLog(block: suspend () -> Unit): String {
        val logger = Logger.getLogger(OKHTTP_LOGGER_NAME)
        val collected = StringBuilder()
        val handler = object : Handler() {
            override fun publish(record: LogRecord) {
                collected.append(record.message).append('\n')
            }

            override fun flush() = Unit

            override fun close() = Unit
        }
        val previousLevel = logger.level
        logger.addHandler(handler)
        logger.level = Level.INFO
        try {
            runBlocking { block() }
        } finally {
            logger.removeHandler(handler)
            logger.level = previousLevel
        }
        return collected.toString()
    }

    private class MutableClock(var now: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(now)

        override fun millis(): Long = now
    }

    private companion object {
        const val TOKEN = "sk-super-secret-token"
        const val USERNAME = "admin"
        const val PASSWORD = "p4ssw0rd-value"
        const val OKHTTP_LOGGER_NAME = "okhttp3.OkHttpClient"
    }
}
