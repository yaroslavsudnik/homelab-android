package com.homelab.core.network.readiness

import com.homelab.core.network.ConnectionFailureMapper
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.litellm.LiteLlmApi
import com.homelab.core.network.di.Readiness
import com.homelab.core.network.probe.elapsedMsSince
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import retrofit2.Response

/**
 * Readiness check of a LiteLLM gateway via `<base>/health/readiness`.
 *
 * The probe takes no credentials at all, so the API key is physically unable to reach the
 * request: `401/403` answers are impossible here and the dashboard shows a "key not verified"
 * badge instead.
 *
 * An old gateway or a proxy that does not expose the readiness path answers `404`. Only that
 * code falls back to the public `/health/liveliness` endpoint with one extra request; `5xx`,
 * `401/403`, timeouts and IO errors are mapped directly and never trigger the fallback. Both
 * requests go through the same `@Readiness` policy (one attempt each), so a tick costs at most
 * two HTTP calls and [ReadinessResult.Ready.latencyMs] reports the total cost of the check.
 */
@Singleton
class LiteLlmHealthProbe @Inject constructor(
    @Readiness private val api: LiteLlmApi,
    @Readiness private val retryPolicy: RetryPolicy,
) {

    suspend fun probe(baseUrl: String): ReadinessResult {
        val startedAtNanos = System.nanoTime()
        return try {
            val base = baseUrl.trimEnd('/')
            val response = call { api.readiness(base + HEALTH_PATH) }
            val effective = if (response.code() == HTTP_NOT_FOUND) {
                response.errorBody()?.close()
                call { api.liveliness(base + LIVELINESS_PATH) }
            } else {
                response
            }
            val latencyMs = elapsedMsSince(startedAtNanos)
            if (effective.isSuccessful) {
                ReadinessResult.Ready(latencyMs = latencyMs)
            } else {
                effective.errorBody()?.close()
                readinessFailure(latencyMs, effective.code())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            ReadinessResult.Failed(ConnectionFailureMapper.map(e))
        }
    }

    private suspend fun call(request: suspend () -> Response<Unit>): Response<Unit> =
        retryPolicy.execute(
            shouldRetry = { !it.isSuccessful && RetryPolicy.isRetryableHttpCode(it.code()) },
        ) {
            request()
        }

    private fun readinessFailure(latencyMs: Long, code: Int): ReadinessResult =
        if (RetryPolicy.isRetryableHttpCode(code)) {
            ReadinessResult.Degraded(latencyMs = latencyMs, code = code)
        } else {
            ReadinessResult.Failed(ConnectionFailureMapper.map(code))
        }

    companion object {
        const val HEALTH_PATH = "/health/readiness"
        const val LIVELINESS_PATH = "/health/liveliness"
        private const val HTTP_NOT_FOUND = 404
    }
}
