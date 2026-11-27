package com.homelab.core.datastore.storage

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.homelab.core.datastore.contract.SecretKey

/** Names of the preferences persisted by `:core:datastore`. */
object DataStoreKeys {

    const val FILE_NAME: String = "homelab_settings"

    val SCHEMA_VERSION: Preferences.Key<Int> = intPreferencesKey("schema_version")
    val DEMO_MODE_ENABLED: Preferences.Key<Boolean> = booleanPreferencesKey("demo_mode_enabled")

    val LITELLM_BASE_URL: Preferences.Key<String> = stringPreferencesKey("litellm_base_url")
    val LITELLM_LAST_VERIFIED_AT: Preferences.Key<Long> = longPreferencesKey("litellm_last_verified_at")

    val ADGUARD_BASE_URL: Preferences.Key<String> = stringPreferencesKey("adguard_base_url")
    val ADGUARD_USERNAME: Preferences.Key<String> = stringPreferencesKey("adguard_username")
    val ADGUARD_LAST_VERIFIED_AT: Preferences.Key<Long> = longPreferencesKey("adguard_last_verified_at")

    fun secret(key: SecretKey): Preferences.Key<String> = stringPreferencesKey(key.storageKey)
}
