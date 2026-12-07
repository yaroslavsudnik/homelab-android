package com.homelab.feature.chat.data

import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.contract.SecretStore
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.HttpsUrlValidator
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlInvalidReason
import com.homelab.core.model.UrlValidation
import com.homelab.core.network.api.litellm.chat.ChatCompletionRequestDto
import com.homelab.core.network.api.litellm.chat.ChatMessageDto
import com.homelab.core.network.chat.ChatModelsResult
import com.homelab.core.network.chat.LiteLlmChatStreamClient
import com.homelab.core.network.chat.LiteLlmModelsProbe
import com.homelab.feature.chat.domain.ChatRepository
import com.homelab.feature.chat.domain.ChatStreamRequest
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Real mode: the base URL comes from [SettingsRepository], the API key is read from [SecretStore]
 * on every call and never stored in a field, and the URL passes [HttpsUrlValidator] before any
 * network request. The SSE transport itself stays in `:core:network`.
 */
@Singleton
class RealChatRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val secrets: SecretStore,
    private val modelsProbe: LiteLlmModelsProbe,
    private val streamClient: LiteLlmChatStreamClient,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : ChatRepository {

    override val demoMode: Flow<Boolean> = settings.demoMode

    private val modelsMutex = Mutex()
    private var cachedModels: ChatModelsResult.Success? = null
    private var modelsCachedAtEpochMs: Long = 0L

    override suspend fun listModels(): ChatModelsResult = withContext(dispatchers.io) {
        modelsMutex.withLock {
            val fresh = cachedModels
                ?.takeIf { clock.millis() - modelsCachedAtEpochMs < MODELS_CACHE_TTL_MS }
            if (fresh != null) return@withLock fresh

            when (val endpoint = resolveEndpoint()) {
                is Endpoint.Failed -> ChatModelsResult.Failure(endpoint.failure)
                is Endpoint.Ready -> {
                    when (val result = modelsProbe.listModels(endpoint.baseUrl, endpoint.token)) {
                        is ChatModelsResult.Success -> {
                            cachedModels = result
                            modelsCachedAtEpochMs = clock.millis()
                            result
                        }

                        is ChatModelsResult.Failure -> result
                    }
                }
            }
        }
    }

    override fun stream(request: ChatStreamRequest): Flow<ChatStreamEvent> = flow {
        when (val endpoint = resolveEndpoint()) {
            is Endpoint.Failed -> emit(ChatStreamEvent.Failed(endpoint.failure))
            is Endpoint.Ready -> emitAll(
                streamClient.stream(
                    baseUrl = endpoint.baseUrl,
                    bearerToken = endpoint.token,
                    request = ChatCompletionRequestDto(
                        model = request.model,
                        messages = request.messages
                            .takeLast(ChatLimits.MAX_CONTEXT_MESSAGES)
                            .map { ChatMessageDto(role = it.role.name.lowercase(), content = it.text) },
                    ),
                ),
            )
        }
    }

    /** Resolves URL and secret at call time; the secret is never returned outside this method chain. */
    private suspend fun resolveEndpoint(): Endpoint {
        val baseUrl = settings.connectionSettings.first()
            .services[ServiceKind.LITELLM]
            ?.baseUrl
            .orEmpty()
        val token = secrets.get(SecretKey.LITELLM_API_KEY)
        if (baseUrl.isBlank() || token.isNullOrBlank()) {
            return Endpoint.Failed(ConnectionFailure.MissingCredentials)
        }
        return when (val validation = HttpsUrlValidator.validate(baseUrl)) {
            is UrlValidation.Valid -> Endpoint.Ready(validation.normalized, token)
            is UrlValidation.Invalid -> Endpoint.Failed(ConnectionFailure.InvalidUrl(validation.reason))
            UrlValidation.Idle -> Endpoint.Failed(ConnectionFailure.InvalidUrl(UrlInvalidReason.BLANK))
        }
    }

    /**
     * Deliberately not a `data class`: the default `toString()` must not expose [token].
     */
    private sealed interface Endpoint {
        class Ready(val baseUrl: String, val token: String) : Endpoint

        data class Failed(val failure: ConnectionFailure) : Endpoint
    }

    private companion object {
        val MODELS_CACHE_TTL_MS = ConnectionLimits.CONNECTION_CHECK_CACHE_TTL_MS
    }
}
