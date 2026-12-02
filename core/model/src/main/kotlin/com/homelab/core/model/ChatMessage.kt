package com.homelab.core.model

/** A single chat message, immutable and Android-free. */
data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val text: String = "",
    val createdAtEpochMs: Long,
    val failure: ConnectionFailure? = null,
    val isStreaming: Boolean = false,
    val isTruncated: Boolean = false,
    val stopped: Boolean = false,
)
