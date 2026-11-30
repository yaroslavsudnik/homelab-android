package com.homelab.feature.connection.presentation

import androidx.annotation.StringRes

/** One-off events of the Connection screen. */
sealed interface ConnectionSideEffect {
    data class ShowMessage(
        @StringRes val id: Int,
        val args: List<String> = emptyList(),
    ) : ConnectionSideEffect

    data object NavigateToDashboard : ConnectionSideEffect
}
