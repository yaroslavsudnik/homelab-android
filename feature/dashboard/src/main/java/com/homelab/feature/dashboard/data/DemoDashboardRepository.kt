package com.homelab.feature.dashboard.data

import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.domain.DashboardRepository
import com.homelab.feature.dashboard.domain.DashboardSnapshot
import com.homelab.feature.dashboard.domain.ServiceHealth
import com.homelab.feature.dashboard.domain.ServiceReadiness
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Demo mode: never touches the network. Answers a fake success for both services after
 * `DEMO_MODE_ARTIFICIAL_DELAY_MS`, so the dashboard is fully usable right after a fresh clone.
 */
@Singleton
class DemoDashboardRepository @Inject constructor(
    private val settings: SettingsRepository,
) : DashboardRepository {

    override val demoMode: Flow<Boolean> = settings.demoMode

    override val configuredServices: Flow<Set<ServiceKind>> = flowOf(ServiceKind.entries.toSet())

    override suspend fun loadSnapshot(): DashboardSnapshot {
        delay(ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS)
        return DashboardSnapshot(
            capturedAtEpochMs = System.currentTimeMillis(),
            services = ServiceKind.entries.map { kind ->
                ServiceHealth(
                    kind = kind,
                    readiness = ServiceReadiness.READY,
                    latencyMs = ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS,
                    version = DEMO_VERSION,
                    protectionEnabled = true,
                )
            },
        )
    }

    companion object {
        const val DEMO_VERSION = "demo"
    }
}
