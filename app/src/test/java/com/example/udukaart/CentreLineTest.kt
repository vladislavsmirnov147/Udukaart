package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class CentreLineTest {

    @Test
    fun onlyOneSide() {
        val result = centreIntersection(
            listOf(CentreRange(0.0, 50.0)),
            emptyList()
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun partialIntersection() {
        val result = centreIntersection(
            listOf(CentreRange(0.0, 50.0)),
            listOf(CentreRange(30.0, 80.0))
        )

        assertEquals(
            listOf(CentreRange(30.0, 50.0)),
            result
        )
    }

    @Test
    fun twoPieces() {
        val result = centreIntersection(
            listOf(
                CentreRange(0.0, 20.0),
                CentreRange(40.0, 60.0)
            ),
            listOf(CentreRange(10.0, 50.0))
        )

        assertEquals(
            listOf(
                CentreRange(10.0, 20.0),
                CentreRange(40.0, 50.0)
            ),
            result
        )
    }

    @Test
    fun touchingRangesMerge() {
        val result = mergeCentreRanges(
            listOf(
                CentreRange(0.0, 20.0),
                CentreRange(20.0, 40.0)
            )
        )

        assertEquals(
            listOf(CentreRange(0.0, 40.0)),
            result
        )
    }

    @Test
    fun repeatedProcessing() {
        val ranges = listOf(
            CentreRange(0.0, 20.0),
            CentreRange(10.0, 40.0)
        )

        val first = mergeCentreRanges(ranges)

        assertEquals(
            first,
            mergeCentreRanges(first)
        )
    }

    @Test
    fun projectionStopsAtEnd() {
        val centre = SegmentEntity(
            id = 1L,
            wayId = 1L,
            lengthMeters = 100.0,
            startLat = 59.0,
            startLon = 24.0,
            endLat = 59.001,
            endLon = 24.0
        )

        val result = projectCentreRange(
            centre,
            GeoPoint(59.0005, 24.0001),
            GeoPoint(59.002, 24.0001)
        )

        assertNotNull(result)

        assertEquals(
            100.0,
            result!!.range.toM,
            0.001
        )
    }
}