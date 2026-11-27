package com.homelab.core.network

/** Timeouts of every network call. Values come from the product spec and must not change. */
object NetworkTimeouts {
    const val CONNECT_MS = 5_000L
    const val READ_MS = 10_000L
    const val WRITE_MS = 5_000L
}

/**
 * Timeouts handed to [NetworkClientFactory]. Defaults are the spec values; tests shrink them
 * so a timeout case does not take ten real seconds.
 */
data class NetworkTimeoutConfig(
    val connectMs: Long = NetworkTimeouts.CONNECT_MS,
    val readMs: Long = NetworkTimeouts.READ_MS,
    val writeMs: Long = NetworkTimeouts.WRITE_MS,
) {
    companion object {
        val Default = NetworkTimeoutConfig()
    }
}
