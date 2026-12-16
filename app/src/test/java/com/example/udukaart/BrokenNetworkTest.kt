package com.example.udukaart

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrokenNetworkTest {

    @Test
    fun eastWestLengthIsCorrect() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody(
                        """
                        {
                            "elements": [
                                {
                                    "id": 1,
                                    "geometry": [
                                        {"lat": 59.4, "lon": 24.7},
                                        {"lat": 59.4, "lon": 24.71}
                                    ]
                                }
                            ]
                        }
                        """.trimIndent()
                    )
            )

            server.start()

            val api = buildPreviewApi(server.url("/").toString())
            val preview = BrokenPreview(api)

            val result = preview.networkKm(
                listOf(BoundingBox(59.3, 59.5, 24.6, 24.8))
            )

            assertTrue(result is NetworkResult.Success)

            val km = (result as NetworkResult.Success).data

            assertEquals(0.566, km, 0.01)
        }
    }

    @Test
    fun requestUsesCorrectCoordinateOrder() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"elements":[]}""")
            )

            server.start()

            val api = buildPreviewApi(server.url("/").toString())
            val box = BoundingBox(59.3, 59.5, 24.6, 24.8)

            api.interpreter(previewQuery(box))

            val request = server.takeRequest()
            val body = request.body.readUtf8()

            assertEquals("POST", request.method)
            assertEquals("/api/interpreter", request.path)
            assertTrue(
                request.getHeader("Content-Type")
                    ?.startsWith("text/plain") == true
            )
            assertTrue(
                body.contains("(59.3,24.6,59.5,24.8)")
            )
        }
    }
}