package com.homelab.core.designsystem.component

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The chip enum is the only contract the feature layer depends on. */
class ServiceStatusChipTest {

    @Test
    fun `exposes the four states of the design matrix`() {
        assertEquals(
            listOf("IDLE", "CHECKING", "CONNECTED", "ERROR"),
            ServiceStatusChip.entries.map { it.name },
        )
    }
}