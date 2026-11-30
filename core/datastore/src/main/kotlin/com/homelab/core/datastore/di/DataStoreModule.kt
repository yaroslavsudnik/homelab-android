package com.homelab.core.datastore.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.homelab.core.common.demo.DemoModeGate
import com.homelab.core.common.di.IoDispatcher
import com.homelab.core.datastore.contract.SecretStore
import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.datastore.crypto.AeadProvider
import com.homelab.core.datastore.crypto.EncryptedSecretStore
import com.homelab.core.datastore.crypto.TinkAeadProvider
import com.homelab.core.datastore.demo.DemoModeProvider
import com.homelab.core.datastore.storage.DataStoreKeys
import com.homelab.core.datastore.storage.PreferencesSettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    /** Exactly one DataStore instance per process: a second one on the same file throws. */
    @Provides
    @Singleton
    fun provideDataStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(SupervisorJob() + ioDispatcher),
        produceFile = { context.preferencesDataStoreFile(DataStoreKeys.FILE_NAME) },
    )

    @Provides
    @Singleton
    fun provideAeadProvider(implementation: TinkAeadProvider): AeadProvider = implementation

    @Provides
    @Singleton
    fun provideSecretStore(implementation: EncryptedSecretStore): SecretStore = implementation

    @Provides
    @Singleton
    fun provideSettingsRepository(
        implementation: PreferencesSettingsRepository,
    ): SettingsRepository = implementation

    @Provides
    @Singleton
    fun provideDemoModeGate(implementation: DemoModeProvider): DemoModeGate = implementation
}
