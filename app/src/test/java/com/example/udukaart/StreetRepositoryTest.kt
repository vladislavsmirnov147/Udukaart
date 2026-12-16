package com.example.udukaart

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class StreetRepositoryTest {

    @Test
    fun emptyRepositoryReturnsNullForAnyId() = runBlocking {
        val repository: StreetRepository = EmptyStreetRepository()

        assertNull(repository.streetById(2L))
        assertNull(repository.streetById(999L))
    }

    @Test
    fun emptyRepositoryReturnsEmptyStreetList() = runBlocking {
        val repository: StreetRepository = EmptyStreetRepository()

        assertTrue(repository.streets("Tartu").first().isEmpty())
    }

    @Test
    fun failingRepositoryThrowsExceptionForStreetId() = runBlocking {
        val repository: StreetRepository = FailingStreetRepository()

        try {
            repository.streetById(2L)
            fail("Expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals(
                "Tänava laadimine ebaõnnestus.",
                e.message
            )
        }
    }

    @Test
    fun failingRepositoryThrowsExceptionForStreetList() = runBlocking {
        val repository: StreetRepository = FailingStreetRepository()

        try {
            repository.streets("Tartu").first()
            fail("Expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals(
                "Tänavate laadimine ebaõnnestus.",
                e.message
            )
        }
    }

    @Test
    fun fakeRepositoryReturnsKuuniForIdTwo() = runBlocking {
        val repository: StreetRepository = FakeStreetRepository()

        assertEquals("Küüni", repository.streetById(2L)?.name)
    }

    @Test
    fun fakeRepositoryReturnsNullForUnknownId() = runBlocking {
        val repository: StreetRepository = FakeStreetRepository()

        assertNull(repository.streetById(999L))
    }
}