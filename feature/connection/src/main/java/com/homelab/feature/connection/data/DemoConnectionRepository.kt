package com.homelab.feature.connection.data

import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import com.homelab.feature.connection.domain.ConnectionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

/**
 * Demo mode: never touches the network. Settings are still persisted for real, so the user
 * can prepare a live configuration while the demo is on.
 */
@Singleton
class DemoConnectionRepository @Inject constructor(
    private val settings: SettingsRepository,
) : ConnectionRepository {

    override val demoMode: Flow<Boolean> = settings.demoMode

    override fun observeSettings(): Flow<ConnectionSettings> = settings.connectionSettings

    override suspend fun saveService(kind: ServiceKind, baseUrl: String, username: String) {
        settings.saveService(kind, baseUrl, username)
    }

    override suspend fun saveSecret(kind: ServiceKind, secret: String) {
        settings.saveSecret(kind, secret)
    }

    override suspend fun clearService(kind: ServiceKind) {
        settings.clearService(kind)
    }

    override suspend fun testConnection(
        kind: ServiceKind,
        draftUrl: String,
        draftSecret: String?,
    ): ConnectionTestResult {
        delay(ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS)
        return ConnectionTestResult.Success(latencyMs = ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS)
    }

    override suspend fun setDemoMode(enabled: Boolean) {
        settings.setDemoMode(enabled)
    }
}
