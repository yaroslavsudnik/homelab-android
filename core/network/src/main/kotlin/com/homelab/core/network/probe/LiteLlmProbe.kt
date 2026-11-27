package com.homelab.core.network.probe

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.ConnectionFailureMapper
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.litellm.LiteLlmApi
import javax.inject.Inject
import javax.inject.Singleton

/** Checks a LiteLLM gateway by listing its models with a bearer token. */
@Singleton
class LiteLlmProbe @Inject constructor(
    private val api: LiteLlmApi,
    private val retryPolicy: RetryPolicy,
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
            val response = retryPolicy.execute(
                shouldRetry = { !it.isSuccessful && RetryPolicy.isRetryableHttpCode(it.code()) },
            ) {
                api.models(modelsUrl(config.baseUrl), BEARER_PREFIX + bearer.token)
            }
            if (response.isSuccessful) {
                val modelsCount = response.body()?.data?.size
                ConnectionTestResult.Success(
                    latencyMs = elapsedMsSince(startedAtNanos),
                    detail = modelsCount?.let { "$MODELS_DETAIL_PREFIX$it" },
                )
            } else {
                response.errorBody()?.close()
                ConnectionTestResult.Failure(ConnectionFailureMapper.map(response.code()))
            }
        } catch (e: Throwable) {
            ConnectionTestResult.Failure(ConnectionFailureMapper.map(e))
        }
    }

    private fun modelsUrl(baseUrl: String): String = baseUrl.trimEnd('/') + MODELS_PATH

    companion object {
        const val MODELS_PATH = "/v1/models"
        private const val BEARER_PREFIX = "Bearer "
        private const val MODELS_DETAIL_PREFIX = "models="
    }
}
