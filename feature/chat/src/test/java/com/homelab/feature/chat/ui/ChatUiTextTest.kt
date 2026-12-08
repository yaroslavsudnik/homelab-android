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
    fun `failure res falls back to the unknown reason without a failure`() {
        assertEquals(R.string.chat_error_unknown, ChatUiText.failureRes(null))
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
    fun `failure code arg is null without a status`() {
        assertNull(ChatUiText.failureCodeArg(null))
        assertNull(ChatUiText.failureCodeArg(ConnectionFailure.Timeout))
        assertNull(ChatUiText.failureCodeArg(ConnectionFailure.Unauthorized))
    }

    @Test
    fun `failure code arg carries the http status of the answer`() {
        assertEquals(503, ChatUiText.failureCodeArg(ConnectionFailure.ServerError(503)))
        assertEquals(418, ChatUiText.failureCodeArg(ConnectionFailure.Unknown(418)))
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
    fun `send is disabled without a model`() {
        assertFalse(ChatUiText.canSend(ChatState(isInitialLoading = false, prompt = "hello")))
    }

    @Test
    fun `send is disabled for a blank prompt`() {
        assertFalse(
            ChatUiText.canSend(
                ChatState(isInitialLoading = false, selectedModel = "gpt-4o-mini", prompt = "   "),
            ),
        )
    }

    @Test
    fun `send is disabled for an empty prompt`() {
        assertFalse(
            ChatUiText.canSend(
                ChatState(isInitialLoading = false, selectedModel = "gpt-4o-mini", prompt = ""),
            ),
        )
    }

    @Test
    fun `send is disabled while a stream is running`() {
        val id = ConversationId("busy")
        assertFalse(
            ChatUiText.canSend(
                ChatState(
                    isInitialLoading = false,
                    conversations = listOf(ConversationUi(id = id)),
                    activeConversationId = id,
                    activeStreamConversationId = id,
                    selectedModel = "gpt-4o-mini",
                    prompt = "hello",
                ),
            ),
        )
    }

    @Test
    fun `send is enabled for a ready idle chat`() {
        assertTrue(
            ChatUiText.canSend(
                ChatState(isInitialLoading = false, selectedModel = "gpt-4o-mini", prompt = "hi"),
            ),
        )
    }

    @Test
    fun `stream is not elsewhere while the chat is idle`() {
        assertFalse(ChatUiText.isStreamingElsewhere(ChatState(isInitialLoading = false)))
    }

    @Test
    fun `stream is not elsewhere when the visible conversation owns it`() {
        val id = ConversationId("owner")
        assertFalse(
            ChatUiText.isStreamingElsewhere(
                ChatState(
                    isInitialLoading = false,
                    conversations = listOf(ConversationUi(id = id)),
                    activeConversationId = id,
                    activeStreamConversationId = id,
                ),
            ),
        )
    }

    @Test
    fun `stream is elsewhere when another conversation owns it`() {
        val activeId = ConversationId("active")
        val ownerId = ConversationId("owner")
        assertTrue(
            ChatUiText.isStreamingElsewhere(
                ChatState(
                    isInitialLoading = false,
                    conversations = listOf(
                        ConversationUi(id = activeId),
                        ConversationUi(id = ownerId),
                    ),
                    activeConversationId = activeId,
                    activeStreamConversationId = ownerId,
                ),
            ),
        )
    }

    @Test
    fun `notice is null for a settled answer`() {
        assertNull(ChatUiText.noticeRes(message(role = ChatRole.ASSISTANT, text = "Done")))
    }

    @Test
    fun `notice reports a stopped generation`() {
        assertEquals(
            R.string.chat_message_stopped,
            ChatUiText.noticeRes(message(role = ChatRole.ASSISTANT, text = "Part", stopped = true)),
        )
    }

    @Test
    fun `notice reports a truncated answer`() {
        assertEquals(
            R.string.chat_message_truncated,
            ChatUiText.noticeRes(
                message(role = ChatRole.ASSISTANT, text = "Part", isTruncated = true),
            ),
        )
    }

    @Test
    fun `notice keeps the stopped caption when both apply`() {
        assertEquals(
            R.string.chat_message_stopped,
            ChatUiText.noticeRes(
                message(
                    role = ChatRole.ASSISTANT,
                    text = "Part",
                    stopped = true,
                    isTruncated = true,
                ),
            ),
        )
    }

    @Test
    fun `empty state offers exactly three suggestions`() {
        assertEquals(
            listOf(
                R.string.chat_suggestion_status,
                R.string.chat_suggestion_adguard,
                R.string.chat_suggestion_restart,
            ),
            ChatUiText.suggestionRes(),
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
