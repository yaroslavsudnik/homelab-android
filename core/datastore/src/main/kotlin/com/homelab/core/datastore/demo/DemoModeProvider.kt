package com.homelab.core.datastore.demo

import com.homelab.core.common.demo.DemoModeGate
import com.homelab.core.common.di.AppScope
import com.homelab.core.datastore.contract.DEMO_MODE_ENABLED_BY_DEFAULT
import com.homelab.core.datastore.contract.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn

/**
 * Publishes the persisted demo flag as a hot [StateFlow].
 *
 * The initial value is DEMO: a read failure (corrupt store, unavailable disk) must keep the
 * app offline instead of hitting real endpoints. Eager sharing means the flag is observed
 * once per process, not once per screen.
 */
@Singleton
class DemoModeProvider @Inject constructor(
    settingsRepository: SettingsRepository,
    @AppScope scope: CoroutineScope,
) : DemoModeGate {

    override val isDemo: StateFlow<Boolean> = settingsRepository.demoMode
        .catch { emit(DEMO_MODE_ENABLED_BY_DEFAULT) }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = DEMO_MODE_ENABLED_BY_DEFAULT,
        )
}
