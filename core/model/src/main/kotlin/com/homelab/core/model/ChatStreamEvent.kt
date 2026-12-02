package com.homelab.core.model

/** Events emitted by the chat SSE stream. */
sealed interface ChatStreamEvent {

    /** Next token fragment. Empty deltas are not emitted. */
    data class Delta(val text: String) : ChatStreamEvent

    /** Terminal event: the stream finished, possibly truncated. */
    data class Completed(val finishReason: ChatFinishReason, val truncated: Boolean) : ChatStreamEvent

    /** Terminal error before the first token. */
    data class Failed(val failure: ConnectionFailure) : ChatStreamEvent
}
