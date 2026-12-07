package com.homelab.core.model

/** A conversation keeps the latest messages in memory for the session. */
data class ChatConversation(
    val id: ConversationId,
    val title: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
