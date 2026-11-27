package com.homelab.core.datastore.crypto

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.homelab.core.datastore.contract.SecretKey
import com.homelab.core.datastore.contract.SecretStore
import com.homelab.core.datastore.storage.DataStoreKeys
import java.security.GeneralSecurityException
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Stores secrets as `v1:<base64(iv||ciphertext||tag)>` in DataStore Preferences.
 *
 * The plaintext is encrypted with AES256-GCM; the enum constant name is passed as
 * associated data, therefore a ciphertext copied into another field fails authentication.
 */
@Singleton
class EncryptedSecretStore @Inject constructor(
    private val aeadProvider: AeadProvider,
    private val dataStore: DataStore<Preferences>,
) : SecretStore {

    override suspend fun put(key: SecretKey, value: String) {
        val ciphertext = aeadProvider.aead()
            .encrypt(value.toByteArray(Charsets.UTF_8), associatedData(key))
        val envelope = ENVELOPE_PREFIX + Base64.getEncoder().encodeToString(ciphertext)
        dataStore.edit { preferences ->
            preferences[DataStoreKeys.secret(key)] = envelope
        }
    }

    override suspend fun get(key: SecretKey): String? {
        val envelope = dataStore.data.first()[DataStoreKeys.secret(key)] ?: return null
        return decrypt(key, envelope)
    }

    override suspend fun remove(key: SecretKey) {
        dataStore.edit { preferences ->
            preferences.remove(DataStoreKeys.secret(key))
        }
    }

    override suspend fun clearAll() {
        dataStore.edit { preferences ->
            SecretKey.entries.forEach { preferences.remove(DataStoreKeys.secret(it)) }
        }
    }

    private fun decrypt(key: SecretKey, envelope: String): String {
        if (!envelope.startsWith(ENVELOPE_PREFIX)) {
            throw SecretAuthenticationException("Unsupported secret envelope for ${key.name}")
        }
        val payload = try {
            Base64.getDecoder().decode(envelope.removePrefix(ENVELOPE_PREFIX))
        } catch (e: IllegalArgumentException) {
            throw SecretAuthenticationException("Malformed secret envelope for ${key.name}")
        }
        val plaintext = try {
            aeadProvider.aead().decrypt(payload, associatedData(key))
        } catch (e: GeneralSecurityException) {
            throw SecretAuthenticationException("Secret authentication failed for ${key.name}")
        }
        return String(plaintext, Charsets.UTF_8)
    }

    private fun associatedData(key: SecretKey): ByteArray = key.name.toByteArray(Charsets.UTF_8)

    private companion object {
        const val ENVELOPE_PREFIX: String = "v1:"
    }
}
