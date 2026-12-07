package com.homelab.core.network.chat

import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.network.ConnectionFailureMapper
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.litellm.LiteLlmApi
import com.homelab.core.network.di.Readiness
import javax.inject.Inject
import javax.inject.Singleton

/** Lists LiteLLM models, capping and deduplicating the result. */
@Singleton
class LiteLlmModelsProbe @Inject constructor(
    @Readiness private val api: LiteLlmApi,
    @Readiness private val retryPolicy: RetryPolicy,
) {

    suspend fun listModels(baseUrl: String, bearerToken: String): ChatModelsResult {
        return try {
            val response = retryPolicy.execute(
                shouldRetry = { !it.isSuccessful && RetryPolicy.isRetryableHttpCode(it.code()) },
            ) {
                api.models(modelsUrl(baseUrl), BEARER_PREFIX + bearerToken)
            }
            if (response.isSuccessful) {
                val ids = response.body()?.data
                    ?.mapNotNull { it.id }
                    ?.distinct()
                    ?.take(ChatLimits.MAX_MODELS)
                    .orEmpty()
                ChatModelsResult.Success(ids)
            } else {
                response.errorBody()?.close()
                ChatModelsResult.Failure(ConnectionFailureMapper.map(response.code()))
            }
        } catch (e: Throwable) {
            ChatModelsResult.Failure(ConnectionFailureMapper.map(e))
        }
    }

    private fun modelsUrl(baseUrl: String): String = baseUrl.trimEnd('/') + MODELS_PATH

    private companion object {
        const val MODELS_PATH = "/v1/models"
        const val BEARER_PREFIX = "Bearer "
    }
}
