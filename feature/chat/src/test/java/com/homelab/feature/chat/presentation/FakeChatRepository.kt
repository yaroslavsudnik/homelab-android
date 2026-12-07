package com.homelab.feature.chat.presentation

import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.network.chat.ChatModelsResult
import com.homelab.feature.chat.domain.ChatRepository
import com.homelab.feature.chat.domain.ChatStreamRequest
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.transformWhile

/**
 * Stand-in of the chat repository: the test pushes every stream event by hand through [emit],
 * so the deltas, the terminal events and the cancellation of the collector are fully controlled
 * by the test instead of a timer.
 */
class FakeChatRepository(
    initialDemoMode: Boolean = true,
    models: List<String> = DEFAULT_MODELS,
) : ChatRepository {

    private val demoFlow = MutableStateFlow(initialDemoMode)
    private val events = Channel<ChatStreamEvent>(Channel.UNLIMITED)

    override val demoMode: Flow<Boolean> = demoFlow

    var modelsResult: ChatModelsResult = ChatModelsResult.Success(models)

    var listModelsCalls: Int = 0
        private set

    /** Number of actual subscriptions: a retry would increase it. */
    var streamCalls: Int = 0
        private set

    var lastRequest: ChatStreamRequest? = null
        private set

    /** `true` while the flow is collected; a cancelled collector flips it back in `finally`. */
    @Volatile
    var isStreamActive: Boolean = false
        private set

    override suspend fun listModels(): ChatModelsResult {
        listModelsCalls++
        return modelsResult
    }

    override fun stream(request: ChatStreamRequest): Flow<ChatStreamEvent> = flow {
        streamCalls++
        lastRequest = request
        isStreamActive = true
        try {
            // A terminal event closes the stream, exactly like the SSE transport does.
            emitAll(
                events.receiveAsFlow().transformWhile { event ->
                    emit(event)
                    event is ChatStreamEvent.Delta
                },
            )
        } finally {
            isStreamActive = false
        }
    }

    /** Puts the next event into the open stream; the view model consumes it on its dispatcher. */
    fun emit(event: ChatStreamEvent) {
        check(events.trySend(event).isSuccess) { "the fake stream is already closed" }
    }

    fun setDemoMode(enabled: Boolean) {
        demoFlow.value = enabled
    }

    companion object {
        val DEFAULT_MODELS = listOf("test-model", "test-model-2")
    }
}
