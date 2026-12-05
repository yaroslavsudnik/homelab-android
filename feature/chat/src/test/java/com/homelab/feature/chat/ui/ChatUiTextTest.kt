package com.homelab.feature.chat.ui

import com.homelab.core.model.ChatRole
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConversationId
import com.homelab.core.model.UrlInvalidReason
import com.homelab.feature.chat.R
import com.homelab.feature.chat.presentation.ChatMessageUi
import com.homelab.feature.chat.presentation.ChatState
import com.homelab.feature.chat.presentation.ConversationUi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChatUiTextTest {

    @Test
    fun `failure res is null without a failure`() {
        assertNull(ChatUiText.failureRes(null))
    }

    @Test
    fun `failure res maps every typed failure`() {
        assertEquals(
            R.string.chat_error_invalid_url,
            ChatUiText.failureRes(ConnectionFailure.InvalidUrl(UrlInvalidReason.NOT_HTTPS)),
        )
        assertEquals(
            R.string.chat_error_missing_credentials,
            ChatUiText.failureRes(ConnectionFailure.MissingCredentials),
        )
        assertEquals(
            R.string.chat_error_unauthorized,
            ChatUiText.failureRes(ConnectionFailure.Unauthorized),
        )
        assertEquals(
            R.string.chat_error_forbidden,
            ChatUiText.failureRes(ConnectionFailure.Forbidden),
        )
        assertEquals(
            R.string.chat_error_not_found,
            ChatUiText.failureRes(ConnectionFailure.NotFound),
        )
        assertEquals(
            R.string.chat_error_rate_limited,
            ChatUiText.failureRes(ConnectionFailure.RateLimited),
        )
        assertEquals(
            R.string.chat_error_server,
            ChatUiText.failureRes(ConnectionFailure.ServerError(503)),
        )
        assertEquals(
            R.string.chat_error_timeout,
            ChatUiText.failureRes(ConnectionFailure.Timeout),
        )
        assertEquals(
            R.string.chat_error_network,
            ChatUiText.failureRes(ConnectionFailure.Network),
        )
        assertEquals(
            R.string.chat_error_unknown,
            ChatUiText.failureRes(ConnectionFailure.Unknown(418)),
        )
    }

    @Test
    fun `models error is null while the list is fine`() {
        assertNull(ChatUiText.modelsErrorRes(ChatState()))
    }

    @Test
    fun `models error collapses unreachable endpoint into the offline message`() {
        assertEquals(
            R.string.chat_offline_message,
            ChatUiText.modelsErrorRes(
                ChatState(isOffline = true, modelsFailure = ConnectionFailure.Network),
            ),
        )
        assertEquals(
            R.string.chat_offline_message,
            ChatUiText.modelsErrorRes(
                ChatState(isOffline = true, modelsFailure = ConnectionFailure.Timeout),
            ),
        )
    }

    @Test
    fun `models error keeps the typed reason of a reachable endpoint`() {
        assertEquals(
            R.string.chat_error_server,
            ChatUiText.modelsErrorRes(
                ChatState(isOffline = false, modelsFailure = ConnectionFailure.ServerError(500)),
            ),
        )
    }

    @Test
    fun `empty state is true without an active conversation`() {
        assertTrue(ChatUiText.isEmpty(ChatState(isInitialLoading = false)))
    }

    @Test
    fun `empty state is true for a conversation without messages`() {
        val id = ConversationId("empty")
        assertTrue(
            ChatUiText.isEmpty(
                ChatState(
                    isInitialLoading = false,
                    conversations = listOf(ConversationUi(id = id)),
                    activeConversationId = id,
                ),
            ),
        )
    }

    @Test
    fun `empty state is false as soon as the conversation holds a message`() {
        val id = ConversationId("content")
        assertFalse(
            ChatUiText.isEmpty(
                ChatState(
                    isInitialLoading = false,
                    conversations = listOf(
                        ConversationUi(id = id, messages = listOf(message(role = ChatRole.USER))),
                    ),
                    activeConversationId = id,
                ),
            ),
        )
    }

    @Test
    fun `empty state follows the active conversation only`() {
        val activeId = ConversationId("active")
        val otherId = ConversationId("other")
        assertTrue(
            ChatUiText.isEmpty(
                ChatState(
                    isInitialLoading = false,
                    conversations = listOf(
                        ConversationUi(id = otherId, messages = listOf(message(ChatRole.USER))),
                        ConversationUi(id = activeId),
                    ),
                    activeConversationId = activeId,
                ),
            ),
        )
    }

    @Test
    fun `message body is null for a plain answer`() {
        assertNull(ChatUiText.messageBodyRes(message(role = ChatRole.ASSISTANT, text = "Hello")))
    }

    @Test
    fun `message body is the typing placeholder of an empty stream`() {
        assertEquals(
            R.string.chat_message_typing,
            ChatUiText.messageBodyRes(
                message(role = ChatRole.ASSISTANT, isStreaming = true),
            ),
        )
    }

    @Test
    fun `message body keeps the streamed text while tokens arrive`() {
        assertNull(
            ChatUiText.messageBodyRes(
                message(role = ChatRole.ASSISTANT, text = "Partial", isStreaming = true),
            ),
        )
    }

    @Test
    fun `message body carries the typed failure of a failed answer`() {
        assertEquals(
            R.string.chat_error_rate_limited,
            ChatUiText.messageBodyRes(
                message(role = ChatRole.ASSISTANT, failure = ConnectionFailure.RateLimited),
            ),
        )
    }

    @Test
    fun `message captions are empty for a settled answer`() {
        assertEquals(
            emptyList<Int>(),
            ChatUiText.messageCaptions(message(role = ChatRole.ASSISTANT, text = "Done")),
        )
    }

    @Test
    fun `message captions report a stopped generation`() {
        assertEquals(
            listOf(R.string.chat_message_stopped),
            ChatUiText.messageCaptions(
                message(role = ChatRole.ASSISTANT, text = "Part", stopped = true),
            ),
        )
    }

    @Test
    fun `message captions report a truncated answer`() {
        assertEquals(
            listOf(R.string.chat_message_truncated),
            ChatUiText.messageCaptions(
                message(role = ChatRole.ASSISTANT, text = "Part", isTruncated = true),
            ),
        )
    }

    @Test
    fun `message captions keep the fixed order when both apply`() {
        assertEquals(
            listOf(R.string.chat_message_stopped, R.string.chat_message_truncated),
            ChatUiText.messageCaptions(
                message(
                    role = ChatRole.ASSISTANT,
                    text = "Part",
                    stopped = true,
                    isTruncated = true,
                ),
            ),
        )
    }

    private fun message(
        role: ChatRole,
        text: String = "",
        isStreaming: Boolean = false,
        isTruncated: Boolean = false,
        stopped: Boolean = false,
        failure: ConnectionFailure? = null,
    ) = ChatMessageUi(
        id = "message",
        role = role,
        text = text,
        createdAtEpochMs = NOW_EPOCH_MS,
        isStreaming = isStreaming,
        isTruncated = isTruncated,
        stopped = stopped,
        failure = failure,
    )

    private companion object {
        const val NOW_EPOCH_MS = 1_700_000_000_000L
    }
}
