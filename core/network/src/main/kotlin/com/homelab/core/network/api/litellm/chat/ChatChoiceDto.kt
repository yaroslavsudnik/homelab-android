package com.homelab.core.network.api.litellm.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One choice inside a chat completion chunk. */
@Serializable
data class ChatChoiceDto(
    val delta: ChatDeltaDto? = null,
    @SerialName("finish_reason") val finishReason: String? = null,
)
