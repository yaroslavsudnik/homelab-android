package com.homelab.feature.connection.presentation

import com.homelab.core.model.ServiceKind

/** Everything the user can do on the Connection screen. */
sealed interface ConnectionIntent {
    data class UrlChanged(val kind: ServiceKind, val value: String) : ConnectionIntent

    data class UsernameChanged(val kind: ServiceKind, val value: String) : ConnectionIntent

    data class SecretChanged(val kind: ServiceKind, val value: String) : ConnectionIntent

    data class ToggleSecretVisibility(val kind: ServiceKind) : ConnectionIntent

    data class Save(val kind: ServiceKind) : ConnectionIntent

    data class TestConnection(val kind: ServiceKind) : ConnectionIntent

    data class ClearService(val kind: ServiceKind) : ConnectionIntent

    data object ToggleDemoMode : ConnectionIntent

    data object ContinueToDashboard : ConnectionIntent
}
