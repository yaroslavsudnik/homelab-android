package com.homelab.core.network.probe

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.ConnectionFailureMapper
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.adguard.AdGuardApi
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Credentials

/** Checks AdGuardHome by reading its control status with basic authentication. */
@Singleton
class AdGuardProbe @Inject constructor(
    private val api: AdGuardApi,
    private val retryPolicy: RetryPolicy,
) : ServiceProbe {

    override val kind: ServiceKind = ServiceKind.ADGUARD_HOME

    override suspend fun probe(
        config: ServiceConfig,
        credentials: ServiceCredentials?,
    ): ConnectionTestResult {
        val basic = credentials as? ServiceCredentials.Basic
            ?: return ConnectionTestResult.Failure(ConnectionFailure.MissingCredentials)

        val startedAtNanos = System.nanoTime()
        return try {
            val response = retryPolicy.execute(
                shouldRetry = { !it.isSuccessful && RetryPolicy.isRetryableHttpCode(it.code()) },
            ) {
                api.status(
                    statusUrl(config.baseUrl),
                    Credentials.basic(basic.username, basic.password),
                )
            }
            if (response.isSuccessful) {
                ConnectionTestResult.Success(
                    latencyMs = elapsedMsSince(startedAtNanos),
                    detail = response.body()?.version?.takeIf { it.isNotEmpty() },
                )
            } else {
                response.errorBody()?.close()
                ConnectionTestResult.Failure(ConnectionFailureMapper.map(response.code()))
            }
        } catch (e: Throwable) {
            ConnectionTestResult.Failure(ConnectionFailureMapper.map(e))
        }
    }

    private fun statusUrl(baseUrl: String): String = baseUrl.trimEnd('/') + STATUS_PATH

    companion object {
        const val STATUS_PATH = "/control/status"
    }
}
