package com.homelab.core.datastore.storage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.DEMO_MODE_ENABLED_BY_DEFAULT
import com.homelab.core.datastore.contract.SecretStore
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.datastore.contract.secretKey
import com.homelab.core.model.ServiceKind
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * DataStore-backed settings. Every write touches the preference keys of one [ServiceKind]
 * only, so saving LiteLLM never validates or rewrites AdGuardHome (and vice versa).
 */
@Singleton
class PreferencesSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val secretStore: SecretStore,
    private val schemaMigrator: DataStoreSchemaMigrator,
) : SettingsRepository {

    private val initializationMutex = Mutex()

    @Volatile
    private var initialized = false

    override val connectionSettings: Flow<ConnectionSettings> = dataStore.data
        .onStart { ensureInitialized() }
        .map { preferences ->
            ConnectionSettings(
                demoModeEnabled = preferences.demoModeOrDefault(),
                services = ServiceKind.entries.associateWith { preferences.toServiceSettings(it) },
            )
        }

    override val demoMode: Flow<Boolean> = dataStore.data
        .onStart { ensureInitialized() }
        .map { it.demoModeOrDefault() }

    override suspend fun setDemoMode(enabled: Boolean) {
        ensureInitialized()
        dataStore.edit { it[DataStoreKeys.DEMO_MODE_ENABLED] = enabled }
    }

    override suspend fun saveService(kind: ServiceKind, baseUrl: String, username: String) {
        ensureInitialized()
        dataStore.edit { preferences ->
            preferences[kind.baseUrlKey()] = baseUrl
            if (kind == ServiceKind.ADGUARD_HOME) {
                preferences[DataStoreKeys.ADGUARD_USERNAME] = username
            }
        }
    }

    override suspend fun saveSecret(kind: ServiceKind, secret: String) {
        ensureInitialized()
        val secretKey = kind.secretKey()
        if (secret.isBlank()) {
            secretStore.remove(secretKey)
        } else {
            secretStore.put(secretKey, secret)
        }
    }

    override suspend fun clearService(kind: ServiceKind) {
        ensureInitialized()
        dataStore.edit { preferences ->
            preferences.remove(kind.baseUrlKey())
            preferences.remove(kind.lastVerifiedKey())
            if (kind == ServiceKind.ADGUARD_HOME) {
                preferences.remove(DataStoreKeys.ADGUARD_USERNAME)
            }
        }
        secretStore.remove(kind.secretKey())
    }

    override suspend fun markVerified(kind: ServiceKind, atEpochMs: Long) {
        ensureInitialized()
        dataStore.edit { it[kind.lastVerifiedKey()] = atEpochMs }
    }

    private suspend fun ensureInitialized() {
        if (initialized) return
        initializationMutex.withLock {
            if (!initialized) {
                schemaMigrator.migrateIfNeeded()
                initialized = true
            }
        }
    }

    private fun Preferences.demoModeOrDefault(): Boolean =
        this[DataStoreKeys.DEMO_MODE_ENABLED] ?: DEMO_MODE_ENABLED_BY_DEFAULT

    private fun Preferences.toServiceSettings(kind: ServiceKind): ServiceSettings {
        val lastVerifiedAt = this[kind.lastVerifiedKey()]
        return ServiceSettings(
            kind = kind,
            baseUrl = this[kind.baseUrlKey()] ?: "",
            username = if (kind == ServiceKind.ADGUARD_HOME) {
                this[DataStoreKeys.ADGUARD_USERNAME] ?: ""
            } else {
                ""
            },
            hasSecret = !this[DataStoreKeys.secret(kind.secretKey())].isNullOrEmpty(),
            lastVerifiedAtEpochMs = lastVerifiedAt?.takeIf { it > 0L },
        )
    }

    private fun ServiceKind.baseUrlKey(): Preferences.Key<String> = when (this) {
        ServiceKind.LITELLM -> DataStoreKeys.LITELLM_BASE_URL
        ServiceKind.ADGUARD_HOME -> DataStoreKeys.ADGUARD_BASE_URL
    }

    private fun ServiceKind.lastVerifiedKey(): Preferences.Key<Long> = when (this) {
        ServiceKind.LITELLM -> DataStoreKeys.LITELLM_LAST_VERIFIED_AT
        ServiceKind.ADGUARD_HOME -> DataStoreKeys.ADGUARD_LAST_VERIFIED_AT
    }
}
