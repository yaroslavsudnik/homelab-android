package com.homelab.core.network

import com.homelab.core.model.ConnectionLimits
import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.math.pow
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Retry policy of connection checks: at most [maxAttempts] attempts, exponential backoff
 * `500 ms * 2` with 20% jitter. Only transport failures and `5xx` answers are retried, so a
 * `4xx` answer produces exactly one request.
 */
class RetryPolicy(
    private val maxAttempts: Int = ConnectionLimits.MAX_RETRIES_CONNECTION,
    private val baseDelayMs: Long = BASE_DELAY_MS,
    private val backoffMultiplier: Double = 2.0,
    private val jitterRatio: Double = 0.2,
    private val random: Random = Random.Default,
) {

    suspend fun <T> execute(shouldRetry: (T) -> Boolean, block: suspend () -> T): T {
        var attempt = 1
        while (true) {
            try {
                val result = block()
                if (attempt >= maxAttempts || !shouldRetry(result)) return result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (attempt >= maxAttempts || !isRetryable(e)) throw e
            }
            delay(delayForAttempt(attempt))
            attempt++
        }
    }

    /** Delay before the retry that follows [attempt] (1-based). */
    internal fun delayForAttempt(attempt: Int): Long {
        val exponential = baseDelayMs * backoffMultiplier.pow(attempt - 1)
        val jitter = exponential * jitterRatio * (random.nextDouble() * 2 - 1)
        return (exponential + jitter).toLong().coerceAtLeast(0)
    }

    companion object {
        private const val BASE_DELAY_MS = 500L

        fun isRetryable(throwable: Throwable): Boolean =
            throwable is SocketTimeoutException || throwable is IOException

        fun isRetryableHttpCode(code: Int): Boolean = code in 500..599
    }
}
