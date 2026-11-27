package com.homelab.core.datastore.storage

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.homelab.core.datastore.contract.SecretKey

/** Names of the preferences persisted by `:core:datastore`. */
object DataStoreKeys {

    const val FILE_NAME: String = "homelab_settings"

    fun secret(key: SecretKey): Preferences.Key<String> = stringPreferencesKey(key.storageKey)
}
