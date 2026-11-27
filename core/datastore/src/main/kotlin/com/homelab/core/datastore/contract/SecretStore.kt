package com.homelab.core.datastore.contract

/**
 * Secret fields persisted by the module.
 *
 * [storageKey] is the DataStore preference name; the enum [name] is used as AEAD
 * associated data, so a ciphertext cannot be moved between fields.
 */
enum class SecretKey(val storageKey: String) {
    LITELLM_API_KEY("litellm_secret"),
    ADGUARD_PASSWORD("adguard_secret"),
}

interface SecretStore {
    suspend fun put(key: SecretKey, value: String)

    /** Returns `null` when the secret is not set; never logs the value. */
    suspend fun get(key: SecretKey): String?

    suspend fun remove(key: SecretKey)

    suspend fun clearAll()
}
