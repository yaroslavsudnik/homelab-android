package com.homelab.core.common.demo

import kotlinx.coroutines.flow.StateFlow

/**
 * Single source of truth about the current mode. The default value is DEMO (fail-safe):
 * a cold start must never hit the network before the persisted flag is read.
 */
interface DemoModeGate {
    val isDemo: StateFlow<Boolean>
}
