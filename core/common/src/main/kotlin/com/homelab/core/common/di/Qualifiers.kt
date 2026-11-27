package com.homelab.core.common.di

import javax.inject.Qualifier

/** Application-wide coroutine scope; cancelled only with the process. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppScope

/** Dispatcher reserved for blocking IO work. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher
