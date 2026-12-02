package com.homelab.feature.dashboard.presentation

import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.domain.DashboardRepository
import com.homelab.feature.dashboard.domain.DashboardSnapshot
import com.homelab.feature.dashboard.domain.ServiceHealth
import com.homelab.feature.dashboard.domain.ServiceReadiness
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory stand-in of the repository: every [loadSnapshot] answers the current
 * [liteLlmReadiness]/[adGuardReadiness] pair and records how many calls were made, so the
 * polling loop and the "one poll in flight" rule are observable in tests.
 */
class FakeDashboardRepository(
    initialDemoMode: Boolean = true,
    initialConfigured: Set<ServiceKind> = ServiceKind.entries.toSet(),
) : DashboardRepository {

    private val demoFlow = MutableStateFlow(initialDemoMode)
    private val configuredFlow = MutableStateFlow(initialConfigured)

    var liteLlmReadiness: ServiceReadiness = ServiceReadiness.READY
    var adGuardReadiness: ServiceReadiness = ServiceReadiness.READY
    var liteLlmFailure: ConnectionFailure? = null
    var offline: Boolean = false

    /** Virtual pause of a snapshot: lets a test observe the "poll in flight" window. */
    var responseDelayMs: Long = 0L

    var loadCalls: Int = 0
        private set
    var maxConcurrentLoads: Int = 0
        private set

    private var inFlight = 0

    override val demoMode: Flow<Boolean> = demoFlow

    override val configuredServices: Flow<Set<ServiceKind>> = configuredFlow

    override suspend fun loadSnapshot(): DashboardSnapshot {
        loadCalls++
        inFlight++
        maxConcurrentLoads = maxOf(maxConcurrentLoads, inFlight)
        try {
            if (responseDelayMs > 0L) delay(responseDelayMs)
            return snapshot(loadCalls)
        } finally {
            inFlight--
        }
    }

    fun setDemoMode(enabled: Boolean) {
        demoFlow.value = enabled
    }

    fun setConfigured(kinds: Set<ServiceKind>) {
        configuredFlow.value = kinds
    }

    private fun snapshot(index: Int): DashboardSnapshot = DashboardSnapshot(
        capturedAtEpochMs = CAPTURED_BASE + index,
        services = listOf(
            ServiceHealth(
                kind = ServiceKind.LITELLM,
                readiness = liteLlmReadiness,
                latencyMs = LITELLM_LATENCY_MS,
                failure = liteLlmFailure,
            ),
            ServiceHealth(
                kind = ServiceKind.ADGUARD_HOME,
                readiness = adGuardReadiness,
                latencyMs = ADGUARD_LATENCY_MS,
                version = ADGUARD_VERSION,
                protectionEnabled = true,
            ),
        ),
        isOffline = offline,
    )

    companion object {
        const val CAPTURED_BASE = 1_699_999_999_000L
        const val LITELLM_LATENCY_MS = 12L
        const val ADGUARD_LATENCY_MS = 34L
        const val ADGUARD_VERSION = "0.107.0"
    }
}
