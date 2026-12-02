package com.homelab.core.model

/** Every numeric limit of the chat feature: the only place where such literals are declared. */
object ChatLimits {
    // SSE timeout profile
    const val SSE_CONNECT_TIMEOUT_MS = 10_000L
    const val SSE_READ_TIMEOUT_MS = 60_000L
    const val SSE_WRITE_TIMEOUT_MS = 15_000L

    // Streaming watchdogs
    const val FIRST_TOKEN_TIMEOUT_MS = 30_000L
    const val MAX_STREAM_DURATION_MS = 180_000L

    // Reconnect/backoff policy (only before the first token)
    const val MAX_RECONNECTS = 2
    const val RETRY_BASE_DELAY_MS = 500L
    const val RETRY_MULTIPLIER = 2.0
    const val RETRY_JITTER_RATIO = 0.2

    // Request parameters
    const val MAX_TOKENS = 1024
    const val TEMPERATURE = 0.7
    const val PROMPT_MAX_CHARS = 4000
    const val MAX_MESSAGE_CHARS = 8000

    // Conversation bounds
    const val MAX_HISTORY_MESSAGES = 40
    const val MAX_CONTEXT_MESSAGES = 20

    // Buffering
    const val STREAM_FLUSH_INTERVAL_MS = 50L
    const val STREAM_BUFFER_SIZE = 64
    const val MAX_CONCURRENT_STREAMS = 1
    const val MAX_CONVERSATIONS = 20
    const val TITLE_MAX_CHARS = 40
    const val MAX_MODELS = 50
    const val DEMO_TOKEN_INTERVAL_MS = 60L
}
