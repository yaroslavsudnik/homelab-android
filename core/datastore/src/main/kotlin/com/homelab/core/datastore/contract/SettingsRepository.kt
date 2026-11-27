package com.homelab.core.datastore.contract

import com.homelab.core.model.ServiceKind
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val connectionSettings: Flow<ConnectionSettings>

    val demoMode: Flow<Boolean>

    suspend fun setDemoMode(enabled: Boolean)

    suspend fun saveService(kind: ServiceKind, baseUrl: String, username: String = "")

    suspend fun saveSecret(kind: ServiceKind, secret: String)

    /** Clears the URL and the secret of [kind]; the other service is not touched. */
    suspend fun clearService(kind: ServiceKind)

    suspend fun markVerified(kind: ServiceKind, atEpochMs: Long)
}
