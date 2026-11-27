package com.homelab.core.network.testing

import com.homelab.core.network.NetworkClientFactory
import com.homelab.core.network.NetworkTimeoutConfig
import kotlinx.serialization.json.Json
import retrofit2.Retrofit

/** Retrofit wired exactly like production, but with short timeouts for tests. */
internal fun testRetrofit(
    debugLogging: Boolean = false,
    timeouts: NetworkTimeoutConfig = FAST_TIMEOUTS,
): Retrofit = NetworkClientFactory(
    json = Json { ignoreUnknownKeys = true },
    debugLogging = debugLogging,
    timeouts = timeouts,
).retrofit()

internal val FAST_TIMEOUTS = NetworkTimeoutConfig(connectMs = 2_000, readMs = 2_000, writeMs = 2_000)
