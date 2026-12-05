package com.homelab.feature.chat.presentation

import com.homelab.core.model.ConversationId

/** Everything the user (or the screen lifecycle) can ask the chat to do. */
sealed interface ChatIntent {

    /** Starts a fresh conversation and makes it active. */
    data object NewConversation : ChatIntent

    /** Switches the active conversation. A running stream keeps going. */
    data class SelectConversation(val id: ConversationId) : ChatIntent

    /** Drops the conversation; deleting the streaming one cancels the stream. */
    data class DeleteConversation(val id: ConversationId) : ChatIntent

    /** Sends the prompt to the active conversation. */
    data class Send(val text: String) : ChatIntent

    /** Cancels the current stream, keeping the partial answer. */
    data object Stop : ChatIntent

    data class SelectModel(val model: String) : ChatIntent

    /** Screen entered `STARTED`: the model list is loaded once. */
    data object OnStart : ChatIntent

    /** Screen left `STARTED`: the stream is bound to the view model and keeps running. */
    data object OnStop : ChatIntent
}
