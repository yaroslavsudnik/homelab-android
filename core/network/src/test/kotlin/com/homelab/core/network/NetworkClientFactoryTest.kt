package com.homelab.core.network

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import kotlinx.serialization.json.Json
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.jupiter.api.Test

class NetworkClientFactoryTest {

    private fun factory(debugLogging: Boolean = true): NetworkClientFactory = NetworkClientFactory(
        json = Json,
        debugLogging = debugLogging,
        timeouts = NetworkTimeoutConfig.Default,
    )

    @Test
    fun `applies spec timeouts`() {
        val client = factory().okHttpClient()

        assertEquals(NetworkTimeouts.CONNECT_MS, client.connectTimeoutMillis.toLong())
        assertEquals(NetworkTimeouts.READ_MS, client.readTimeoutMillis.toLong())
        assertEquals(NetworkTimeouts.WRITE_MS, client.writeTimeoutMillis.toLong())
    }

    @Test
    fun `keeps a single client and a single retrofit instance`() {
        val factory = factory()

        assertSame(factory.okHttpClient(), factory.okHttpClient())
        assertSame(factory.retrofit(), factory.retrofit())
    }

    @Test
    fun `retrofit uses placeholder base url`() {
        assertEquals("https://invalid.local/", factory().retrofit().baseUrl().toString())
    }

    @Test
    fun `logs basic information in a debug build`() {
        val interceptor = loggingInterceptor(factory(debugLogging = true))

        assertEquals(HttpLoggingInterceptor.Level.BASIC, interceptor.level)
    }

    @Test
    fun `stays silent in a release build`() {
        val interceptor = loggingInterceptor(factory(debugLogging = false))

        assertEquals(HttpLoggingInterceptor.Level.NONE, interceptor.level)
    }

    @Test
    fun `uses shrunk timeouts when they are overridden`() {
        val client = NetworkClientFactory(
            json = Json,
            debugLogging = false,
            timeouts = NetworkTimeoutConfig(connectMs = 100, readMs = 200, writeMs = 300),
        ).okHttpClient()

        assertEquals(100, client.connectTimeoutMillis)
        assertEquals(200, client.readTimeoutMillis)
        assertEquals(300, client.writeTimeoutMillis)
    }

    private fun loggingInterceptor(factory: NetworkClientFactory): HttpLoggingInterceptor {
        val interceptor = factory.okHttpClient().interceptors.filterIsInstance<HttpLoggingInterceptor>()
        assertEquals(1, interceptor.size)
        return interceptor.first()
    }
}
