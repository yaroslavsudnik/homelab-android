package com.homelab.core.network.api.adguard

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Url

/**
 * AdGuardHome API. Every call passes an absolute URL: the base URL is entered by the user
 * at runtime, so the shared Retrofit instance keeps a placeholder base URL.
 */
interface AdGuardApi {

    @GET
    suspend fun status(
        @Url url: String,
        @Header("Authorization") basic: String,
    ): Response<StatusDto>
}
