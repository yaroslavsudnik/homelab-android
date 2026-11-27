package com.homelab.core.common.result

import kotlinx.coroutines.CancellationException

/**
 * [runCatching] that rethrows [CancellationException] so structured concurrency and
 * `viewModelScope` cancellation are never swallowed.
 */
suspend inline fun <T> runCatchingCancellable(crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (throwable: Throwable) {
        Result.failure(throwable)
    }
