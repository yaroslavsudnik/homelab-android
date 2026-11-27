package com.homelab.core.datastore.storage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.homelab.core.datastore.contract.DATASTORE_SCHEMA_VERSION
import com.homelab.core.datastore.contract.SecretStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * One explicit schema step: [migrate] upgrades the preferences written by [fromVersion]
 * to `fromVersion + 1`.
 */
interface DataStoreMigration {
    val fromVersion: Int

    fun migrate(preferences: MutablePreferences)
}

/**
 * Owns the persisted schema version.
 *
 * A store written by a newer app version cannot be interpreted safely, so its secrets are
 * wiped and every setting is reset to defaults (the user configures the app again).
 * Silent degradation is not allowed: every upgrade step is an explicit [DataStoreMigration].
 */
@Singleton
class DataStoreSchemaMigrator @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val secretStore: SecretStore,
) {

    suspend fun migrateIfNeeded() {
        val storedVersion = dataStore.data.first()[DataStoreKeys.SCHEMA_VERSION] ?: 0
        when {
            storedVersion > DATASTORE_SCHEMA_VERSION -> resetToCurrentSchema()
            storedVersion < DATASTORE_SCHEMA_VERSION -> applyMigrations(storedVersion)
        }
    }

    private suspend fun resetToCurrentSchema() {
        secretStore.clearAll()
        dataStore.edit { preferences ->
            preferences.clear()
            preferences[DataStoreKeys.SCHEMA_VERSION] = DATASTORE_SCHEMA_VERSION
        }
    }

    private suspend fun applyMigrations(fromVersion: Int) {
        dataStore.edit { preferences ->
            migrations
                .filter { it.fromVersion in fromVersion until DATASTORE_SCHEMA_VERSION }
                .sortedBy { it.fromVersion }
                .forEach { it.migrate(preferences) }
            preferences[DataStoreKeys.SCHEMA_VERSION] = DATASTORE_SCHEMA_VERSION
        }
    }

    private companion object {
        /** Explicit, ordered list of upgrade steps; version 1 is the initial schema. */
        val migrations: List<DataStoreMigration> = emptyList()
    }
}
