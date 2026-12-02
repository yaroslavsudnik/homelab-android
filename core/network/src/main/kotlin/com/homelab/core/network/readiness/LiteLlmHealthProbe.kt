package com.homelab.core.network.readiness

import com.homelab.core.network.ConnectionFailureMapper
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.litellm.LiteLlmApi
import com.homelab.core.network.di.Readiness
import com.homelab.core.network.probe.elapsedMsSince
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Readiness check of a LiteLLM gateway via `<base>/health`.
 *
 * The probe takes no credentials at all, so the API key is physically unable to reach the
 * request: `401/403` answers are impossible here and the dashboard shows a "key not verified"
 * badge instead.
 */
@Singleton
class LiteLlmHealthProbe @Inject constructor(
    @Readiness private val api: LiteLlmApi,
    @Readiness private val retryPolicy: RetryPolicy,
) {

    suspend fun probe(baseUrl: String): ReadinessResult {
        val startedAtNanos = System.nanoTime()
        return try {
            val response = retryPolicy.execute(
                shouldRetry = { !it.isSuccessful && RetryPolicy.isRetryableHttpCode(it.code()) },
            ) {
                api.health(healthUrl(baseUrl))
            }
            val latencyMs = elapsedMsSince(startedAtNanos)
            if (response.isSuccessful) {
                ReadinessResult.Ready(latencyMs = latencyMs)
            } else {
                response.errorBody()?.close()
                readinessFailure(latencyMs, response.code())
            }
        } catch (e: Throwable) {
            ReadinessResult.Failed(ConnectionFailureMapper.map(e))
        }
    }

    private fun readinessFailure(latencyMs: Long, code: Int): ReadinessResult =
        if (RetryPolicy.isRetryableHttpCode(code)) {
            ReadinessResult.Degraded(latencyMs = latencyMs, code = code)
        } else {
            ReadinessResult.Failed(ConnectionFailureMapper.map(code))
        }

    private fun healthUrl(baseUrl: String): String = baseUrl.trimEnd('/') + HEALTH_PATH

    companion object {
        const val HEALTH_PATH = "/health"
    }
}
