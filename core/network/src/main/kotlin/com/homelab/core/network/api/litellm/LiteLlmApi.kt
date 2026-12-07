package com.homelab.core.network.api.litellm

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Url

/**
 * LiteLLM gateway API. Every call passes an absolute URL: the base URL is entered by the
 * user at runtime, so the shared Retrofit instance keeps a placeholder base URL.
 */
interface LiteLlmApi {

    @GET
    suspend fun models(
        @Url url: String,
        @Header("Authorization") bearer: String,
    ): Response<ModelsDto>

    /**
     * Dashboard readiness check of `<base>/health/readiness`. Deliberately takes no credentials:
     * the key is never read and no `Authorization` header is sent. The body is ignored.
     */
    @GET
    suspend fun readiness(@Url url: String): Response<Unit>

    /**
     * Public liveness check of `<base>/health/liveliness`, used only as a `404` fallback for
     * gateways that predate the readiness endpoint. Also credential-free.
     */
    @GET
    suspend fun liveliness(@Url url: String): Response<Unit>
}
