package com.homelab.core.network.api.litellm.chat

import kotlinx.serialization.Serializable

/** A message inside a chat completion request. */
@Serializable
data class ChatMessageDto(
    val role: String = "",
    val content: String = "",
)
