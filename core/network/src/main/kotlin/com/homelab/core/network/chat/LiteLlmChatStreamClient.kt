package com.homelab.core.network.chat

import com.homelab.core.model.ChatFinishReason
import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.HttpsUrlValidator
import com.homelab.core.model.UrlValidation
import com.homelab.core.network.ConnectionFailureMapper
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.litellm.chat.ChatCompletionChunkDto
import com.homelab.core.network.api.litellm.chat.ChatCompletionRequestDto
import com.homelab.core.network.di.Sse
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources

/**
 * SSE client for `/v1/chat/completions`. Exposes only a typed `Flow<ChatStreamEvent>`:
 * raw JSON and `data:` lines never leave this module.
 */
@Singleton
class LiteLlmChatStreamClient @Inject constructor(
    @Sse private val client: OkHttpClient,
    private val json: Json,
) {

    fun stream(
        baseUrl: String,
        bearerToken: String,
        request: ChatCompletionRequestDto,
    ): Flow<ChatStreamEvent> = callbackFlow {
        when {
            baseUrl.isBlank() || bearerToken.isBlank() -> {
                trySend(ChatStreamEvent.Failed(ConnectionFailure.MissingCredentials))
                close()
                return@callbackFlow
            }
        }

        val validation = HttpsUrlValidator.validate(baseUrl)
        if (validation is UrlValidation.Invalid) {
            trySend(ChatStreamEvent.Failed(ConnectionFailure.InvalidUrl(validation.reason)))
            close()
            return@callbackFlow
        }

        val normalizedBase = (validation as UrlValidation.Valid).normalized.trimEnd('/')
        val sseRequest = createRequest(normalizedBase, bearerToken, request)

        var reconnectsUsed = 0
        var firstTokenReceived = false
        var completed = false
        var truncated = false
        var currentEventSource: EventSource? = null
        var charsEmitted = 0

        var firstTokenJob: Job? = null
        var maxDurationJob: Job? = null

        fun emitTerminal(event: ChatStreamEvent) {
            if (completed) return
            completed = true
            firstTokenJob?.cancel()
            maxDurationJob?.cancel()
            val fixedEvent = if (event is ChatStreamEvent.Completed && truncated && !event.truncated) {
                ChatStreamEvent.Completed(event.finishReason, truncated = true)
            } else {
                event
            }
            trySend(fixedEvent)
            close()
        }

        fun startWatchdogs(eventSource: EventSource) {
            firstTokenJob?.cancel()
            firstTokenJob = launch {
                delay(ChatLimits.FIRST_TOKEN_TIMEOUT_MS)
                if (!completed) {
                    currentEventSource?.cancel()
                    emitTerminal(ChatStreamEvent.Failed(ConnectionFailure.Timeout))
                }
            }
            if (maxDurationJob == null) {
                maxDurationJob = launch {
                    delay(ChatLimits.MAX_STREAM_DURATION_MS)
                    if (!completed) {
                        currentEventSource?.cancel()
                        emitTerminal(ChatStreamEvent.Completed(ChatFinishReason.UNKNOWN, truncated = true))
                    }
                }
            }
        }

        while (!completed) {
            val attemptResult = CompletableDeferred<AttemptResult>()

            val listener = object : EventSourceListener() {
                override fun onOpen(eventSource: EventSource, response: Response) {
                    startWatchdogs(eventSource)
                }

                override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                    if (data.isBlank()) return
                    if (data == DONE_MARKER) {
                        emitTerminal(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false))
                        eventSource.cancel()
                        return
                    }

                    val chunk = try {
                        json.decodeFromString(ChatCompletionChunkDto.serializer(), data)
                    } catch (e: Throwable) {
                        return
                    }

                    if (chunk.choices.isEmpty()) return
                    val choice = chunk.choices.firstOrNull() ?: return

                    if (choice.finishReason != null) {
                        val (reason, _) = mapFinishReason(choice.finishReason)
                        emitTerminal(ChatStreamEvent.Completed(reason, truncated))
                        eventSource.cancel()
                        return
                    }

                    val content = choice.delta?.content
                    if (content.isNullOrEmpty()) return

                    firstTokenReceived = true
                    firstTokenJob?.cancel()

                    val remaining = ChatLimits.MAX_MESSAGE_CHARS - charsEmitted
                    if (remaining <= 0) {
                        truncated = true
                        return
                    }
                    val emitText = if (content.length > remaining) {
                        truncated = true
                        content.take(remaining)
                    } else {
                        content
                    }
                    charsEmitted += emitText.length
                    trySend(ChatStreamEvent.Delta(emitText))
                }

                override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                    if (completed) return
                    if (t is CancellationException) throw t

                    if (firstTokenReceived) {
                        emitTerminal(ChatStreamEvent.Completed(ChatFinishReason.UNKNOWN, truncated = true))
                        return
                    }

                    if (response != null) {
                        val code = response.code
                        if (code in 400..499) {
                            attemptResult.complete(AttemptResult.Terminal(ChatStreamEvent.Failed(ConnectionFailureMapper.map(code))))
                            return
                        }
                        if (RetryPolicy.isRetryableHttpCode(code)) {
                            attemptResult.complete(AttemptResult.Retryable)
                            return
                        }
                        attemptResult.complete(AttemptResult.Terminal(ChatStreamEvent.Failed(ConnectionFailureMapper.map(code))))
                        return
                    }

                    if (t != null) {
                        if (t is CancellationException) throw t
                        if (RetryPolicy.isRetryable(t)) {
                            attemptResult.complete(AttemptResult.Retryable)
                            return
                        }
                        attemptResult.complete(AttemptResult.Terminal(ChatStreamEvent.Failed(ConnectionFailureMapper.map(t))))
                        return
                    }

                    attemptResult.complete(AttemptResult.Retryable)
                }

                override fun onClosed(eventSource: EventSource) {
                    if (!completed && firstTokenReceived) {
                        emitTerminal(ChatStreamEvent.Completed(ChatFinishReason.UNKNOWN, truncated = true))
                    }
                    if (!completed && !firstTokenReceived) {
                        attemptResult.complete(AttemptResult.Retryable)
                    }
                }
            }

            val eventSource = EventSources.createFactory(client).newEventSource(sseRequest, listener)
            currentEventSource = eventSource

            val result = attemptResult.await()
            when (result) {
                is AttemptResult.Terminal -> {
                    emitTerminal(result.event)
                    break
                }
                AttemptResult.Retryable -> {
                    if (reconnectsUsed >= ChatLimits.MAX_RECONNECTS) {
                        val lastFailure = if (currentEventSource != null) {
                            ChatStreamEvent.Failed(ConnectionFailure.Timeout)
                        } else {
                            ChatStreamEvent.Failed(ConnectionFailure.Network)
                        }
                        emitTerminal(lastFailure)
                        break
                    }
                    reconnectsUsed++
                    delay(retryDelay(reconnectsUsed))
                }
            }
        }

        awaitClose {
            firstTokenJob?.cancel()
            maxDurationJob?.cancel()
            currentEventSource?.cancel()
        }
    }

    private fun createRequest(
        baseUrl: String,
        bearerToken: String,
        request: ChatCompletionRequestDto,
    ): Request {
        val body = json.encodeToString(ChatCompletionRequestDto.serializer(), request)
        return Request.Builder()
            .url(baseUrl + CHAT_COMPLETIONS_PATH)
            .header("Authorization", BEARER_PREFIX + bearerToken)
            .header("Accept", SSE_MEDIA_TYPE)
            .header("Content-Type", JSON_MEDIA_TYPE)
            .header("Accept-Encoding", "identity")
            .header("Cache-Control", "no-cache")
            .post(body.toRequestBody(JSON_MEDIA_TYPE.toMediaType()))
            .build()
    }

    private fun mapFinishReason(finishReason: String): Pair<ChatFinishReason, Boolean> = when (finishReason) {
        "stop" -> ChatFinishReason.STOP to false
        "length" -> ChatFinishReason.LENGTH to true
        "content_filter" -> ChatFinishReason.CONTENT_FILTER to true
        else -> ChatFinishReason.UNKNOWN to true
    }

    private fun retryDelay(attempt: Int): Long {
        val exponential = ChatLimits.RETRY_BASE_DELAY_MS * ChatLimits.RETRY_MULTIPLIER.pow(attempt - 1)
        val jitter = exponential * ChatLimits.RETRY_JITTER_RATIO * (Random.Default.nextDouble() * 2 - 1)
        return (exponential + jitter).toLong().coerceAtLeast(0)
    }

    private sealed interface AttemptResult {
        data object Retryable : AttemptResult
        data class Terminal(val event: ChatStreamEvent.Failed) : AttemptResult
    }

    private companion object {
        const val CHAT_COMPLETIONS_PATH = "/v1/chat/completions"
        const val BEARER_PREFIX = "Bearer "
        const val SSE_MEDIA_TYPE = "text/event-stream"
        const val JSON_MEDIA_TYPE = "application/json"
        const val DONE_MARKER = "[DONE]"
    }
}
