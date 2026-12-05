package com.homelab.feature.chat.data

import com.homelab.core.datastore.contract.SettingsRepository
import com.homelab.core.model.ChatFinishReason
import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ChatMessage
import com.homelab.core.model.ChatRole
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.model.ConnectionLimits
import com.homelab.core.network.chat.ChatModelsResult
import com.homelab.feature.chat.domain.ChatStreamRequest
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DemoChatRepositoryTest {

    private val settings = mockk<SettingsRepository>().apply {
        every { demoMode } returns flowOf(true)
    }

    // The only dependency is SettingsRepository: no SecretStore and no network client can be
    // reached from the demo source, so a demo session makes zero network calls.
    private val repository = DemoChatRepository(settings)

    @Test
    fun `returns the fixed model list without any delay`() = runTest {
        val result = repository.listModels()

        assertEquals(ChatModelsResult.Success(DemoChatRepository.DEMO_MODELS), result)
        assertEquals(0L, testScheduler.currentTime)
    }

    @Test
    fun `echoes the prompt every 60 ms after the 800 ms delay`() = runTest {
        val timeline = mutableListOf<Pair<Long, ChatStreamEvent>>()
        val job = launch {
            repository.stream(request("hi there")).collect { event ->
                timeline += testScheduler.currentTime to event
            }
        }

        advanceUntilIdle()
        job.join()

        val tokens = timeline.map { it.second }.filterIsInstance<ChatStreamEvent.Delta>()
        assertEquals(listOf("hi ", "there"), tokens.map { it.text })

        val expectedTimes = listOf(
            ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS,
            ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS + ChatLimits.DEMO_TOKEN_INTERVAL_MS,
            ConnectionLimits.DEMO_MODE_ARTIFICIAL_DELAY_MS + 2 * ChatLimits.DEMO_TOKEN_INTERVAL_MS,
        )
        assertEquals(expectedTimes, timeline.map { it.first })
        assertTrue(timeline.last().second is ChatStreamEvent.Completed)
        assertEquals(
            ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false),
            timeline.last().second,
        )
    }

    @Test
    fun `exposes the demo flag from settings`() = runTest {
        assertEquals(true, repository.demoMode.first())
    }

    private fun request(prompt: String): ChatStreamRequest = ChatStreamRequest(
        model = DemoChatRepository.DEMO_MODELS.first(),
        messages = listOf(
            ChatMessage(
                id = "message-1",
                role = ChatRole.USER,
                text = prompt,
                createdAtEpochMs = 0L,
            ),
        ),
    )
}
