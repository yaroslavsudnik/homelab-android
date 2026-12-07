package com.homelab.core.network.api.litellm.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Delta payload of a chat completion chunk. */
@Serializable
data class ChatDeltaDto(
    val role: String? = null,
    val content: String? = null,
    /** Reasoning models stream this before the first visible token; liveness only, never shown. */
    @SerialName("reasoning_content") val reasoningContent: String? = null,
)
