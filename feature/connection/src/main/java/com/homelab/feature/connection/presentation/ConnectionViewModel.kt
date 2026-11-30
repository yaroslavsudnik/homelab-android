package com.homelab.feature.connection.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.HttpsUrlValidator
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlInvalidReason
import com.homelab.core.model.UrlValidation
import com.homelab.feature.connection.R
import com.homelab.feature.connection.domain.ConnectionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.viewmodel.container

/**
 * Unidirectional data flow of the Connection screen. All the work with the repository goes
 * through [ConnectionRepository], so the Demo/Real switch stays invisible for this class.
 */
@HiltViewModel
class ConnectionViewModel @Inject constructor(
    private val repository: ConnectionRepository,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock,
) : ViewModel(), ContainerHost<ConnectionState, ConnectionSideEffect> {

    override val container =
        container<ConnectionState, ConnectionSideEffect>(ConnectionState())

    /**
     * URL keystrokes of both services. The field text is updated immediately, while the
     * https-only validation runs only after [URL_DEBOUNCE_MILLIS] of silence.
     */
    private val urlInputs = MutableSharedFlow<UrlInput>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Last values read from the persisted settings: they must not overwrite the user's typing. */
    private val persisted = mutableMapOf<ServiceKind, ServiceSettings>()

    init {
        viewModelScope.launch(dispatchers.default) {
            repository.observeSettings().collect(::applySettings)
        }
        viewModelScope.launch(dispatchers.default) {
            repository.demoMode.collect { enabled ->
                intent { reduce { state.copy(demoMode = enabled) } }
            }
        }
        viewModelScope.launch(dispatchers.default) { observeUrlInputs() }
    }

    fun onIntent(intent: ConnectionIntent) {
        when (intent) {
            is ConnectionIntent.UrlChanged -> onUrlChanged(intent.kind, intent.value)
            is ConnectionIntent.UsernameChanged -> onUsernameChanged(intent.kind, intent.value)
            is ConnectionIntent.SecretChanged -> onSecretChanged(intent.kind, intent.value)
            is ConnectionIntent.ToggleSecretVisibility -> onToggleSecretVisibility(intent.kind)
            is ConnectionIntent.Save -> onSave(intent.kind)
            is ConnectionIntent.TestConnection -> onTestConnection(intent.kind)
            is ConnectionIntent.ClearService -> onClearService(intent.kind)
            ConnectionIntent.ToggleDemoMode -> onToggleDemoMode()
            ConnectionIntent.ContinueToDashboard -> onContinueToDashboard()
        }
    }

    @OptIn(FlowPreview::class)
    private suspend fun observeUrlInputs() {
        urlInputs
            .debounce(URL_DEBOUNCE_MILLIS)
            .collect { input ->
                intent {
                    reduce {
                        state.withService(input.kind) { service ->
                            service.copy(urlValidation = validateUrlInput(input.value))
                        }
                    }
                }
            }
    }

    private fun applySettings(settings: ConnectionSettings) {
        val previous = persisted.toMap()
        settings.services.forEach { (kind, stored) -> persisted[kind] = stored }
        intent { reduce { state.mergeSettings(settings, previous) } }
    }

    private fun onUrlChanged(kind: ServiceKind, value: String) {
        intent {
            reduce {
                state.withService(kind) { service ->
                    service.copy(
                        baseUrl = value,
                        urlValidation = UrlValidation.Idle,
                        status = if (service.status == ServiceStatusUi.Checking) {
                            ServiceStatusUi.Checking
                        } else {
                            ServiceStatusUi.Idle
                        },
                        latencyMs = null,
                        failure = null,
                    )
                }
            }
        }
        urlInputs.tryEmit(UrlInput(kind, value))
    }

    private fun onUsernameChanged(kind: ServiceKind, value: String) {
        intent {
            reduce { state.withService(kind) { service -> service.copy(username = value) } }
        }
    }

    private fun onSecretChanged(kind: ServiceKind, value: String) {
        intent {
            reduce { state.withService(kind) { service -> service.copy(secretDraft = value) } }
        }
    }

    private fun onToggleSecretVisibility(kind: ServiceKind) {
        intent {
            reduce {
                state.withService(kind) { service ->
                    service.copy(isSecretVisible = !service.isSecretVisible)
                }
            }
        }
    }

    private fun onSave(kind: ServiceKind) {
        intent {
            val service = state.service(kind)
            when (val validation = HttpsUrlValidator.validate(service.baseUrl)) {
                is UrlValidation.Valid -> {
                    val secret = service.secretDraft.takeIf { it.isNotBlank() }
                    attempt {
                        repository.saveService(kind, validation.normalized, service.username)
                        secret?.let { repository.saveSecret(kind, it) }
                    }.fold(
                        onSuccess = {
                            reduce {
                                state.withService(kind) { current ->
                                    current.copy(
                                        baseUrl = validation.normalized,
                                        urlValidation = validation,
                                        secretDraft = "",
                                        hasStoredSecret = current.hasStoredSecret || secret != null,
                                        failure = null,
                                    )
                                }
                            }
                            postSideEffect(ConnectionSideEffect.ShowMessage(R.string.connection_saved))
                        },
                        onFailure = {
                            postSideEffect(
                                ConnectionSideEffect.ShowMessage(R.string.connection_action_failed),
                            )
                        },
                    )
                }

                else -> reduce {
                    state.withService(kind) { current ->
                        current.copy(
                            urlValidation = validation,
                            status = ServiceStatusUi.Error,
                            failure = validation.toInvalidUrlFailure(),
                            latencyMs = null,
                        )
                    }
                }
            }
        }
    }

    private fun onTestConnection(kind: ServiceKind) {
        intent {
            val service = state.service(kind)
            when (val validation = HttpsUrlValidator.validate(service.baseUrl)) {
                is UrlValidation.Valid -> {
                    reduce {
                        state.withService(kind) { current ->
                            current.copy(
                                urlValidation = validation,
                                status = ServiceStatusUi.Checking,
                                failure = null,
                                latencyMs = null,
                            )
                        }
                    }
                    val draft = service.secretDraft.takeIf { it.isNotBlank() }
                    attempt {
                        repository.testConnection(kind, validation.normalized, draft)
                    }.fold(
                        onSuccess = { result ->
                            reduce {
                                state.withService(kind) { current ->
                                    current.withTestResult(result)
                                }
                            }
                        },
                        onFailure = {
                            reduce {
                                state.withService(kind) { current ->
                                    current.copy(
                                        status = ServiceStatusUi.Error,
                                        failure = ConnectionFailure.Network,
                                        latencyMs = null,
                                    )
                                }
                            }
                        },
                    )
                }

                else -> reduce {
                    state.withService(kind) { current ->
                        current.copy(
                            urlValidation = validation,
                            status = ServiceStatusUi.Error,
                            failure = validation.toInvalidUrlFailure(),
                            latencyMs = null,
                        )
                    }
                }
            }
        }
    }

    private fun ServiceUiState.withTestResult(result: ConnectionTestResult): ServiceUiState =
        when (result) {
            is ConnectionTestResult.Success -> copy(
                status = ServiceStatusUi.Connected,
                failure = null,
                latencyMs = result.latencyMs,
                lastVerifiedAtEpochMs = clock.millis(),
                secretDraft = "",
            )

            is ConnectionTestResult.Failure -> copy(
                status = ServiceStatusUi.Error,
                failure = result.failure,
                latencyMs = null,
                // The invariant is "the draft never outlives a check": the stored secret stays
                // available for a retry, while the typed one must not linger in memory.
                secretDraft = "",
            )
        }

    private fun onClearService(kind: ServiceKind) {
        intent {
            attempt { repository.clearService(kind) }.fold(
                onSuccess = {
                    reduce { state.withService(kind) { ServiceUiState(kind) } }
                    postSideEffect(ConnectionSideEffect.ShowMessage(R.string.connection_cleared))
                },
                onFailure = {
                    postSideEffect(ConnectionSideEffect.ShowMessage(R.string.connection_action_failed))
                },
            )
        }
    }

    private fun onToggleDemoMode() {
        intent {
            val target = !state.demoMode
            attempt { repository.setDemoMode(target) }.onFailure {
                postSideEffect(ConnectionSideEffect.ShowMessage(R.string.connection_action_failed))
            }
        }
    }

    private fun onContinueToDashboard() {
        intent { postSideEffect(ConnectionSideEffect.NavigateToDashboard) }
    }

    /**
     * Merges the persisted settings into the state. The URL/username of a service are taken
     * from storage only while the user has not changed them, so typing survives a settings
     * re-emission (for example after the Demo/Real switch).
     */
    private fun ConnectionState.mergeSettings(
        settings: ConnectionSettings,
        previous: Map<ServiceKind, ServiceSettings>,
    ): ConnectionState {
        var merged = copy(demoMode = settings.demoModeEnabled, isInitialLoading = false)
        ServiceKind.entries.forEach { kind ->
            val stored = settings.services[kind] ?: ServiceSettings(kind)
            val last = previous[kind]
            val urlReplaced = last != null && last.baseUrl != stored.baseUrl
            merged = merged.withService(kind) { service ->
                service.copy(
                    baseUrl = if (service.baseUrl == last?.baseUrl.orEmpty()) {
                        stored.baseUrl
                    } else {
                        service.baseUrl
                    },
                    username = if (service.username == last?.username.orEmpty()) {
                        stored.username
                    } else {
                        service.username
                    },
                    hasStoredSecret = stored.hasSecret,
                    urlValidation = if (service.urlValidation != UrlValidation.Idle) {
                        service.urlValidation
                    } else {
                        validateUrlInput(stored.baseUrl)
                    },
                    lastVerifiedAtEpochMs = if (urlReplaced) {
                        null
                    } else {
                        stored.lastVerifiedAtEpochMs ?: service.lastVerifiedAtEpochMs
                    },
                    status = restoredStatus(service, stored, urlReplaced),
                )
            }
        }
        return merged
    }

    private fun restoredStatus(
        service: ServiceUiState,
        stored: ServiceSettings,
        urlReplaced: Boolean,
    ): ServiceStatusUi = when {
        service.status == ServiceStatusUi.Checking -> ServiceStatusUi.Checking
        service.status == ServiceStatusUi.Error && !urlReplaced -> ServiceStatusUi.Error
        urlReplaced -> ServiceStatusUi.Idle
        service.baseUrl.isBlank() && stored.baseUrl.isBlank() -> ServiceStatusUi.Idle
        service.status == ServiceStatusUi.Connected -> ServiceStatusUi.Connected
        isFreshlyVerified(stored) -> ServiceStatusUi.Connected
        else -> ServiceStatusUi.Idle
    }

    private fun isFreshlyVerified(stored: ServiceSettings): Boolean {
        val verifiedAt = stored.lastVerifiedAtEpochMs ?: return false
        return clock.millis() - verifiedAt < ConnectionLimits.CONNECTION_CHECK_CACHE_TTL_MS
    }

    private fun validateUrlInput(value: String): UrlValidation =
        if (value.isBlank()) UrlValidation.Idle else HttpsUrlValidator.validate(value)

    private fun UrlValidation.toInvalidUrlFailure(): ConnectionFailure =
        ConnectionFailure.InvalidUrl(
            (this as? UrlValidation.Invalid)?.reason ?: UrlInvalidReason.BLANK,
        )

    /**
     * Same contract as `runCatchingCancellable` from `:core:common`: [CancellationException] is
     * always rethrown. The shared helper cannot be used here — it is a `suspend inline` function
     * of a JVM 17 module, and Android libraries of this project are compiled against JVM 11.
     */
    private suspend fun <T> attempt(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            Result.failure(throwable)
        }

    private data class UrlInput(val kind: ServiceKind, val value: String)

    companion object {
        /** Source: `connection-demo-mode.spec.md`, table of limits (`URL_DEBOUNCE_MILLIS`). */
        internal const val URL_DEBOUNCE_MILLIS = 300L
    }
}
