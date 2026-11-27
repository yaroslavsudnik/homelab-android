package com.homelab.core.datastore.storage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.homelab.core.datastore.contract.DATASTORE_SCHEMA_VERSION
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.crypto.EncryptedSecretStore
import com.homelab.core.datastore.testing.TestAeadProvider
import com.homelab.core.datastore.testing.testDataStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DataStoreSchemaMigratorTest {

    @TempDir
    lateinit var tempDir: File

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var secretStore: EncryptedSecretStore
    private lateinit var migrator: DataStoreSchemaMigrator

    @BeforeEach
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        dataStore = testDataStore(File(tempDir, "schema.preferences_pb"), scope)
        secretStore = EncryptedSecretStore(TestAeadProvider, dataStore)
        migrator = DataStoreSchemaMigrator(dataStore, secretStore)
    }

    @AfterEach
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `writes the current schema version on first initialization`() = runTest {
        migrator.migrateIfNeeded()

        assertEquals(DATASTORE_SCHEMA_VERSION, dataStore.data.first()[DataStoreKeys.SCHEMA_VERSION])
    }

    @Test
    fun `keeps a store that already has the current version`() = runTest {
        dataStore.edit { it[DataStoreKeys.SCHEMA_VERSION] = DATASTORE_SCHEMA_VERSION }
        dataStore.edit { it[DataStoreKeys.LITELLM_BASE_URL] = "https://llm.homelab.dev" }

        migrator.migrateIfNeeded()

        val preferences = dataStore.data.first()
        assertEquals("https://llm.homelab.dev", preferences[DataStoreKeys.LITELLM_BASE_URL])
        assertEquals(DATASTORE_SCHEMA_VERSION, preferences[DataStoreKeys.SCHEMA_VERSION])
    }

    @Test
    fun `a newer stored version resets secrets and settings`() = runTest {
        secretStore.put(SecretKey.LITELLM_API_KEY, "sk-should-be-wiped")
        dataStore.edit {
            it[DataStoreKeys.SCHEMA_VERSION] = DATASTORE_SCHEMA_VERSION + 1
            it[DataStoreKeys.LITELLM_BASE_URL] = "https://llm.homelab.dev"
            it[DataStoreKeys.DEMO_MODE_ENABLED] = false
        }

        migrator.migrateIfNeeded()

        val preferences = dataStore.data.first()
        assertEquals(DATASTORE_SCHEMA_VERSION, preferences[DataStoreKeys.SCHEMA_VERSION])
        assertNull(preferences[DataStoreKeys.LITELLM_BASE_URL])
        assertNull(preferences[DataStoreKeys.DEMO_MODE_ENABLED])
        assertNull(preferences[DataStoreKeys.secret(SecretKey.LITELLM_API_KEY)])
        assertFalse(preferences.asMap().keys.any { it.name != DataStoreKeys.SCHEMA_VERSION.name })
    }
}
