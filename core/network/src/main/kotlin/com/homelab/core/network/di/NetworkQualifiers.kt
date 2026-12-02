package com.homelab.core.network.di

import javax.inject.Qualifier

/** Marks the flag that enables verbose HTTP logging of a debug build. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DebugLogging

/**
 * Marks the readiness profile of the dashboard: its own timeouts (3000/5000/3000), its own
 * `Retrofit` and a retry policy of a single attempt. Kept apart from the connection-check profile.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class Readiness
