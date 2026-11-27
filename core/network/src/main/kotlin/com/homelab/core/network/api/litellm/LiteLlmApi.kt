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
}
