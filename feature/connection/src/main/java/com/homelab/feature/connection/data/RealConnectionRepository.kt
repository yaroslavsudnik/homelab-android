package com.homelab.feature.connection.data

import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.contract.SecretStore
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.HttpsUrlValidator
import com.homelab.core.model.ServiceConfig
import com.homelab.core.model.ServiceCredentials
import com.homelab.core.model.ServiceKind
import com.homelab.core.model.UrlInvalidReason
import com.homelab.core.model.UrlValidation
import com.homelab.core.network.ConnectionStatusCache
import com.homelab.core.network.probe.ServiceProbe
import com.homelab.feature.connection.domain.ConnectionRepository
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Real mode: URL comes from [SettingsRepository], the secret is read from [SecretStore] at
 * call time (never cached in a field), and the check itself is delegated to a [ServiceProbe].
 */
@Singleton
class RealConnectionRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val secrets: SecretStore,
    probes: Set<@JvmSuppressWildcards ServiceProbe>,
    private val cache: ConnectionStatusCache,
    private val clock: Clock,
) : ConnectionRepository {

    private val probesByKind: Map<ServiceKind, ServiceProbe> = probes.associateBy(ServiceProbe::kind)

    override val demoMode: Flow<Boolean> = settings.demoMode

    override fun observeSettings(): Flow<ConnectionSettings> = settings.connectionSettings

    override suspend fun saveService(kind: ServiceKind, baseUrl: String, username: String) {
        settings.saveService(kind, baseUrl, username)
        cache.invalidate(kind)
    }

    override suspend fun saveSecret(kind: ServiceKind, secret: String) {
        settings.saveSecret(kind, secret)
        cache.invalidate(kind)
    }

    override suspend fun clearService(kind: ServiceKind) {
        settings.clearService(kind)
        cache.invalidate(kind)
    }

    override suspend fun testConnection(
        kind: ServiceKind,
        draftUrl: String,
        draftSecret: String?,
    ): ConnectionTestResult {
        val url = when (val validation = HttpsUrlValidator.validate(draftUrl)) {
            is UrlValidation.Valid -> validation.normalized
            is UrlValidation.Invalid -> return invalidUrl(validation.reason)
            UrlValidation.Idle -> return invalidUrl(UrlInvalidReason.BLANK)
        }

        val stored = settings.connectionSettings.first().services[kind] ?: ServiceSettings(kind)
        val draft = draftSecret?.takeIf { it.isNotBlank() }
        if (draft == null) {
            cache.get(kind)?.let { return it }
        }

        val secret = draft ?: secrets.get(kind.secretKey())
            ?: return ConnectionTestResult.Failure(ConnectionFailure.MissingCredentials)

        val probe = probesByKind[kind]
            ?: error("No ServiceProbe registered for $kind")

        val result = probe.probe(
            config = ServiceConfig(kind = kind, baseUrl = url, username = stored.username),
            credentials = credentialsFor(kind, stored.username, secret),
        )
        if (result is ConnectionTestResult.Success) {
            cache.put(kind, result)
            settings.markVerified(kind, clock.millis())
        }
        return result
    }

    override suspend fun setDemoMode(enabled: Boolean) {
        settings.setDemoMode(enabled)
    }

    private fun credentialsFor(
        kind: ServiceKind,
        username: String,
        secret: String,
    ): ServiceCredentials = when (kind) {
        ServiceKind.LITELLM -> ServiceCredentials.Bearer(secret)
        ServiceKind.ADGUARD_HOME -> ServiceCredentials.Basic(username = username, password = secret)
    }

    private fun invalidUrl(reason: UrlInvalidReason): ConnectionTestResult.Failure =
        ConnectionTestResult.Failure(ConnectionFailure.InvalidUrl(reason))
}

/** Secret field that belongs to [ServiceKind]. */
internal fun ServiceKind.secretKey(): SecretKey = when (this) {
    ServiceKind.LITELLM -> SecretKey.LITELLM_API_KEY
    ServiceKind.ADGUARD_HOME -> SecretKey.ADGUARD_PASSWORD
}
