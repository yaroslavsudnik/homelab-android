package com.homelab.core.datastore.crypto

/**
 * Raised when a stored secret cannot be authenticated: a tampered, truncated or
 * re-encrypted-for-another-field value. The message never contains the payload.
 */
class SecretAuthenticationException(message: String) : IllegalStateException(message)
