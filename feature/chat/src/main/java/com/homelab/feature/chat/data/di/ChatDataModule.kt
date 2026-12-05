package com.homelab.feature.chat.data.di

import com.homelab.feature.chat.data.ChatRepositoryRouter
import com.homelab.feature.chat.data.DemoChatRepository
import com.homelab.feature.chat.data.RealChatRepository
import com.homelab.feature.chat.domain.ChatRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Both implementations are always built; the active one is chosen at runtime by the router.
 * A `@Provides` with a boolean qualifier is forbidden on purpose.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ChatDataModule {

    @Binds
    @RealImpl
    abstract fun bindRealRepository(implementation: RealChatRepository): ChatRepository

    @Binds
    @DemoImpl
    abstract fun bindDemoRepository(implementation: DemoChatRepository): ChatRepository

    @Binds
    abstract fun bindChatRepository(implementation: ChatRepositoryRouter): ChatRepository
}
