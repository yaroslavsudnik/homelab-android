package com.homelab.feature.connection.presentation

import androidx.compose.runtime.Immutable
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlValidation

/**
 * Single state of the Connection screen. The four base states of the screen are:
 * - initial loading: [isInitialLoading] is `true` until the persisted settings are read;
 * - empty: both services have no URL yet ([isEmpty]);
 * - content: at least one service is configured;
 * - error: a service is in [ServiceStatusUi.Error] and carries its own failure.
 */
@Immutable
data class ConnectionState(
    val demoMode: Boolean = true,
    val isInitialLoading: Boolean = true,
    val liteLlm: ServiceUiState = ServiceUiState(ServiceKind.LITELLM),
    val adGuard: ServiceUiState = ServiceUiState(ServiceKind.ADGUARD_HOME),
) {
    /** `true` when neither service has a URL: a legal state, not an error. */
    val isEmpty: Boolean
        get() = !isInitialLoading && liteLlm.baseUrl.isBlank() && adGuard.baseUrl.isBlank()

    fun service(kind: ServiceKind): ServiceUiState = when (kind) {
        ServiceKind.LITELLM -> liteLlm
        ServiceKind.ADGUARD_HOME -> adGuard
    }

    fun withService(
        kind: ServiceKind,
        transform: (ServiceUiState) -> ServiceUiState,
    ): ConnectionState = when (kind) {
        ServiceKind.LITELLM -> copy(liteLlm = transform(liteLlm))
        ServiceKind.ADGUARD_HOME -> copy(adGuard = transform(adGuard))
    }
}

/** Status chip of a single service card. */
@Immutable
sealed interface ServiceStatusUi {
    data object Idle : ServiceStatusUi

    data object Checking : ServiceStatusUi

    data object Connected : ServiceStatusUi

    data object Error : ServiceStatusUi
}

/**
 * Independent state of one service. [secretDraft] lives here only while the user types:
 * it is cleared after a successful save/check and never written to logs — see [toString].
 */
@Immutable
data class ServiceUiState(
    val kind: ServiceKind,
    val baseUrl: String = "",
    val username: String = "",
    val secretDraft: String = "",
    val hasStoredSecret: Boolean = false,
    val urlValidation: UrlValidation = UrlValidation.Idle,
    val status: ServiceStatusUi = ServiceStatusUi.Idle,
    val isSecretVisible: Boolean = false,
    val lastVerifiedAtEpochMs: Long? = null,
    val latencyMs: Long? = null,
    val failure: ConnectionFailure? = null,
) {
    /** Masks the draft so the secret cannot leak into logs: only the last visible chars survive. */
    override fun toString(): String =
        "ServiceUiState(kind=$kind, baseUrl=$baseUrl, username=$username, " +
            "secretDraft=${maskSecret(secretDraft)}, hasStoredSecret=$hasStoredSecret, " +
            "urlValidation=$urlValidation, status=$status, isSecretVisible=$isSecretVisible, " +
            "lastVerifiedAtEpochMs=$lastVerifiedAtEpochMs, latencyMs=$latencyMs, failure=$failure)"

    private fun maskSecret(secret: String): String = if (secret.isEmpty()) {
        ""
    } else {
        SECRET_MASK + secret.takeLast(ConnectionLimits.API_KEY_MASK_VISIBLE_CHARS)
    }

    companion object {
        private const val SECRET_MASK = "••••"
    }
}
