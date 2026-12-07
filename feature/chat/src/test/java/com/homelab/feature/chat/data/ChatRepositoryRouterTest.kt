package com.homelab.feature.chat.data

import app.cash.turbine.test
import com.homelab.core.common.demo.DemoModeGate
import com.homelab.core.model.ChatFinishReason
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.network.chat.ChatModelsResult
import com.homelab.feature.chat.domain.ChatRepository
import com.homelab.feature.chat.domain.ChatStreamRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The router must not outlive a finite stream: the terminal event closes the answer, so the
 * caller (`ChatViewModel`) has to see the completion and release the single stream slot.
 */
class ChatRepositoryRouterTest {

    private class FakeGate(initial: Boolean) : DemoModeGate {
        override val isDemo = MutableStateFlow(initial)
    }

    private class FiniteChatRepository : ChatRepository {
        override val demoMode: Flow<Boolean> = flowOf(true)

        override suspend fun listModels(): ChatModelsResult = ChatModelsResult.Success(MODELS)

        override fun stream(request: ChatStreamRequest): Flow<ChatStreamEvent> = flow {
            emit(ChatStreamEvent.Delta("test"))
            emit(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false))
        }
    }

    @Test
    fun `stream completes after the terminal event of the delegate`() = runTest {
        val router = ChatRepositoryRouter(
            gate = FakeGate(initial = true),
            real = FiniteChatRepository(),
            demo = FiniteChatRepository(),
        )

        router.stream(REQUEST).test {
            assertEquals(ChatStreamEvent.Delta("test"), awaitItem())
            assertEquals(
                ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false),
                awaitItem(),
            )
            awaitComplete()
        }
    }

    private companion object {
        val MODELS = listOf("test-model")
        val REQUEST = ChatStreamRequest(model = "test-model", messages = emptyList())
    }
}
