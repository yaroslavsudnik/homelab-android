package com.homelab.core.datastore.crypto

import com.google.crypto.tink.Aead

/**
 * Factory of the AEAD primitive used to protect persisted secrets.
 *
 * The keyset itself is wrapped by a master key stored in the Android Keystore,
 * so a raw keyset never touches the disk in plaintext.
 */
interface AeadProvider {
    fun aead(): Aead
}
