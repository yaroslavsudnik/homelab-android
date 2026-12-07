package com.homelab.core.network.api.litellm.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Token usage reported in the final chunk (not used by the UI). */
@Serializable
data class UsageDto(
    @SerialName("prompt_tokens") val promptTokens: Int = 0,
    @SerialName("completion_tokens") val completionTokens: Int = 0,
    @SerialName("total_tokens") val totalTokens: Int = 0,
)
