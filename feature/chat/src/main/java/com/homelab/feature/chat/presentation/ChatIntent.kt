package com.homelab.feature.chat.presentation

import com.homelab.core.model.ConversationId

/** Everything the user can ask the chat to do. */
sealed interface ChatIntent {

    /** Reloads the model list; a fresh cache is served without a network call. */
    data object LoadModels : ChatIntent

    data class SelectModel(val model: String) : ChatIntent

    /** Updates the composer text, trimmed to `CHAT_PROMPT_MAX_CHARS`. */
    data class PromptChanged(val value: String) : ChatIntent

    /** Sends the current prompt to the active conversation. */
    data object Send : ChatIntent

    /** Cancels the current stream, keeping the partial answer. */
    data object Stop : ChatIntent

    /** Drops the failed answer and repeats the last user prompt. */
    data object Retry : ChatIntent

    /** Starts a fresh conversation and makes it active. */
    data object NewConversation : ChatIntent

    /** Switches the active conversation. A running stream keeps going. */
    data class SelectConversation(val id: ConversationId) : ChatIntent

    /** Drops the conversation; deleting the streaming one cancels the stream. */
    data class DeleteConversation(val id: ConversationId) : ChatIntent

    data object OpenConversations : ChatIntent

    data object DismissConversations : ChatIntent

    /** Opens the connection settings for LiteLLM. */
    data object OpenConnection : ChatIntent
}
