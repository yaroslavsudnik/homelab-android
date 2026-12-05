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

    /** `true` when the visible conversation has no messages yet: the screen shows the hint. */
    fun isEmpty(state: ChatState): Boolean =
        state.activeConversation?.messages.isNullOrEmpty()

    /**
     * Reason of a failed model load; `null` while the list is fine. Network and timeout failures
     * collapse into the offline message, because the endpoint itself is unreachable.
     */
    @StringRes
    fun modelsErrorRes(state: ChatState): Int? {
        val failure = state.modelsFailure ?: return null
        return if (state.isOffline) R.string.chat_offline_message else failureRes(failure)
    }

    /** Typed reason of a failed connection; `null` when there is no failure. */
    @StringRes
    fun failureRes(failure: ConnectionFailure?): Int? = when (failure) {
        null -> null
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

    /**
     * Body of a bubble that is not plain text: the typing placeholder of a stream or the reason
     * of a failed answer. `null` when the bubble renders [ChatMessageUi.text] itself.
     */
    @StringRes
    fun messageBodyRes(message: ChatMessageUi): Int? = when {
        message.isStreaming && message.text.isEmpty() -> R.string.chat_message_typing
        message.failure != null -> failureRes(message.failure) ?: R.string.chat_message_failed
        else -> null
    }

    /**
     * Captions below the answer: a stopped generation and/or a truncated answer. Both may be
     * present at once, so the order is fixed: stopped first.
     */
    @StringRes
    fun messageCaptions(message: ChatMessageUi): List<Int> = buildList {
        if (message.stopped) add(R.string.chat_message_stopped)
        if (message.isTruncated) add(R.string.chat_message_truncated)
    }
}
