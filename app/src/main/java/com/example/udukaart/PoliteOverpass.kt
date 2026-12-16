package com.example.udukaart

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Test

class PoliteOverpassTest {

    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun cleanup() {
        server.shutdown()
    }

    private fun client(
        wait: suspend (Long) -> Unit = {}
    ): PoliteOverpass {
        return PoliteOverpass(
            api = buildPreviewApi(
                server.url("/").toString()
            ),
            wait = wait,
            jitter = { 0L },
            clock = { 0L },
            logger = {}
        )
    }

    @Test
    fun successOnThirdAttempt() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(503)
        )

        server.enqueue(
            MockResponse().setResponseCode(503)
        )

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"elements":[]}""")
        )

        val waits = mutableListOf<Long>()

        val api = client {
            waits.add(it)
        }

        val result = api.interpreter(
            previewQuery(TALLINN_BOX)
        )

        assertTrue(result.elements.isEmpty())
        assertEquals(3, server.requestCount)
        assertEquals(listOf(1000L, 2000L), waits)
    }

    @Test
    fun badRequestIsNotRetried() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(400)
        )

        val result = safeCall {
            client().interpreter(
                previewQuery(TALLINN_BOX)
            )
        }

        assertEquals(
            NetworkResult.HttpError(400),
            result
        )

        assertEquals(1, server.requestCount)
    }

    @Test
    fun invalidJsonIsNotRetried() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("invalid json")
        )

        val result = safeCall {
            client().interpreter(
                previewQuery(TALLINN_BOX)
            )
        }

        assertEquals(
            NetworkResult.ParseError,
            result
        )

        assertEquals(1, server.requestCount)
    }

    @Test
    fun cancellationStopsRetry() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(503)
        )

        val waiting = CompletableDeferred<Unit>()
        val never = CompletableDeferred<Unit>()

        val api = client {
            waiting.complete(Unit)
            never.await()
        }

        val job = launch {
            api.interpreter(
                previewQuery(TALLINN_BOX)
            )
        }

        kotlinx.coroutines.withTimeout(10000L) {
            waiting.await()
        }

        job.cancelAndJoin()

        assertEquals(1, server.requestCount)
    }

    @Test
    fun retryAfterHasPriority() {
        assertEquals(
            5000L,
            retryDelay(
                code = 429,
                attempt = 1,
                retryAfterMs = 5000L
            )
        )
    }

    @Test
    fun excessiveRetryAfterIsRejected() {
        assertNull(
            retryDelay(
                code = 429,
                attempt = 1,
                retryAfterMs = NETWORK_TIMEOUT_MS + 1
            )
        )
    }

    @Test
    fun retryLimitIsRespected() {
        assertNull(
            retryDelay(
                code = 503,
                attempt = MAX_ATTEMPTS
            )
        )
    }

    @Test
    fun connectionErrorCanBeRetried() {
        assertEquals(
            1000L,
            retryDelay(
                code = null,
                attempt = 1
            )
        )
    }
}