package com.homelab.core.network.api.litellm.chat

import com.homelab.core.model.ChatLimits
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Request body for `POST /v1/chat/completions`. Always streams. */
@Serializable
data class ChatCompletionRequestDto(
    val model: String = "",
    val messages: List<ChatMessageDto> = emptyList(),
    val stream: Boolean = true,
    @SerialName("max_tokens") val maxTokens: Int = ChatLimits.MAX_TOKENS,
    val temperature: Double = ChatLimits.TEMPERATURE,
)
