package com.homelab.core.model

/** Every numeric limit of the domain: the only place where such literals are declared. */
object ConnectionLimits {
    const val URL_MIN_LENGTH = 10
    const val URL_MAX_LENGTH = 2048
    const val API_KEY_MIN_LENGTH = 10
    const val API_KEY_MAX_LENGTH = 512
    const val API_KEY_MASK_VISIBLE_CHARS = 4
    const val DEMO_MODE_ARTIFICIAL_DELAY_MS = 800L
    const val CONNECTION_CHECK_CACHE_TTL_MS = 300_000L
    const val MAX_RETRIES_CONNECTION = 3
}
