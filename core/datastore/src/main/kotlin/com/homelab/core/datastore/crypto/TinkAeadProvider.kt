package com.homelab.core.datastore.crypto

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.AeadKeyTemplates
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Produces an AES256-GCM [Aead] backed by a Tink keyset.
 *
 * The keyset is stored wrapped by the master key [MASTER_KEY_URI] (Android Keystore).
 * `SharedPrefKeysetWriter` only ever holds the wrapped keyset: no user secret is written
 * there and `EncryptedSharedPreferences` is intentionally not used.
 */
@Singleton
class TinkAeadProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : AeadProvider {

    private val aead: Aead by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { createAead() }

    override fun aead(): Aead = aead

    private fun createAead(): Aead {
        AeadConfig.register()
        val keysetHandle = AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, KEYSET_PREFERENCES)
            .withKeyTemplate(AeadKeyTemplates.AES256_GCM)
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
        @Suppress("DEPRECATION")
        return keysetHandle.getPrimitive(Aead::class.java)
    }

    companion object {
        const val MASTER_KEY_URI: String = "android-keystore://homelab_tink_master_key"

        private const val KEYSET_NAME: String = "homelab_tink_keyset"
        private const val KEYSET_PREFERENCES: String = "homelab_tink_keyset_store"
    }
}
