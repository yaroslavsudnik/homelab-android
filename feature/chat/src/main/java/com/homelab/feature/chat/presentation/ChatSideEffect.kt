package com.homelab.feature.chat.presentation

import com.homelab.core.model.ConnectionFailure

/** One-off events of the chat screen. */
sealed interface ChatSideEffect {

    /** A prompt was ignored because another conversation owns the only stream. */
    data object ShowStreamBusy : ChatSideEffect

    /** A typed failure the screen shows as a message with a retry action. */
    data class ShowError(val failure: ConnectionFailure) : ChatSideEffect
}
