package com.homelab.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Bookkeeping row of the local database.
 *
 * Room refuses to compile a schema with an empty entity list, so the iteration-1 skeleton
 * declares exactly one infrastructure table instead of no entities at all. It carries no
 * business data; real entities arrive with their own migrations.
 */
@Entity(tableName = "schema_bookkeeping")
data class SchemaBookkeepingEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val updatedAtEpochMs: Long,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
