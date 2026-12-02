package com.homelab.core.network.api.litellm.chat

import kotlinx.serialization.Serializable

/** A single SSE chunk for a chat completion stream. */
@Serializable
data class ChatCompletionChunkDto(
    val choices: List<ChatChoiceDto> = emptyList(),
    val usage: UsageDto? = null,
)
