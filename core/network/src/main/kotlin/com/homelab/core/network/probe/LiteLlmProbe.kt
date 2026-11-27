package com.homelab.core.network.probe

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.api.litellm.LiteLlmApi
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/** Checks a LiteLLM gateway by listing its models with a bearer token. */
@Singleton
class LiteLlmProbe @Inject constructor(
    private val api: LiteLlmApi,
) : ServiceProbe {

    override val kind: ServiceKind = ServiceKind.LITELLM

    override suspend fun probe(
        config: ServiceConfig,
        credentials: ServiceCredentials?,
    ): ConnectionTestResult {
        val bearer = credentials as? ServiceCredentials.Bearer
            ?: return ConnectionTestResult.Failure(ConnectionFailure.MissingCredentials)

        val startedAtNanos = System.nanoTime()
        return try {
            val response = api.models(modelsUrl(config.baseUrl), BEARER_PREFIX + bearer.token)
            if (response.isSuccessful) {
                val modelsCount = response.body()?.data?.size
                ConnectionTestResult.Success(
                    latencyMs = elapsedMsSince(startedAtNanos),
                    detail = modelsCount?.let { "$MODELS_DETAIL_PREFIX$it" },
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

    private fun modelsUrl(baseUrl: String): String = baseUrl.trimEnd('/') + MODELS_PATH

    companion object {
        const val MODELS_PATH = "/v1/models"
        private const val BEARER_PREFIX = "Bearer "
        private const val MODELS_DETAIL_PREFIX = "models="
    }
}
