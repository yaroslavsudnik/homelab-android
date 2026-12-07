package com.homelab.core.network.di

import com.homelab.core.model.ChatLimits
import com.homelab.core.network.api.litellm.chat.ChatCompletionRequestDto
import com.homelab.core.network.api.litellm.chat.ChatMessageDto
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Locks the DI `Json` configuration: defaulted request fields must reach the wire,
 * otherwise LiteLLM answers with plain JSON instead of an SSE stream.
 */
class NetworkModuleJsonTest {

    @Test
    fun `encodes default values of the chat request dto`() {
        val request = ChatCompletionRequestDto(
            model = "m",
            messages = listOf(ChatMessageDto(role = "user", content = "hi")),
        )

        val body = NetworkModule.provideJson()
            .encodeToString(ChatCompletionRequestDto.serializer(), request)

        assertTrue(body.contains("\"stream\":true"), body)
        assertTrue(body.contains("\"max_tokens\":${ChatLimits.MAX_TOKENS}"), body)
        assertTrue(body.contains("\"temperature\":${ChatLimits.TEMPERATURE}"), body)
    }
}
