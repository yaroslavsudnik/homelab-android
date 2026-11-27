package com.homelab.core.common.result

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class RunCatchingCancellableTest {

    @Test
    fun `wraps successful block into success result`() = runTest {
        val result = runCatchingCancellable { 42 }

        assertEquals(42, result.getOrNull())
    }

    @Test
    fun `wraps failure into failure result`() = runTest {
        val result = runCatchingCancellable<Int> { error("boom") }

        assertTrue(result.isFailure)
        assertEquals("boom", result.exceptionOrNull()?.message)
    }

    @Test
    fun `rethrows cancellation exception`() {
        assertThrows<CancellationException> {
            runTest {
                runCatchingCancellable<Int> { throw CancellationException("cancelled") }
            }
        }
    }
}
