package com.homelab.core.network

import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.assertInstanceOf
import org.junit.jupiter.api.Test

class RetryPolicyTest {

    private val policy = RetryPolicy(baseDelayMs = 1)

    @Test
    fun `retries retryable results up to three attempts`() = runTest {
        var calls = 0

        val result = policy.execute(shouldRetry = { it != SUCCESS }) {
            calls++
            FAILURE
        }

        assertEquals(FAILURE, result)
        assertEquals(3, calls)
    }

    @Test
    fun `does not retry a non retryable result`() = runTest {
        var calls = 0

        val result = policy.execute(shouldRetry = { false }) {
            calls++
            FAILURE
        }

        assertEquals(FAILURE, result)
        assertEquals(1, calls)
    }

    @Test
    fun `stops retrying once the call succeeds`() = runTest {
        var calls = 0

        val result = policy.execute(shouldRetry = { it != SUCCESS }) {
            calls++
            if (calls == 2) SUCCESS else FAILURE
        }

        assertEquals(SUCCESS, result)
        assertEquals(2, calls)
    }

    @Test
    fun `retries transport failures and rethrows the last one`() = runTest {
        var calls = 0

        val thrown = runCatching {
            policy.execute(shouldRetry = { false }) {
                calls++
                throw SocketTimeoutException("slow")
            }
        }.exceptionOrNull()

        assertEquals("slow", thrown?.message)
        assertEquals(3, calls)
    }

    @Test
    fun `retries io failures`() = runTest {
        var calls = 0

        val thrown = runCatching {
            policy.execute(shouldRetry = { false }) {
                calls++
                throw IOException("broken pipe")
            }
        }.exceptionOrNull()

        assertInstanceOf<IOException>(thrown)
        assertEquals(3, calls)
    }

    @Test
    fun `does not retry unexpected exceptions`() = runTest {
        var calls = 0

        val thrown = runCatching {
            policy.execute(shouldRetry = { false }) {
                calls++
                throw IllegalArgumentException("bug")
            }
        }.exceptionOrNull()

        assertInstanceOf<IllegalArgumentException>(thrown)
        assertEquals(1, calls)
    }

    @Test
    fun `propagates cancellation without retrying`() = runTest {
        var calls = 0

        val thrown = runCatching {
            policy.execute(shouldRetry = { false }) {
                calls++
                throw CancellationException("cancelled")
            }
        }.exceptionOrNull()

        assertInstanceOf<CancellationException>(thrown)
        assertEquals(1, calls)
    }

    @Test
    fun `backoff grows and stays inside the jitter window`() {
        val delays = RetryPolicy(random = kotlin.random.Random(7))

        val first = delays.delayForAttempt(1)
        val second = delays.delayForAttempt(2)

        assertTrue(first in 400..600, "first delay was $first")
        assertTrue(second in 800..1200, "second delay was $second")
    }

    @Test
    fun `treats server codes as retryable and client codes as not`() {
        assertTrue(RetryPolicy.isRetryableHttpCode(500))
        assertTrue(RetryPolicy.isRetryableHttpCode(599))
        assertTrue(!RetryPolicy.isRetryableHttpCode(400))
        assertTrue(!RetryPolicy.isRetryableHttpCode(404))
    }

    @Test
    fun `cache keeps a success for the ttl window`() {
        val clock = MutableClock(1_000_000)
        val cache = ConnectionStatusCache(clock)
        val success = ConnectionTestResult.Success(latencyMs = 12)

        cache.put(ServiceKind.LITELLM, success)
        clock.now += ConnectionStatusCache.TTL_MS - 1

        assertEquals(success, cache.get(ServiceKind.LITELLM))
    }

    @Test
    fun `cache drops a success after the ttl window`() {
        val clock = MutableClock(1_000_000)
        val cache = ConnectionStatusCache(clock)

        cache.put(ServiceKind.LITELLM, ConnectionTestResult.Success(latencyMs = 12))
        clock.now += ConnectionStatusCache.TTL_MS

        assertEquals(null, cache.get(ServiceKind.LITELLM))
    }

    @Test
    fun `cache is scoped per service and can be invalidated`() {
        val clock = MutableClock(0)
        val cache = ConnectionStatusCache(clock)
        val success = ConnectionTestResult.Success(latencyMs = 5)

        cache.put(ServiceKind.LITELLM, success)
        assertEquals(null, cache.get(ServiceKind.ADGUARD_HOME))

        cache.invalidate(ServiceKind.LITELLM)
        assertEquals(null, cache.get(ServiceKind.LITELLM))
    }

    private class MutableClock(var now: Long) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(now)

        override fun millis(): Long = now
    }

    private companion object {
        const val SUCCESS = "success"
        const val FAILURE = "failure"
    }
}
