package com.homelab.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private const val DATABASE_NAME = "homelab.db"

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): HomelabDatabase =
        Room.databaseBuilder(context, HomelabDatabase::class.java, DATABASE_NAME).build()
}
