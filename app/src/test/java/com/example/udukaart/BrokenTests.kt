package com.example.udukaart

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class BrokenTests {

    private val segment = SegmentEntity(
        id = 1L,
        wayId = 1L,
        lengthMeters = 117.0,
        startLat = 58.3800,
        startLon = 26.7220,
        endLat = 58.3800,
        endLon = 26.7240
    )

    private val sampleTrack = listOf(
        GeoPoint(58.3800, 26.7220),
        GeoPoint(58.3800, 26.7230),
        GeoPoint(58.3800, 26.7240)
    )

    @Test
    fun matchingWorks() {
        val distantSegment = segment.copy(
            id = 2L,
            startLat = 58.3900,
            endLat = 58.3900
        )

        val result = matchPoint(
            GeoPoint(58.3801, 26.7230),
            listOf(distantSegment, segment)
        )

        assertEquals(1L, result?.id)

        assertNull(
            matchPoint(
                GeoPoint(59.0, 27.0),
                listOf(segment)
            )
        )

        assertNull(
            matchPoint(
                sampleTrack.first(),
                emptyList()
            )
        )
    }

    @Test
    fun sampleSizeWorks() {
        assertEquals(
            8,
            sampleSizeFor(4000, 3000, 300)
        )

        assertEquals(
            1,
            sampleSizeFor(300, 200, 300)
        )

        assertEquals(
            2,
            sampleSizeFor(1200, 800, 300)
        )

        assertEquals(
            8,
            sampleSizeFor(3000, 4000, 300)
        )
    }

    @Test
    fun fakeSourceWorks() = runBlocking {
        val source = FakeLocationSource(
            sampleTrack
        )

        val received = source.locations().toList()

        assertEquals(3, received.size)
        assertEquals(sampleTrack, received)

        assertEquals(
            sampleTrack.first(),
            received.first()
        )

        assertEquals(
            sampleTrack.last(),
            received.last()
        )

        assertTrue(
            FakeLocationSource(emptyList())
                .locations()
                .toList()
                .isEmpty()
        )
    }

    @Test
    fun confidenceIsFresh() {
        val now = 1_000_000L

        assertEquals(
            LocationConfidence.FRESH,
            locationConfidence(now - 30_000, now)
        )

        assertEquals(
            LocationConfidence.FRESH,
            locationConfidence(now - 60_000, now)
        )

        assertEquals(
            LocationConfidence.STALE,
            locationConfidence(now - 60_001, now)
        )

        assertEquals(
            LocationConfidence.STALE,
            locationConfidence(now - 300_000, now)
        )

        assertEquals(
            LocationConfidence.UNKNOWN,
            locationConfidence(now - 300_001, now)
        )

        assertEquals(
            LocationConfidence.UNKNOWN,
            locationConfidence(now + 1000, now)
        )
    }

    @Test
    fun formattingWorks() {
        val estonian = Locale.forLanguageTag("et-EE")
        val russian = Locale.forLanguageTag("ru-RU")

        assertEquals(
            "1,5 km",
            formatDistance(
                1500.0,
                estonian,
                DistanceUnit.METRIC
            )
        )

        assertEquals(
            "1.5 km",
            formatDistance(
                1500.0,
                Locale.US,
                DistanceUnit.METRIC
            )
        )

        assertEquals(
            "1,5 km",
            formatDistance(
                1500.0,
                russian,
                DistanceUnit.METRIC
            )
        )

        assertEquals(
            "500 m",
            formatDistance(
                500.0,
                estonian,
                DistanceUnit.METRIC
            )
        )

        assertEquals(
            "1.0 mi",
            formatDistance(
                1609.344,
                Locale.US,
                DistanceUnit.IMPERIAL
            )
        )
    }
}