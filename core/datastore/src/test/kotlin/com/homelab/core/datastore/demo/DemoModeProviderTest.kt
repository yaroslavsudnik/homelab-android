package com.homelab.core.datastore.demo

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.datastore.crypto.EncryptedSecretStore
import com.homelab.core.datastore.storage.DataStoreSchemaMigrator
import com.homelab.core.datastore.storage.PreferencesSettingsRepository
import com.homelab.core.datastore.testing.TestAeadProvider
import com.homelab.core.datastore.testing.testDataStore
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DemoModeProviderTest {

    @TempDir
    lateinit var tempDir: File

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: PreferencesSettingsRepository

    @BeforeEach
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        dataStore = testDataStore(File(tempDir, "demo.preferences_pb"), scope)
        val secretStore = EncryptedSecretStore(TestAeadProvider, dataStore)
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
    fun `starts in demo mode before the persisted flag is read`() {
        val provider = DemoModeProvider(repository, scope)

        assertTrue(provider.isDemo.value)
    }

    @Test
    fun `exposes the persisted real mode`() = runTest {
        repository.setDemoMode(false)

        val provider = DemoModeProvider(repository, scope)

        assertFalse(withTimeout(5_000) { provider.isDemo.first { !it } })
    }

    @Test
    fun `a read failure falls back to demo mode`() = runTest {
        val failingRepository = mockk<SettingsRepository>()
        every { failingRepository.demoMode } returns flow { throw IllegalStateException("corrupt store") }

        val provider = DemoModeProvider(failingRepository, scope)

        assertTrue(withTimeout(5_000) { provider.isDemo.first() })
    }
}
