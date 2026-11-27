package com.homelab.core.network.di

import javax.inject.Qualifier

/** Marks the flag that enables verbose HTTP logging of a debug build. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DebugLogging
