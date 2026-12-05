package com.homelab.feature.chat.domain

import com.homelab.core.model.ConversationId
import java.util.UUID
import javax.inject.Inject

/** Default [ChatIdFactory] backed by random UUIDs. */
class UuidChatIdFactory @Inject constructor() : ChatIdFactory {

    override fun newConversationId(): ConversationId = ConversationId(UUID.randomUUID().toString())

    override fun newMessageId(): String = UUID.randomUUID().toString()
}
