package com.homelab.core.common.demo

import app.cash.turbine.test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DemoAwareRepositoryTest {

    private class FakeGate(initial: Boolean) : DemoModeGate {
        override val isDemo = MutableStateFlow(initial)
    }

    @Test
    fun `current returns demo implementation while gate is demo`() {
        val gate = FakeGate(initial = true)
        val repository = DemoAwareRepository(gate, real = "real", demo = "demo")

        assertEquals("demo", repository.current())
    }

    @Test
    fun `current returns real implementation after gate flips`() {
        val gate = FakeGate(initial = true)
        val repository = DemoAwareRepository(gate, real = "real", demo = "demo")

        gate.isDemo.value = false

        assertEquals("real", repository.current())
    }

    @Test
    fun `call delegates to the implementation selected at call time`() = runTest {
        val gate = FakeGate(initial = true)
        val repository = DemoAwareRepository(gate, real = "real", demo = "demo")

        assertEquals("demo", repository.call { it })

        gate.isDemo.value = false

        assertEquals("real", repository.call { it })
    }

    @Test
    fun `observe switches source without recreating the caller`() = runTest {
        val gate = FakeGate(initial = true)
        val repository = DemoAwareRepository(gate, real = "real", demo = "demo")

        repository.observe { source -> flowOf(source) }.test {
            assertEquals("demo", awaitItem())

            gate.isDemo.value = false
            assertEquals("real", awaitItem())

            gate.isDemo.value = true
            assertEquals("demo", awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }
}
