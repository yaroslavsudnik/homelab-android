package com.homelab.core.datastore.storage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.datastore.contract.DATASTORE_SCHEMA_VERSION
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.contract.ServiceSettings
import com.homelab.core.datastore.crypto.EncryptedSecretStore
import com.homelab.core.datastore.testing.TestAeadProvider
import com.homelab.core.datastore.testing.testDataStore
import com.homelab.core.model.ServiceKind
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class PreferencesSettingsRepositoryTest {

    @TempDir
    lateinit var tempDir: File

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var secretStore: EncryptedSecretStore
    private lateinit var repository: PreferencesSettingsRepository

    @BeforeEach
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        dataStore = testDataStore(File(tempDir, "settings.preferences_pb"), scope)
        secretStore = EncryptedSecretStore(TestAeadProvider, dataStore)
        repository = PreferencesSettingsRepository(
            dataStore = dataStore,
            secretStore = secretStore,
            schemaMigrator = DataStoreSchemaMigrator(dataStore, secretStore),
        )
    }

    @AfterEach
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `demo mode is enabled by default`() = runTest {
        assertTrue(repository.demoMode.first())
        assertTrue(repository.connectionSettings.first().demoModeEnabled)
    }

    @Test
    fun `saving one service keeps the other service untouched`() = runTest {
        repository.saveService(ServiceKind.LITELLM, "https://llm.homelab.dev")

        val settings = repository.connectionSettings.first()
        assertEquals("https://llm.homelab.dev", settings.service(ServiceKind.LITELLM).baseUrl)
        assertEquals("", settings.service(ServiceKind.ADGUARD_HOME).baseUrl)
        assertEquals("", settings.service(ServiceKind.ADGUARD_HOME).username)
    }

    @Test
    fun `saving a secret flags only its own service`() = runTest {
        repository.saveSecret(ServiceKind.LITELLM, "sk-homelab-token")

        val settings = repository.connectionSettings.first()
        assertTrue(settings.service(ServiceKind.LITELLM).hasSecret)
        assertFalse(settings.service(ServiceKind.ADGUARD_HOME).hasSecret)
        assertEquals("sk-homelab-token", secretStore.get(SecretKey.LITELLM_API_KEY))
        assertNull(secretStore.get(SecretKey.ADGUARD_PASSWORD))
    }

    @Test
    fun `clear service drops url and secret of one service only`() = runTest {
        repository.saveService(ServiceKind.LITELLM, "https://llm.homelab.dev")
        repository.saveSecret(ServiceKind.LITELLM, "sk-homelab-token")
        repository.saveService(ServiceKind.ADGUARD_HOME, "https://dns.homelab.dev", "admin")
        repository.saveSecret(ServiceKind.ADGUARD_HOME, "dns-password")

        repository.clearService(ServiceKind.LITELLM)

        val settings = repository.connectionSettings.first()
        assertEquals(ServiceSettings(kind = ServiceKind.LITELLM), settings.service(ServiceKind.LITELLM))
        assertEquals("https://dns.homelab.dev", settings.service(ServiceKind.ADGUARD_HOME).baseUrl)
        assertEquals("admin", settings.service(ServiceKind.ADGUARD_HOME).username)
        assertTrue(settings.service(ServiceKind.ADGUARD_HOME).hasSecret)
        assertNull(secretStore.get(SecretKey.LITELLM_API_KEY))
        assertEquals("dns-password", secretStore.get(SecretKey.ADGUARD_PASSWORD))
    }

    @Test
    fun `mark verified records the timestamp of one service`() = runTest {
        repository.markVerified(ServiceKind.ADGUARD_HOME, atEpochMs = 1_700_000_000_000L)

        val settings = repository.connectionSettings.first()
        assertEquals(1_700_000_000_000L, settings.service(ServiceKind.ADGUARD_HOME).lastVerifiedAtEpochMs)
        assertNull(settings.service(ServiceKind.LITELLM).lastVerifiedAtEpochMs)
    }

    @Test
    fun `first read initializes the schema version`() = runTest {
        repository.connectionSettings.first()

        assertEquals(DATASTORE_SCHEMA_VERSION, dataStore.data.first()[DataStoreKeys.SCHEMA_VERSION])
    }

    private fun ConnectionSettings.service(kind: ServiceKind): ServiceSettings =
        services.getValue(kind)
}
