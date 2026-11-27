package com.homelab.feature.connection.domain

import com.homelab.core.datastore.contract.ConnectionSettings
import com.homelab.core.model.ConnectionTestResult
import com.homelab.core.model.ServiceKind
import kotlinx.coroutines.flow.Flow

/**
 * Vertical slice of the connection screen. The screen depends on this contract only, so the
 * Demo/Real switch stays an implementation detail of the data layer.
 */
interface ConnectionRepository {
    val demoMode: Flow<Boolean>

    fun observeSettings(): Flow<ConnectionSettings>

    suspend fun saveService(kind: ServiceKind, baseUrl: String, username: String = "")

    suspend fun saveSecret(kind: ServiceKind, secret: String)

    suspend fun clearService(kind: ServiceKind)

    suspend fun testConnection(
        kind: ServiceKind,
        draftUrl: String,
        draftSecret: String?,
    ): ConnectionTestResult

    suspend fun setDemoMode(enabled: Boolean)
}
