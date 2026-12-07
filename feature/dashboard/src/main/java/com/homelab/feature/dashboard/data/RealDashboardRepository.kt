package com.homelab.feature.dashboard.data

import com.homelab.core.common.dispatchers.DispatcherProvider
import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.contract.SecretStore
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.DashboardLimits
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.network.readiness.AdGuardStatusProbe
import com.homelab.core.network.readiness.CachedReadiness
import com.homelab.core.network.readiness.DashboardStatusCache
import com.homelab.core.network.readiness.LiteLlmHealthProbe
import com.homelab.core.network.readiness.ReadinessResult
import com.homelab.feature.dashboard.domain.DashboardRepository
import com.homelab.feature.dashboard.domain.DashboardSnapshot
import com.homelab.feature.dashboard.domain.ServiceHealth
import com.homelab.feature.dashboard.domain.ServiceReadiness
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Real mode: the configuration comes from [SettingsRepository], a fresh cache entry is served
 * without any network call, and the remaining services are probed in parallel under
 * `Semaphore(DASHBOARD_MAX_PARALLEL_PROBES)`. The AdGuardHome password is read from
 * [SecretStore] at call time; the LiteLLM probe takes no credentials at all.
 */
@Singleton
class RealDashboardRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val secrets: SecretStore,
    private val healthProbe: LiteLlmHealthProbe,
    private val adGuardProbe: AdGuardStatusProbe,
    private val cache: DashboardStatusCache,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : DashboardRepository {

    override val demoMode: Flow<Boolean> = settings.demoMode

    override val configuredServices: Flow<Set<ServiceKind>> =
        settings.connectionSettings.map { it.configuredKinds() }

    private val probeSemaphore = Semaphore(DashboardLimits.MAX_PARALLEL_PROBES)

    override suspend fun loadSnapshot(): DashboardSnapshot = withContext(dispatchers.io) {
        val connection = settings.connectionSettings.first()
        val configured = connection.configuredKinds()
        val cached = configured.mapNotNull { kind -> cache.get(kind)?.let { kind to it } }.toMap()
        if (configured.isNotEmpty() && cached.size == configured.size) {
            snapshotFromCache(connection, cached)
        } else {
            buildSnapshot(connection, configured, probeAll(connection, configured))
        }
    }

    private suspend fun probeAll(
        connection: ConnectionSettings,
        configured: Set<ServiceKind>,
    ): Map<ServiceKind, ReadinessResult> = coroutineScope {
        configured
            .map { kind ->
                async { kind to probeSemaphore.withPermit { probe(kind, connection.services[kind]) } }
            }
            .awaitAll()
            .toMap()
    }

    private suspend fun probe(kind: ServiceKind, service: ServiceSettings?): ReadinessResult {
        val baseUrl = service?.baseUrl?.takeIf { it.isNotBlank() }
            ?: return ReadinessResult.Failed(ConnectionFailure.MissingCredentials)
        val result = try {
            when (kind) {
                ServiceKind.LITELLM -> healthProbe.probe(baseUrl)

                ServiceKind.ADGUARD_HOME -> {
                    val password = secrets.get(SecretKey.ADGUARD_PASSWORD)
                    if (password == null) {
                        ReadinessResult.Failed(ConnectionFailure.MissingCredentials)
                    } else {
                        adGuardProbe.probe(
                            baseUrl = baseUrl,
                            credentials = ServiceCredentials.Basic(
                                username = service.username,
                                password = password,
                            ),
                        )
                    }
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            ReadinessResult.Failed(ConnectionFailure.Network)
        }
        cache.put(kind, result)
        // Only AdGuardHome authenticates with the readiness request itself; `/health/readiness`
        // of LiteLLM (and its `/health/liveliness` fallback) never checks the API key, so the
        // key cannot be marked verified here.
        if (kind == ServiceKind.ADGUARD_HOME && result is ReadinessResult.Ready) {
            settings.markVerified(kind, clock.millis())
        }
        return result
    }

    private fun snapshotFromCache(
        connection: ConnectionSettings,
        cached: Map<ServiceKind, CachedReadiness>,
    ): DashboardSnapshot = DashboardSnapshot(
        capturedAtEpochMs = cached.values.maxOfOrNull { it.capturedAtEpochMs } ?: clock.millis(),
        services = ServiceKind.entries.map { kind ->
            healthOf(kind, connection.services[kind], cached[kind]?.result)
        },
        fromCache = true,
    )

    private fun buildSnapshot(
        connection: ConnectionSettings,
        configured: Set<ServiceKind>,
        results: Map<ServiceKind, ReadinessResult>,
    ): DashboardSnapshot {
        val offline = configured.isNotEmpty() && configured.all { kind ->
            val failure = (results[kind] as? ReadinessResult.Failed)?.failure
            failure == ConnectionFailure.Network || failure == ConnectionFailure.Timeout
        }
        return DashboardSnapshot(
            capturedAtEpochMs = clock.millis(),
            services = ServiceKind.entries.map { kind ->
                healthOf(kind, connection.services[kind], results[kind])
            },
            isOffline = offline,
        )
    }

    private fun healthOf(
        kind: ServiceKind,
        service: ServiceSettings?,
        result: ReadinessResult?,
    ): ServiceHealth = ServiceHealth(
        kind = kind,
        readiness = result.toReadiness(),
        latencyMs = when (result) {
            is ReadinessResult.Ready -> result.latencyMs
            is ReadinessResult.Degraded -> result.latencyMs
            else -> null
        },
        failure = when (result) {
            is ReadinessResult.Failed -> result.failure
            is ReadinessResult.Degraded -> ConnectionFailure.ServerError(result.code)
            else -> null
        },
        version = (result as? ReadinessResult.Ready)?.version,
        protectionEnabled = (result as? ReadinessResult.Ready)?.protectionEnabled,
        keyVerifiedAtEpochMs = service?.lastVerifiedAtEpochMs,
    )

    private fun ReadinessResult?.toReadiness(): ServiceReadiness = when (this) {
        is ReadinessResult.Ready -> ServiceReadiness.READY
        is ReadinessResult.Degraded -> ServiceReadiness.DEGRADED
        is ReadinessResult.Failed -> ServiceReadiness.ERROR
        null -> ServiceReadiness.UNKNOWN
    }

    private fun ConnectionSettings.configuredKinds(): Set<ServiceKind> =
        services.values
            .filter { it.baseUrl.isNotBlank() && it.hasSecret }
            .map { it.kind }
            .toSet()
}
