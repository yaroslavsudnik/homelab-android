package com.homelab.core.common.dispatchers

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Injectable dispatchers. Declared as an interface because this module is pure JVM:
 * the Android implementation (which can reach `Dispatchers.Main`) is provided by `:app`.
 */
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}
