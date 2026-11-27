package com.homelab.core.datastore.crypto

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.storage.DataStoreKeys
import com.homelab.core.datastore.testing.TestAeadProvider
import com.homelab.core.datastore.testing.testDataStore
import java.io.File
import java.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class EncryptedSecretStoreTest {

    @TempDir
    lateinit var tempDir: File

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: EncryptedSecretStore

    @BeforeEach
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        dataStore = testDataStore(File(tempDir, "secrets.preferences_pb"), scope)
        store = EncryptedSecretStore(
            aeadProvider = TestAeadProvider,
            dataStore = dataStore,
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

    @Test
    fun `stored value is a versioned base64 envelope without plaintext`() = runTest {
        store.put(SecretKey.LITELLM_API_KEY, PLAINTEXT)

        val stored = dataStore.data.first()[DataStoreKeys.secret(SecretKey.LITELLM_API_KEY)].orEmpty()

        assertTrue(stored.startsWith("v1:"), "expected the v1 envelope, got $stored")
        assertFalse(stored.contains(PLAINTEXT))
        assertTrue(Base64.getDecoder().decode(stored.removePrefix("v1:")).isNotEmpty())
    }

    @Test
    fun `encrypting the same secret twice yields different ciphertexts`() = runTest {
        store.put(SecretKey.LITELLM_API_KEY, PLAINTEXT)
        val first = dataStore.data.first()[DataStoreKeys.secret(SecretKey.LITELLM_API_KEY)]

        store.put(SecretKey.LITELLM_API_KEY, PLAINTEXT)
        val second = dataStore.data.first()[DataStoreKeys.secret(SecretKey.LITELLM_API_KEY)]

        assertNotEquals(first, second)
    }

    @Test
    fun `ciphertext moved to another field fails authentication`() = runTest {
        store.put(SecretKey.LITELLM_API_KEY, PLAINTEXT)
        val foreignEnvelope = dataStore.data.first()[DataStoreKeys.secret(SecretKey.LITELLM_API_KEY)]!!
        dataStore.edit { it[DataStoreKeys.secret(SecretKey.ADGUARD_PASSWORD)] = foreignEnvelope }

        val failure = runCatching { store.get(SecretKey.ADGUARD_PASSWORD) }.exceptionOrNull()

        assertTrue(failure is SecretAuthenticationException)
        assertFalse(failure?.message.orEmpty().contains(PLAINTEXT))
    }

    @Test
    fun `unknown envelope version fails authentication`() = runTest {
        dataStore.edit { it[DataStoreKeys.secret(SecretKey.LITELLM_API_KEY)] = "v2:Zm9v" }

        val failure = runCatching { store.get(SecretKey.LITELLM_API_KEY) }.exceptionOrNull()

        assertTrue(failure is SecretAuthenticationException)
    }

    @Test
    fun `remove drops only the requested secret`() = runTest {
        store.put(SecretKey.LITELLM_API_KEY, "sk-homelab-token")
        store.put(SecretKey.ADGUARD_PASSWORD, "dns-password")

        store.remove(SecretKey.LITELLM_API_KEY)

        assertNull(store.get(SecretKey.LITELLM_API_KEY))
        assertEquals("dns-password", store.get(SecretKey.ADGUARD_PASSWORD))
    }

    @Test
    fun `clearAll removes every stored secret`() = runTest {
        store.put(SecretKey.LITELLM_API_KEY, "sk-homelab-token")
        store.put(SecretKey.ADGUARD_PASSWORD, "dns-password")

        store.clearAll()

        assertNull(store.get(SecretKey.LITELLM_API_KEY))
        assertNull(store.get(SecretKey.ADGUARD_PASSWORD))
        assertTrue(dataStore.data.first().asMap().isEmpty())
    }

    private companion object {
        const val PLAINTEXT: String = "sk-homelab-token"
    }
}
