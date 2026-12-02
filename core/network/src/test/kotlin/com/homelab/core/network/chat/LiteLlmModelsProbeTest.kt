package com.homelab.core.network.chat

import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.network.RetryPolicy
import com.homelab.core.network.api.litellm.LiteLlmApi
import com.homelab.core.network.testing.testRetrofit
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertInstanceOf

class LiteLlmModelsProbeTest {

    private val server = MockWebServer()

    private lateinit var probe: LiteLlmModelsProbe

    @BeforeEach
    fun setUp() {
        server.start()
        probe = LiteLlmModelsProbe(
            api = testRetrofit().create(LiteLlmApi::class.java),
            retryPolicy = RetryPolicy(baseDelayMs = 1),
        )
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    @Test
    fun `caps models at MAX_MODELS and deduplicates`() = runTest {
        val ids = (1..55).map { "model-$it" }
        val body = buildString {
            append("""{"data":[""")
            append(ids.joinToString(",") { """{"id":"$it"}""" })
            append(""",{"id":"model-1"}]}""")
        }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(body),
        )

        val result = probe.listModels(server.url("/").toString(), "token")

        val success = assertInstanceOf<ChatModelsResult.Success>(result)
        assertEquals(ChatLimits.MAX_MODELS, success.models.size)
        assertEquals(ChatLimits.MAX_MODELS, success.models.distinct().size)
        assertEquals("model-1", success.models.first())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `maps 401 to unauthorized failure`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))

        val result = probe.listModels(server.url("/").toString(), "token")

        val failure = assertInstanceOf<ChatModelsResult.Failure>(result)
        assertEquals(ConnectionFailure.Unauthorized, failure.failure)
    }
}
