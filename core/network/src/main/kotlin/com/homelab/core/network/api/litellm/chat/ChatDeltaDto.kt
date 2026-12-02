package com.homelab.core.network.api.litellm.chat

import kotlinx.serialization.Serializable

/** Delta payload of a chat completion chunk. */
@Serializable
data class ChatDeltaDto(
    val role: String? = null,
    val content: String? = null,
)
