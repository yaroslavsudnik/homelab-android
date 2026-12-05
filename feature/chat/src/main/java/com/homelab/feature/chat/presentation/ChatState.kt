package com.homelab.feature.chat.presentation

import androidx.compose.runtime.Immutable
import com.homelab.core.model.ChatRole
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConversationId

/**
 * Single state of the chat screen. The four base states are:
 * - initial loading: [isInitialLoading] is `true` until the first model list arrives;
 * - empty: [conversations] is empty, the screen shows the onboarding hints;
 * - content: [activeConversationId] points to a conversation from [conversations];
 * - error: [modelsFailure] is set or the active conversation holds a failed message.
 *
 * The token of the endpoint is never a part of this state.
 */
@Immutable
data class ChatState(
    val demoMode: Boolean = true,
    val isInitialLoading: Boolean = true,
    val isOffline: Boolean = false,
    val configured: Boolean = false,
    val conversations: List<ConversationUi> = emptyList(),
    val activeConversationId: ConversationId? = null,
    val models: List<String> = emptyList(),
    val selectedModel: String? = null,
    val isModelsLoading: Boolean = false,
    val modelsFailure: ConnectionFailure? = null,
    val prompt: String = "",
    /** The only conversation that streams right now; `null` when the chat is idle. */
    val activeStreamConversationId: ConversationId? = null,
    val isConversationsSheetOpen: Boolean = false,
) {
    val activeConversation: ConversationUi?
        get() = conversations.firstOrNull { it.id == activeConversationId }

    val isStreaming: Boolean
        get() = activeStreamConversationId != null
}

/** One conversation as the screen sees it. */
@Immutable
data class ConversationUi(
    val id: ConversationId,
    val title: String? = null,
    val messages: List<ChatMessageUi> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
    val isStreaming: Boolean = false,
)

/** One message as the screen sees it. */
@Immutable
data class ChatMessageUi(
    val id: String,
    val role: ChatRole,
    val text: String = "",
    val createdAtEpochMs: Long,
    val isStreaming: Boolean = false,
    val isTruncated: Boolean = false,
    val stopped: Boolean = false,
    val failure: ConnectionFailure? = null,
)
