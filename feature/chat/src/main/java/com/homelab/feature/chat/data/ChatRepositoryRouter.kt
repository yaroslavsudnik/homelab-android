package com.homelab.feature.chat.data

import com.homelab.core.common.demo.DemoAwareRepository
import com.homelab.core.common.demo.DemoModeGate
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.network.chat.ChatModelsResult
import com.homelab.feature.chat.data.di.DemoImpl
import com.homelab.feature.chat.data.di.RealImpl
import com.homelab.feature.chat.domain.ChatRepository
import com.homelab.feature.chat.domain.ChatStreamRequest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * The only [ChatRepository] the DI graph exposes. Flipping Demo Mode in runtime switches
 * the source without recreating the ViewModel: flows are re-subscribed with `flatMapLatest`
 * and suspend calls pick the implementation at call time.
 */
@Singleton
class ChatRepositoryRouter @Inject constructor(
    gate: DemoModeGate,
    @RealImpl real: ChatRepository,
    @DemoImpl demo: ChatRepository,
) : ChatRepository {

    private val delegate = DemoAwareRepository(gate, real = real, demo = demo)

    override val demoMode: Flow<Boolean> = gate.isDemo

    override suspend fun listModels(): ChatModelsResult = delegate.call { it.listModels() }

    override fun stream(request: ChatStreamRequest): Flow<ChatStreamEvent> =
        delegate.observe { it.stream(request) }
}
