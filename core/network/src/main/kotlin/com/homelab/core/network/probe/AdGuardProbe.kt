package com.homelab.core.network.probe

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.api.adguard.AdGuardApi
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import okhttp3.Credentials

/** Checks AdGuardHome by reading its control status with basic authentication. */
@Singleton
class AdGuardProbe @Inject constructor(
    private val api: AdGuardApi,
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
            val response = api.status(
                statusUrl(config.baseUrl),
                Credentials.basic(basic.username, basic.password),
            )
            if (response.isSuccessful) {
                ConnectionTestResult.Success(
                    latencyMs = elapsedMsSince(startedAtNanos),
                    detail = response.body()?.version?.takeIf { it.isNotEmpty() },
                )
            } else {
                response.errorBody()?.close()
                ConnectionTestResult.Failure(ConnectionFailure.Unknown(response.code()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            ConnectionTestResult.Failure(ConnectionFailure.Timeout)
        } catch (e: Throwable) {
            ConnectionTestResult.Failure(ConnectionFailure.Network)
        }
    }

    private fun statusUrl(baseUrl: String): String = baseUrl.trimEnd('/') + STATUS_PATH

    companion object {
        const val STATUS_PATH = "/control/status"
    }
}
