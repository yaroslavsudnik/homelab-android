package com.homelab.core.datastore.testing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.AeadKeyTemplates
import com.homelab.core.datastore.crypto.AeadProvider
import java.io.File
import kotlinx.coroutines.CoroutineScope

fun testDataStore(file: File, scope: CoroutineScope): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })

/** In-memory Tink keyset: the Android Keystore is not available on a plain JVM. */
object TestAeadProvider : AeadProvider {

    private val keysetHandle: KeysetHandle by lazy {
        AeadConfig.register()
        KeysetHandle.generateNew(AeadKeyTemplates.AES256_GCM)
    }

    override fun aead(): Aead {
        @Suppress("DEPRECATION")
        return keysetHandle.getPrimitive(Aead::class.java)
    }
}
