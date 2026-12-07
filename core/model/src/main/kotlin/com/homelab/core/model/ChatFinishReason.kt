package com.homelab.core.model

/** Reason why the model stopped generating tokens. */
enum class ChatFinishReason {
    STOP,
    LENGTH,
    CONTENT_FILTER,
    UNKNOWN,
}
