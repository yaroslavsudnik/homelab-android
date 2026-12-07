package com.homelab.core.network

import com.homelab.core.network.di.DebugLogging
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Single place where OkHttp and Retrofit are configured.
 *
 * The base URL of a service is entered by the user at runtime, so every call passes an
 * absolute `@Url` and the Retrofit instance keeps a placeholder base URL. One client and one
 * Retrofit instance per process: building them per URL is forbidden.
 */
@Singleton
class NetworkClientFactory @Inject constructor(
    private val json: Json,
    @DebugLogging private val debugLogging: Boolean,
    private val timeouts: NetworkTimeoutConfig,
) {

    private val client: OkHttpClient by lazy { createClient() }

    private val retrofit: Retrofit by lazy { createRetrofit() }

    fun okHttpClient(): OkHttpClient = client

    fun retrofit(): Retrofit = retrofit

    private fun createClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(timeouts.connectMs, TimeUnit.MILLISECONDS)
        .readTimeout(timeouts.readMs, TimeUnit.MILLISECONDS)
        .writeTimeout(timeouts.writeMs, TimeUnit.MILLISECONDS)
        // Retries are owned by RetryPolicy only, otherwise the attempt count is unpredictable.
        .retryOnConnectionFailure(false)
        .addInterceptor(createLoggingInterceptor())
        .build()

    private fun createLoggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply {
            // The header is never printed, not even in a debug build.
            redactHeader(AUTHORIZATION_HEADER)
            level = if (debugLogging) {
                HttpLoggingInterceptor.Level.HEADERS
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

    private fun createRetrofit(): Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL_STUB)
        .client(client)
        .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE))
        .build()

    private companion object {
        const val BASE_URL_STUB = "https://invalid.local/"
        const val AUTHORIZATION_HEADER = "Authorization"
        val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
