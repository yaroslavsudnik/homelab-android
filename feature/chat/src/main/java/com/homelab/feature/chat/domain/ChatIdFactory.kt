package com.homelab.feature.chat.domain

import com.homelab.core.model.ConversationId

/** Source of stable identifiers for conversations and messages. */
interface ChatIdFactory {
    fun newConversationId(): ConversationId

    fun newMessageId(): String
}
