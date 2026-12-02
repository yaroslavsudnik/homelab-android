package com.homelab.core.network.readiness

import com.homelab.core.model.ServiceCredentials
import com.homelab.core.network.ConnectionFailureMapper
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.adguard.AdGuardApi
import com.homelab.core.network.di.Readiness
import com.homelab.core.network.probe.elapsedMsSince
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Credentials

/**
 * Readiness check of AdGuardHome via `<base>/control/status`.
 *
 * The caller reads the Basic password from the secret storage right before the call; the probe
 * itself never touches storage and never exposes the secret in a result.
 */
@Singleton
class AdGuardStatusProbe @Inject constructor(
    @Readiness private val api: AdGuardApi,
    @Readiness private val retryPolicy: RetryPolicy,
) {

    suspend fun probe(baseUrl: String, credentials: ServiceCredentials.Basic): ReadinessResult {
        val startedAtNanos = System.nanoTime()
        return try {
            val response = retryPolicy.execute(
                shouldRetry = { !it.isSuccessful && RetryPolicy.isRetryableHttpCode(it.code()) },
            ) {
                api.status(
                    statusUrl(baseUrl),
                    Credentials.basic(credentials.username, credentials.password),
                )
            }
            val latencyMs = elapsedMsSince(startedAtNanos)
            val body = response.body()
            if (response.isSuccessful) {
                ReadinessResult.Ready(
                    latencyMs = latencyMs,
                    version = body?.version?.takeIf { it.isNotEmpty() },
                    protectionEnabled = body?.protectionEnabled,
                )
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

    private fun statusUrl(baseUrl: String): String = baseUrl.trimEnd('/') + STATUS_PATH

    companion object {
        const val STATUS_PATH = "/control/status"
    }
}
