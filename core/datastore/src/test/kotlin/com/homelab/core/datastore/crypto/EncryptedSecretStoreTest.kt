package com.homelab.core.datastore.crypto

import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.testing.TestAeadProvider
import com.homelab.core.datastore.testing.testDataStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class EncryptedSecretStoreTest {

    @TempDir
    lateinit var tempDir: File

    private lateinit var scope: CoroutineScope
    private lateinit var store: EncryptedSecretStore

    @BeforeEach
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        store = EncryptedSecretStore(
            aeadProvider = TestAeadProvider,
            dataStore = testDataStore(File(tempDir, "secrets.preferences_pb"), scope),
        )
    }

    @AfterEach
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `put then get returns the original plaintext`() = runTest {
        store.put(SecretKey.LITELLM_API_KEY, "sk-homelab-token")

        assertEquals("sk-homelab-token", store.get(SecretKey.LITELLM_API_KEY))
    }

    @Test
    fun `get returns null when the secret is absent`() = runTest {
        assertNull(store.get(SecretKey.ADGUARD_PASSWORD))
    }
}
