package com.homelab.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Application database. Iteration 1 ships a skeleton schema on purpose: it proves that
 * Room and KSP are wired correctly. Every new entity must come with an explicit migration.
 */
@Database(entities = [SchemaBookkeepingEntity::class], version = 1, exportSchema = true)
abstract class HomelabDatabase : RoomDatabase()
