package com.homelab.feature.dashboard.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.domain.DashboardRepository
import com.homelab.feature.dashboard.domain.DashboardSnapshot
import com.homelab.feature.dashboard.domain.ServiceHealth
import com.homelab.feature.dashboard.domain.ServiceReadiness
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.viewmodel.container

/**
 * Unidirectional data flow of the dashboard. Polling is a lifecycle concern, not a user intent:
 * [onStart]/[onStop] are idempotent hooks driven by `ON_START`/`ON_STOP` of the route, while
 * [onIntent] stays the only path for user actions.
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: DashboardRepository,
    private val dispatchers: DispatcherProvider,
    private val clock: Clock,
) : ViewModel(), ContainerHost<DashboardState, DashboardSideEffect> {

    override val container =
        container<DashboardState, DashboardSideEffect>(DashboardState())

    private var pollingJob: Job? = null

    /** Guards "one poll in flight": a tick and a manual refresh never probe in parallel. */
    private val refreshMutex = Mutex()

    @Volatile
    private var configuredKinds: Set<ServiceKind> = emptySet()

    init {
        viewModelScope.launch(dispatchers.default) {
            repository.demoMode.collect { enabled ->
                val changed = container.stateFlow.value.demoMode != enabled
                intent { reduce { state.copy(demoMode = enabled) } }
                // The router re-subscribes to the new source; refresh it right away so the
                // screen never shows demo data after the mode has been flipped.
                if (changed && pollingJob?.isActive == true) refresh(showChecking = false)
            }
        }
        viewModelScope.launch(dispatchers.default) {
            repository.configuredServices.collect { configured ->
                configuredKinds = configured
                intent { reduce { state.withConfigured(configured) } }
            }
        }
    }

    /** Lifecycle hook of `ON_START`: refresh-on-resume plus the polling tick. Idempotent. */
    fun onStart() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch(dispatchers.default) {
            val capturedAt = container.stateFlow.value.capturedAtEpochMs
            val isStale = capturedAt == null ||
                clock.millis() - capturedAt >= DashboardLimits.REFRESH_ON_RESUME_MAX_AGE_MS
            if (isStale) refresh(showChecking = true)
            while (isActive) {
                delay(DashboardLimits.POLL_INTERVAL_MS)
                refresh(showChecking = false)
            }
        }
    }

    /** Lifecycle hook of `ON_STOP`: leaves no polling coroutine behind. Idempotent. */
    fun onStop() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun onIntent(intent: DashboardIntent) {
        when (intent) {
            DashboardIntent.Refresh -> viewModelScope.launch(dispatchers.default) {
                refresh(showChecking = true)
            }

            DashboardIntent.OpenConfigureConnection -> this.intent {
                postSideEffect(DashboardSideEffect.NavigateToConnection())
            }

            is DashboardIntent.OpenConnection -> this.intent {
                postSideEffect(DashboardSideEffect.NavigateToConnection(intent.kind))
            }
        }
    }

    private suspend fun refresh(showChecking: Boolean) {
        if (!refreshMutex.tryLock()) return
        try {
            intent {
                reduce {
                    state.copy(
                        isRefreshing = true,
                        cards = if (showChecking) state.cards.markChecking() else state.cards,
                    )
                }
            }
            val snapshot = repository.loadSnapshot()
            intent {
                val wasOffline = state.isOffline
                reduce { state.withSnapshot(snapshot) }
                // Exactly one snackbar per transition into offline, not one per tick.
                if (snapshot.isOffline && !wasOffline) {
                    postSideEffect(DashboardSideEffect.ShowOfflineMessage)
                }
            }
        } finally {
            refreshMutex.unlock()
        }
    }

    private fun DashboardState.withSnapshot(snapshot: DashboardSnapshot): DashboardState = copy(
        isInitialLoading = false,
        isRefreshing = false,
        isOffline = snapshot.isOffline,
        capturedAtEpochMs = snapshot.capturedAtEpochMs,
        cards = snapshot.services
            .take(DashboardLimits.MAX_SERVICE_CARDS)
            .map { it.toCard() },
    )

    private fun ServiceHealth.toCard(): ServiceCardUi = ServiceCardUi(
        kind = kind,
        configured = kind in configuredKinds,
        status = if (kind in configuredKinds) readiness.toStatus() else ServiceStatusUi.Idle,
        latencyMs = latencyMs,
        failure = failure,
        version = version,
        protectionEnabled = protectionEnabled,
        keyVerifiedAtEpochMs = keyVerifiedAtEpochMs,
    )

    private fun ServiceReadiness.toStatus(): ServiceStatusUi = when (this) {
        ServiceReadiness.READY -> ServiceStatusUi.Connected
        ServiceReadiness.DEGRADED -> ServiceStatusUi.Degraded
        ServiceReadiness.ERROR -> ServiceStatusUi.Error
        ServiceReadiness.UNKNOWN -> ServiceStatusUi.Idle
    }

    private fun DashboardState.withConfigured(configured: Set<ServiceKind>): DashboardState =
        copy(
            cards = cards.map { card ->
                val isConfigured = card.kind in configured
                card.copy(
                    configured = isConfigured,
                    status = if (isConfigured) card.status else ServiceStatusUi.Idle,
                )
            },
        )

    /**
     * A background tick keeps a connected card as is (no chip flicker), while the first load
     * and a manual refresh show `Checking`.
     */
    private fun List<ServiceCardUi>.markChecking(): List<ServiceCardUi> = map { card ->
        if (card.configured && card.status != ServiceStatusUi.Connected) {
            card.copy(status = ServiceStatusUi.Checking)
        } else {
            card
        }
    }
}
