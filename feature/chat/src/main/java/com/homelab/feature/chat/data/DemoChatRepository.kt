package com.homelab.feature.chat.data

import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ChatFinishReason
import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ChatRole
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.network.chat.ChatModelsResult
import com.homelab.feature.chat.domain.ChatRepository
import com.homelab.feature.chat.domain.ChatStreamRequest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Demo mode: a fixed model list and an echo stream. No credentials are read and no network
 * call is ever made, so the chat works right after a fresh clone.
 */
@Singleton
class DemoChatRepository @Inject constructor(
    private val settings: SettingsRepository,
) : ChatRepository {

    override val demoMode: Flow<Boolean> = settings.demoMode

    override suspend fun listModels(): ChatModelsResult = ChatModelsResult.Success(DEMO_MODELS)

    override fun stream(request: ChatStreamRequest): Flow<ChatStreamEvent> = flow {
        val prompt = request.messages.lastOrNull { it.role == ChatRole.USER }?.text.orEmpty()
        delay(ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS)

        val tokens = tokenize(prompt)
        for (token in tokens) {
            emit(ChatStreamEvent.Delta(token))
            delay(ChatLimits.DEMO_TOKEN_INTERVAL_MS)
        }
        emit(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false))
    }

    /** Splits the prompt into word tokens, keeping the original spacing as trailing spaces. */
    private fun tokenize(text: String): List<String> {
        val words = text.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        return words.mapIndexed { index, word ->
            if (index == words.lastIndex) word else "$word "
        }
    }

    companion object {
        val DEMO_MODELS = listOf(
            "demo-gpt-4o",
            "demo-claude-3-5-sonnet",
            "demo-llama-3-70b",
        )

        private val WHITESPACE = Regex("\\s+")
    }
}
