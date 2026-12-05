package com.homelab.feature.chat.presentation

import androidx.annotation.StringRes

/** One-off events of the chat screen. */
sealed interface ChatSideEffect {

    /** Opens the connection settings for LiteLLM. */
    data object NavigateToConnection : ChatSideEffect

    /** Shown once per transition into offline, not on every tick. */
    data object ShowOfflineMessage : ChatSideEffect

    /** A prompt was ignored because another conversation owns the only stream. */
    data object ShowStreamBusy : ChatSideEffect

    /** One-off text message such as the conversation limit. */
    data class ShowMessage(
        @StringRes val id: Int,
        val args: List<String> = emptyList(),
    ) : ChatSideEffect
}
