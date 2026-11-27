package com.homelab.feature.connection.data

import com.homelab.core.common.demo.DemoAwareRepository
import com.homelab.core.common.demo.DemoModeGate
import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import com.homelab.feature.connection.data.di.DemoImpl
import com.homelab.feature.connection.data.di.RealImpl
import com.homelab.feature.connection.domain.ConnectionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * The only [ConnectionRepository] the DI graph exposes. Flipping Demo Mode in runtime switches
 * the source without recreating the ViewModel: flows are re-subscribed with `flatMapLatest`
 * and suspend calls pick the implementation at call time.
 */
@Singleton
class ConnectionRepositoryRouter @Inject constructor(
    gate: DemoModeGate,
    @RealImpl real: ConnectionRepository,
    @DemoImpl demo: ConnectionRepository,
) : ConnectionRepository {

    private val delegate = DemoAwareRepository(gate, real = real, demo = demo)

    override val demoMode: Flow<Boolean> = gate.isDemo

    override fun observeSettings(): Flow<ConnectionSettings> =
        delegate.observe { it.observeSettings() }

    override suspend fun saveService(kind: ServiceKind, baseUrl: String, username: String) {
        delegate.call { it.saveService(kind, baseUrl, username) }
    }

    override suspend fun saveSecret(kind: ServiceKind, secret: String) {
        delegate.call { it.saveSecret(kind, secret) }
    }

    override suspend fun clearService(kind: ServiceKind) {
        delegate.call { it.clearService(kind) }
    }

    override suspend fun testConnection(
        kind: ServiceKind,
        draftUrl: String,
        draftSecret: String?,
    ): ConnectionTestResult = delegate.call { it.testConnection(kind, draftUrl, draftSecret) }

    override suspend fun setDemoMode(enabled: Boolean) {
        delegate.call { it.setDemoMode(enabled) }
    }
}
