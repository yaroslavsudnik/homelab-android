package com.homelab.core.network.testing

import com.homelab.core.network.NetworkClientFactory
import com.homelab.core.network.NetworkTimeoutConfig
import kotlinx.serialization.json.Json
import retrofit2.Retrofit

/** Retrofit wired exactly like production, but with short timeouts for tests. */
internal fun testRetrofit(): Retrofit = NetworkClientFactory(
    json = Json { ignoreUnknownKeys = true },
    debugLogging = false,
    timeouts = NetworkTimeoutConfig(connectMs = 2_000, readMs = 2_000, writeMs = 2_000),
).retrofit()
