package com.homelab.core.network.chat

import app.cash.turbine.TurbineContext
import app.cash.turbine.testIn
import app.cash.turbine.turbineScope
import com.homelab.core.model.ChatFinishReason
import com.homelab.core.model.ChatLimits
import com.homelab.core.model.ChatStreamEvent
import com.homelab.core.model.ConnectionFailure
import com.homelab.core.model.UrlInvalidReason
import com.homelab.core.model.UrlValidation
import com.homelab.core.network.api.litellm.chat.ChatCompletionRequestDto
import com.homelab.core.network.api.litellm.chat.ChatMessageDto
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import kotlinx.serialization.json.Json
import io.mockk.mockk
import io.mockk.verify
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.sse.EventSource
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class LiteLlmChatStreamClientTest {

    private val server = MockWebServer()

    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(2, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    /** Test client with short watchdogs and tiny retry delays for fast, deterministic tests. */
    private val client = LiteLlmChatStreamClient(
        client = httpClient,
        json = json,
        firstTokenTimeoutMs = 500L,
        maxStreamDurationMs = 60_000L,
        maxMessageChars = 10,
        retryBaseDelayMs = 10L,
        validateUrl = { UrlValidation.Valid(it) },
    )

    @BeforeEach
    fun setUp() {
        server.start()
    }

    @AfterEach
    fun tearDown() {
        server.close()
    }

    private fun runTestWithTurbine(block: suspend TurbineContext.() -> Unit) = runBlocking {
        turbineScope { block() }
    }

    @Test
    fun `emits deltas and completed stop on done marker`() = runTestWithTurbine {
        server.enqueue(
            sseResponse(
                sseData("""{"choices":[{"delta":{"content":"Hi"}}]}""") +
                    sseData("""{"choices":[{"delta":{"content":" "}}]}""") +
                    sseData("""{"choices":[{"delta":{"content":"there"}}]}""") +
                    DONE,
            ),
        )

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Delta("Hi"), turbine.awaitItem())
        assertEquals(ChatStreamEvent.Delta(" "), turbine.awaitItem())
        assertEquals(ChatStreamEvent.Delta("there"), turbine.awaitItem())
        assertEquals(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false), turbine.awaitItem())
        turbine.awaitComplete()
    }

    @Test
    fun `maps finish_reason length to completed event`() = runTestWithTurbine {
        server.enqueue(
            sseResponse(
                sseData("""{"choices":[{"delta":{},"finish_reason":"length"}]}"""),
            ),
        )

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Completed(ChatFinishReason.LENGTH, truncated = true), turbine.awaitItem())
        turbine.awaitComplete()
    }

    @Test
    fun `maps finish_reason content_filter to completed event`() = runTestWithTurbine {
        server.enqueue(
            sseResponse(
                sseData("""{"choices":[{"delta":{},"finish_reason":"content_filter"}]}"""),
            ),
        )

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Completed(ChatFinishReason.CONTENT_FILTER, truncated = true), turbine.awaitItem())
        turbine.awaitComplete()
    }

    @Test
    fun `fails with timeout when first token is delayed`() = runTestWithTurbine {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBodyDelay(2, TimeUnit.SECONDS)
                .setBody(sseData("""{"choices":[{"delta":{"content":"x"}}]}""") + DONE),
        )

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Failed(ConnectionFailure.Timeout), turbine.awaitItem())
        turbine.awaitComplete()
    }

    @Test
    fun `retries up to MAX_RECONNECTS and then fails`() = runTestWithTurbine {
        repeat(ChatLimits.MAX_RECONNECTS + 1) {
            server.enqueue(MockResponse().setResponseCode(503))
        }

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Failed(ConnectionFailure.ServerError(503)), turbine.awaitItem())
        turbine.awaitComplete()
        assertEquals(ChatLimits.MAX_RECONNECTS + 1, server.requestCount)
    }

    @Test
    fun `4xx error does not retry`() = runTestWithTurbine {
        server.enqueue(MockResponse().setResponseCode(401))

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Failed(ConnectionFailure.Unauthorized), turbine.awaitItem())
        turbine.awaitComplete()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `recovers after retryable failures before exhausting reconnects`() = runTestWithTurbine {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(sseResponse(sseData("""{"choices":[{"delta":{"content":"ok"}}]}""") + DONE))

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Delta("ok"), turbine.awaitItem())
        assertEquals(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false), turbine.awaitItem())
        turbine.awaitComplete()
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `truncates content beyond MAX_MESSAGE_CHARS`() = runTestWithTurbine {
        server.enqueue(
            sseResponse(
                sseData("""{"choices":[{"delta":{"content":"12345"}}]}""") +
                    sseData("""{"choices":[{"delta":{"content":"67890"}}]}""") +
                    sseData("""{"choices":[{"delta":{"content":"EXTRA"}}]}""") +
                    DONE,
            ),
        )

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Delta("12345"), turbine.awaitItem())
        assertEquals(ChatStreamEvent.Delta("67890"), turbine.awaitItem())
        assertEquals(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = true), turbine.awaitItem())
        turbine.awaitComplete()
    }

    @Test
    fun `cancelling collection cancels event source`() = runTestWithTurbine {
        val eventSource = mockk<EventSource>(relaxUnitFun = true)
        val factory = EventSource.Factory { _, _ -> eventSource }
        val cancellingClient = LiteLlmChatStreamClient(
            client = httpClient,
            json = json,
            firstTokenTimeoutMs = 100L,
            maxStreamDurationMs = 60_000L,
            maxMessageChars = 10,
            retryBaseDelayMs = 10L,
            eventSourceFactory = factory,
            validateUrl = { UrlValidation.Valid(it) },
        )

        val turbine = cancellingClient.stream("https://example.com/", "token", request()).testIn(this)

        turbine.cancelAndIgnoreRemainingEvents()

        verify { eventSource.cancel() }
    }

    @Test
    fun `ignores keep-alive, empty data, null content and chunks without choices`() = runTestWithTurbine {
        server.enqueue(
            sseResponse(
                "\n" +
                    sseData("""{"choices":[]}""") +
                    ":keep-alive\n\n" +
                    sseData("""{"choices":[{"delta":{}}]}""") +
                    sseData("""{"choices":[{"delta":{"content":"ok"}}]}""") +
                    DONE,
            ),
        )

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Delta("ok"), turbine.awaitItem())
        assertEquals(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false), turbine.awaitItem())
        turbine.awaitComplete()
    }

    @Test
    fun `maps finish_reason stop to completed stop`() = runTestWithTurbine {
        server.enqueue(
            sseResponse(
                sseData("""{"choices":[{"delta":{},"finish_reason":"stop"}]}"""),
            ),
        )

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Completed(ChatFinishReason.STOP, truncated = false), turbine.awaitItem())
        turbine.awaitComplete()
    }

    @Test
    fun `abrupt disconnect after first token emits Completed UNKNOWN with truncated true`() = runTestWithTurbine {
        server.enqueue(
            sseResponse(
                sseData("""{"choices":[{"delta":{"content":"x"}}]}"""),
            ),
        )

        val turbine = client.stream(server.url("/").toString(), "token", request()).testIn(this)

        assertEquals(ChatStreamEvent.Delta("x"), turbine.awaitItem())
        assertEquals(ChatStreamEvent.Completed(ChatFinishReason.UNKNOWN, truncated = true), turbine.awaitItem())
        turbine.awaitComplete()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `blank bearer token emits Failed MissingCredentials`() = runTestWithTurbine {
        val turbine = client.stream(server.url("/").toString(), "", request()).testIn(this)

        assertEquals(ChatStreamEvent.Failed(ConnectionFailure.MissingCredentials), turbine.awaitItem())
        turbine.awaitComplete()
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `invalid base url emits Failed InvalidUrl`() = runTestWithTurbine {
        val validatingClient = LiteLlmChatStreamClient(
            client = httpClient,
            json = json,
            firstTokenTimeoutMs = 100L,
            maxStreamDurationMs = 60_000L,
            maxMessageChars = 10,
            retryBaseDelayMs = 10L,
            validateUrl = { UrlValidation.Invalid(UrlInvalidReason.NOT_HTTPS) },
        )

        val turbine = validatingClient.stream(server.url("/").toString(), "token", request()).testIn(this)

        val event = turbine.awaitItem() as ChatStreamEvent.Failed
        assertEquals(ConnectionFailure.InvalidUrl(UrlInvalidReason.NOT_HTTPS), event.failure)
        turbine.awaitComplete()
        assertEquals(0, server.requestCount)
    }

    private fun request() = ChatCompletionRequestDto(
        model = "gpt-4",
        messages = listOf(ChatMessageDto(role = "user", content = "hi")),
        stream = true,
    )

    private fun sseResponse(body: String): MockResponse = MockResponse()
        .setHeader("Content-Type", "text/event-stream")
        .setHeader("Cache-Control", "no-cache")
        .setBody(body)

    private fun sseData(json: String): String = "data: $json\n\n"

    private companion object {
        const val DONE = "data: [DONE]\n\n"
    }
}
