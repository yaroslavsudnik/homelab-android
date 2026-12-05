package com.homelab.feature.chat.presentation.di

import com.homelab.feature.chat.domain.ChatIdFactory
import com.homelab.feature.chat.domain.UuidChatIdFactory
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Bindings the chat ViewModel needs beyond the data layer. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ChatPresentationModule {

    @Binds
    abstract fun bindChatIdFactory(implementation: UuidChatIdFactory): ChatIdFactory
}
