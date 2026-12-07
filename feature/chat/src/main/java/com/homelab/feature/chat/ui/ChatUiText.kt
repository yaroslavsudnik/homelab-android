package com.homelab.feature.chat.ui

import androidx.annotation.StringRes
import com.homelab.core.model.ConnectionFailure
import com.homelab.feature.chat.R
import com.homelab.feature.chat.presentation.ChatMessageUi
import com.homelab.feature.chat.presentation.ChatState

/**
 * Pure mapping of the chat state to string resources: the screen and the bubbles stay free of
 * literals and the mapping is unit-testable without a Compose runtime.
 */
internal object ChatUiText {

    /** `true` when the visible conversation has no messages yet: the screen shows the hints. */
    fun isEmpty(state: ChatState): Boolean =
        state.activeConversation?.messages.isNullOrEmpty()

    /** `true` only when a model is selected, the chat is idle and the prompt is not blank. */
    fun canSend(state: ChatState): Boolean =
        state.selectedModel != null && !state.isStreaming && state.prompt.isNotBlank()

    /** `true` when the only stream belongs to another conversation, not to the visible one. */
    fun isStreamingElsewhere(state: ChatState): Boolean {
        val owner = state.activeStreamConversationId ?: return false
        return owner != state.activeConversationId
    }

    /**
     * Typed reason of a failed call. A missing failure falls back to the generic unknown reason,
     * because the contract keeps this mapping non-nullable.
     */
    @StringRes
    fun failureRes(failure: ConnectionFailure?): Int = when (failure) {
        null -> R.string.chat_error_unknown
        is ConnectionFailure.InvalidUrl -> R.string.chat_error_invalid_url
        ConnectionFailure.MissingCredentials -> R.string.chat_error_missing_credentials
        ConnectionFailure.Unauthorized -> R.string.chat_error_unauthorized
        ConnectionFailure.Forbidden -> R.string.chat_error_forbidden
        ConnectionFailure.NotFound -> R.string.chat_error_not_found
        ConnectionFailure.RateLimited -> R.string.chat_error_rate_limited
        is ConnectionFailure.ServerError -> R.string.chat_error_server
        ConnectionFailure.Timeout -> R.string.chat_error_timeout
        ConnectionFailure.Network -> R.string.chat_error_network
        is ConnectionFailure.Unknown -> R.string.chat_error_unknown
    }

    /** HTTP status of the failure when the endpoint answered with one, otherwise `null`. */
    fun failureCodeArg(failure: ConnectionFailure?): Int? = when (failure) {
        is ConnectionFailure.ServerError -> failure.code
        is ConnectionFailure.Unknown -> failure.code
        else -> null
    }

    /**
     * Single caption below an answer: a stopped generation wins over a truncated answer, so the
     * order stays fixed when both apply.
     */
    @StringRes
    fun noticeRes(message: ChatMessageUi): Int? = when {
        message.stopped -> R.string.chat_message_stopped
        message.isTruncated -> R.string.chat_message_truncated
        else -> null
    }

    /** The three prompts offered by the empty state. */
    @StringRes
    fun suggestionRes(): List<Int> = listOf(
        R.string.chat_suggestion_status,
        R.string.chat_suggestion_adguard,
        R.string.chat_suggestion_restart,
    )
}
