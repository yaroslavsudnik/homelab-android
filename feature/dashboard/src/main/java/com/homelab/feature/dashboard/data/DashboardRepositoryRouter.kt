package com.homelab.feature.dashboard.data

import com.homelab.core.common.demo.DemoAwareRepository
import com.homelab.core.common.demo.DemoModeGate
import com.homelab.core.model.ServiceKind
import com.homelab.feature.dashboard.data.di.DemoImpl
import com.homelab.feature.dashboard.data.di.RealImpl
import com.homelab.feature.dashboard.domain.DashboardRepository
import com.homelab.feature.dashboard.domain.DashboardSnapshot
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * The only [DashboardRepository] the DI graph exposes. Flipping Demo Mode in runtime switches
 * the source without recreating the ViewModel: flows are re-subscribed with `flatMapLatest`
 * and suspend calls pick the implementation at call time.
 */
@Singleton
class DashboardRepositoryRouter @Inject constructor(
    gate: DemoModeGate,
    @RealImpl real: DashboardRepository,
    @DemoImpl demo: DashboardRepository,
) : DashboardRepository {

    private val delegate = DemoAwareRepository(gate, real = real, demo = demo)

    override val demoMode: Flow<Boolean> = gate.isDemo

    override val configuredServices: Flow<Set<ServiceKind>> =
        delegate.observe { it.configuredServices }

    override suspend fun loadSnapshot(): DashboardSnapshot = delegate.call { it.loadSnapshot() }
}
