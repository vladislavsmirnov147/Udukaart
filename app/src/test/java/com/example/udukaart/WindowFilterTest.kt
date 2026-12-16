package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class WindowFilterTest {

    private fun point(
        meters: Double,
        seconds: Long,
        accuracy: Float = 5f
    ): TrackPoint {
        return TrackPoint(
            latitude = 59.4 + meters / 111195.0,
            longitude = 24.7,
            accuracyMeters = accuracy,
            timeMillis = seconds * 1000L
        )
    }

    private fun jumpTrack() = listOf(
        point(0.0, 0),
        point(30.0, 20),
        point(5.0, 40)
    )

    @Test
    fun emptyTrack() {
        assertTrue(
            windowFilter(emptyList()).isEmpty()
        )
    }

    @Test
    fun singlePoint() {
        val points = listOf(point(0.0, 0))
        assertEquals(points, windowFilter(points))
    }

    @Test
    fun twoPoints() {
        val points = listOf(
            point(0.0, 0),
            point(5.0, 5)
        )

        assertEquals(points, windowFilter(points))
    }

    @Test
    fun straightTrackIsPreserved() {
        val points = listOf(
            point(0.0, 0),
            point(5.0, 5),
            point(10.0, 10)
        )

        assertEquals(points, filterTrack(points))
    }

    @Test
    fun pairFilterAcceptsIsolatedJump() {
        val points = jumpTrack()

        assertEquals(
            3,
            pairFilter(points).size
        )
    }

    @Test
    fun windowFilterRemovesJump() {
        val points = jumpTrack()

        assertEquals(
            listOf(points.first(), points.last()),
            filterTrack(points)
        )
    }

    @Test
    fun firstPointIsPreserved() {
        val points = jumpTrack()

        assertEquals(
            points.first(),
            windowFilter(points).first()
        )
    }

    @Test
    fun lastPointIsPreserved() {
        val points = jumpTrack()

        assertEquals(
            points.last(),
            windowFilter(points).last()
        )
    }

    @Test
    fun inaccuratePointIsRejected() {
        val points = listOf(
            point(0.0, 0),
            point(5.0, 5, 100f)
        )

        assertEquals(
            1,
            pairFilter(points).size
        )
    }

    @Test
    fun fastMovementIsRejected() {
        assertFalse(
            pairAccepts(
                point(0.0, 0),
                point(100.0, 1)
            )
        )
    }
}