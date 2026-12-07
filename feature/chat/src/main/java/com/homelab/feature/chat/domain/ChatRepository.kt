package com.homelab.feature.chat.domain

import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.network.chat.ChatModelsResult
import kotlinx.coroutines.flow.Flow

/**
 * Vertical slice of the chat feature. The screen depends on this contract only, so the Demo/Real
 * switch, the credential lookup and the SSE transport stay implementation details of the data layer.
 */
interface ChatRepository {
    val demoMode: Flow<Boolean>

    /** Models exposed by the endpoint, cached for the configured TTL; never throws. */
    suspend fun listModels(): ChatModelsResult

    /**
     * Opens one streamed completion. Cancelling the collector closes the connection and the
     * `CancellationException` is propagated to the caller.
     */
    fun stream(request: ChatStreamRequest): Flow<ChatStreamEvent>
}
