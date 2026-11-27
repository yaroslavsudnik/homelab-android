package com.homelab.feature.connection.data.di

import javax.inject.Qualifier

/** Marks the live implementation of a repository that talks to the network. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class RealImpl

/** Marks the offline implementation used while Demo Mode is on. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DemoImpl
