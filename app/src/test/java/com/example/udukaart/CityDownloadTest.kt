package com.example.udukaart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CityDownloadTest {

    @Test
    fun connectionErrorMessage() {
        assertEquals(
            R.string.download_connection,
            downloadError(NetworkResult.ConnectionError)
        )
    }

    @Test
    fun timeoutMessage() {
        assertEquals(
            R.string.download_timeout,
            downloadError(NetworkResult.Timeout)
        )
    }

    @Test
    fun parseErrorMessage() {
        assertEquals(
            R.string.download_parse,
            downloadError(NetworkResult.ParseError)
        )
    }

    @Test
    fun unknownErrorMessage() {
        assertEquals(
            R.string.download_unknown,
            downloadError(NetworkResult.UnknownError(null))
        )
    }

    @Test
    fun httpErrorsHaveDifferentMessages() {
        val busy = downloadError(NetworkResult.HttpError(429))
        val server = downloadError(NetworkResult.HttpError(503))
        val request = downloadError(NetworkResult.HttpError(400))

        assertEquals(R.string.download_busy, busy)
        assertEquals(R.string.download_server, server)
        assertEquals(R.string.download_request, request)

        assertNotEquals(busy, server)
        assertNotEquals(server, request)
        assertNotEquals(busy, request)
    }

    @Test
    fun progressContainsSavedAndTotal() {
        val state = CityDownloadState.Loading(3, 10)

        assertEquals(3, state.saved)
        assertEquals(10, state.total)
    }

    @Test
    fun successMessage() {
        assertEquals(
            R.string.download_ready,
            downloadError(NetworkResult.Success(Unit))
        )
    }
}