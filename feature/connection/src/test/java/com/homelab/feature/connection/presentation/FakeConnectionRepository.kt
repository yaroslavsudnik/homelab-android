package com.homelab.feature.connection.presentation

import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import com.homelab.feature.connection.domain.ConnectionRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.yield

/**
 * In-memory stand-in of the repository: demo checks always answer [demoResult], real ones
 * answer [realResult], so a Demo/Real switch is visible through [testConnection].
 */
class FakeConnectionRepository(
    initialDemoMode: Boolean = true,
    initialSettings: ConnectionSettings = ConnectionSettings(demoModeEnabled = initialDemoMode),
) : ConnectionRepository {

    private val demoFlow = MutableStateFlow(initialDemoMode)
    private val settingsFlow = MutableStateFlow(initialSettings)

    var demoResult: ConnectionTestResult = ConnectionTestResult.Success(DEMO_LATENCY_MS)
    var realResult: ConnectionTestResult =
        ConnectionTestResult.Failure(ConnectionFailure.Unauthorized)

    /** Virtual pause of a check: lets a test observe the intermediate `Checking` state. */
    var responseDelayMs: Long = 0L

    val savedServices = mutableListOf<SavedService>()
    val savedSecrets = mutableListOf<Pair<ServiceKind, String>>()
    val testedServices = mutableListOf<ServiceKind>()
    val testedDrafts = mutableListOf<String?>()
    val clearedServices = mutableListOf<ServiceKind>()
    val demoModeCalls = mutableListOf<Boolean>()

    override val demoMode: Flow<Boolean> = demoFlow

    override fun observeSettings(): Flow<ConnectionSettings> = settingsFlow

    override suspend fun saveService(kind: ServiceKind, baseUrl: String, username: String) {
        savedServices += SavedService(kind, baseUrl, username)
        settingsFlow.update { settings ->
            settings.withService(kind) { it.copy(baseUrl = baseUrl, username = username) }
        }
    }

    override suspend fun saveSecret(kind: ServiceKind, secret: String) {
        savedSecrets += kind to secret
        settingsFlow.update { settings -> settings.withService(kind) { it.copy(hasSecret = true) } }
    }

    override suspend fun clearService(kind: ServiceKind) {
        clearedServices += kind
        settingsFlow.update { settings ->
            settings.copy(services = settings.services + (kind to ServiceSettings(kind)))
        }
    }

    override suspend fun testConnection(
        kind: ServiceKind,
        draftUrl: String,
        draftSecret: String?,
    ): ConnectionTestResult {
        testedServices += kind
        testedDrafts += draftSecret
        if (responseDelayMs > 0L) delay(responseDelayMs) else yield()
        return if (demoFlow.value) demoResult else realResult
    }

    override suspend fun setDemoMode(enabled: Boolean) {
        demoModeCalls += enabled
        demoFlow.value = enabled
        settingsFlow.update { settings -> settings.copy(demoModeEnabled = enabled) }
    }

    fun storedService(kind: ServiceKind): ServiceSettings =
        settingsFlow.value.services[kind] ?: ServiceSettings(kind)

    private fun ConnectionSettings.withService(
        kind: ServiceKind,
        transform: (ServiceSettings) -> ServiceSettings,
    ): ConnectionSettings = copy(
        services = services + (kind to transform(services[kind] ?: ServiceSettings(kind))),
    )

    data class SavedService(
        val kind: ServiceKind,
        val baseUrl: String,
        val username: String,
    )

    companion object {
        const val DEMO_LATENCY_MS = 800L
    }
}
