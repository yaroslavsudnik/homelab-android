package com.homelab.core.common.demo

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest

/**
 * Demo/Real switch as a delegate, not as a DI boolean flag: both implementations are always
 * built, and the active one is chosen at call time. [observe] re-subscribes with
 * `flatMapLatest`, so flipping the mode in runtime never recreates a ViewModel.
 */
class DemoAwareRepository<T : Any>(
    private val gate: DemoModeGate,
    private val real: T,
    private val demo: T,
) {

    fun current(): T = if (gate.isDemo.value) demo else real

    @OptIn(ExperimentalCoroutinesApi::class)
    fun <R> observe(block: (T) -> Flow<R>): Flow<R> =
        gate.isDemo.flatMapLatest { isDemo -> block(if (isDemo) demo else real) }

    suspend fun <R> call(block: suspend (T) -> R): R = block(current())
}
