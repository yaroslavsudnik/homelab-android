package com.homelab.feature.chat.domain

import com.homelab.core.model.ChatMessage

/**
 * Everything the data layer needs to open one streamed completion.
 * The conversation it belongs to stays a presentation concern.
 */
data class ChatStreamRequest(
    val model: String,
    val messages: List<ChatMessage>,
)
