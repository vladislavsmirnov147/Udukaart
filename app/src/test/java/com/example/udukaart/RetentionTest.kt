package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class RetentionTest {

    private val now = RETENTION_MS * 3

    private val bounds = BoundingBox(
        59.3,
        59.5,
        24.6,
        24.9
    )

    private val old = PointEntity(
        id = 1,
        latitude = 59.437,
        longitude = 24.745,
        timeMillis = now - RETENTION_MS - 1
    )

    private val fresh = old.copy(
        id = 2,
        timeMillis = now - 1000
    )

    private val outside = old.copy(
        id = 3,
        latitude = 58.37,
        longitude = 26.72
    )

    @Test
    fun oldPointExpires() {
        assertTrue(
            retentionExpired(
                old.timeMillis,
                now
            )
        )
    }

    @Test
    fun freshPointDoesNotExpire() {
        assertFalse(
            retentionExpired(
                fresh.timeMillis,
                now
            )
        )
    }

    @Test
    fun exactDeadlineExpires() {
        assertTrue(
            retentionExpired(
                now - RETENTION_MS,
                now
            )
        )
    }

    @Test
    fun beforeDeadlineDoesNotExpire() {
        assertFalse(
            retentionExpired(
                now - RETENTION_MS + 1,
                now
            )
        )
    }

    @Test
    fun futurePointDoesNotExpire() {
        assertFalse(
            retentionExpired(
                now + 1000,
                now
            )
        )
    }

    @Test
    fun pointInsideDownloadedCity() {
        assertTrue(
            retentionContains(old, bounds)
        )
    }

    @Test
    fun pointOutsideDownloadedCity() {
        assertFalse(
            retentionContains(outside, bounds)
        )
    }

    @Test
    fun onlyOldProcessedCoveredPointDeleted() {
        assertEquals(
            listOf(1L),
            retentionIds(
                listOf(old, fresh, outside),
                listOf(bounds),
                setOf(1L, 2L, 3L),
                now
            )
        )
    }

    @Test
    fun unprocessedPointIsPreserved() {
        assertTrue(
            retentionIds(
                listOf(old),
                listOf(bounds),
                emptySet(),
                now
            ).isEmpty()
        )
    }

    @Test
    fun noDownloadedCitiesPreservesPoints() {
        assertTrue(
            retentionIds(
                listOf(old),
                emptyList(),
                setOf(1L),
                now
            ).isEmpty()
        )
    }

    @Test
    fun emptyDatabaseIsSafe() {
        assertTrue(
            retentionIds(
                emptyList(),
                listOf(bounds),
                emptySet(),
                now
            ).isEmpty()
        )
    }

    @Test
    fun duplicatePointsDeletedOnce() {
        assertEquals(
            listOf(1L),
            retentionIds(
                listOf(old, old),
                listOf(bounds),
                setOf(1L),
                now
            )
        )
    }

    @Test
    fun repeatedCleanupIsSafe() {
        val points =
            listOf(old, fresh, outside)

        val processed =
            setOf(1L, 2L, 3L)

        val first = retentionIds(
            points,
            listOf(bounds),
            processed,
            now
        )

        val remaining = points.filter {
            it.id !in first
        }

        val second = retentionIds(
            remaining,
            listOf(bounds),
            processed,
            now
        )

        assertEquals(listOf(1L), first)
        assertTrue(second.isEmpty())
        assertEquals(2, remaining.size)
    }

    @Test
    fun firstLaunchNeedsCleanup() {
        assertTrue(
            retentionDue(null, now)
        )
    }

    @Test
    fun recentCleanupDoesNotNeedCatchUp() {
        assertFalse(
            retentionDue(
                now - 1000,
                now
            )
        )
    }

    @Test
    fun monthWithoutOpeningNeedsCleanup() {
        assertTrue(
            retentionDue(
                now - RETENTION_MS,
                now
            )
        )
    }
}