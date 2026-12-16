package com.example.udukaart

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.system.measureNanoTime

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34],
    application = android.app.Application::class
)
class SpatialIndexTest {

    private lateinit var database: UdukaartDatabase
    private lateinit var spatialIndex: SpatialIndex

    @Before
    fun setup() {
        val context: Context = RuntimeEnvironment.getApplication()

        database = Room.inMemoryDatabaseBuilder(
            context,
            UdukaartDatabase::class.java
        ).build()

        spatialIndex = SpatialIndex(database)

        runBlocking {
            database.networkDao().insertCity(
                CityEntity(1, "Tartu")
            )

            database.networkDao().insertWay(
                WayEntity(1, 1)
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun segment(
        id: Long,
        latitude: Double,
        longitude: Double
    ): SegmentEntity {
        return SegmentEntity(
            id = id,
            wayId = 1,
            lengthMeters = 100.0,
            startLat = latitude,
            startLon = longitude,
            endLat = latitude + 0.0005,
            endLon = longitude
        )
    }

    @Test
    fun boundingBoxIsCorrect() {
        val bounds = segmentBounds(
            GeoPoint(58.4, 26.8),
            GeoPoint(58.3, 26.7)
        )

        assertEquals(58.3, bounds.minLat, 0.000001)
        assertEquals(58.4, bounds.maxLat, 0.000001)
        assertEquals(26.7, bounds.minLon, 0.000001)
        assertEquals(26.8, bounds.maxLon, 0.000001)
    }

    @Test
    fun metersToDegreesIsCorrect() {
        assertEquals(
            1.0,
            metersToLatitudeDegrees(111320.0),
            0.000001
        )

        assertEquals(
            2.0,
            metersToLongitudeDegrees(111320.0, 60.0),
            0.000001
        )
    }

    @Test
    fun searchRectangleUsesRadius() {
        val point = GeoPoint(58.38, 26.72)
        val bounds = searchBounds(point, 100.0)

        val latDelta = metersToLatitudeDegrees(100.0)
        val lonDelta = metersToLongitudeDegrees(
            100.0,
            point.latitude
        )

        assertEquals(
            point.latitude - latDelta,
            bounds.minLat,
            0.000001
        )

        assertEquals(
            point.latitude + latDelta,
            bounds.maxLat,
            0.000001
        )

        assertEquals(
            point.longitude - lonDelta,
            bounds.minLon,
            0.000001
        )

        assertEquals(
            point.longitude + lonDelta,
            bounds.maxLon,
            0.000001
        )
    }

    @Test
    fun farSegmentIsExcluded() = runBlocking {
        spatialIndex.insertSegment(
            segment(1, 58.38, 26.72)
        )

        spatialIndex.insertSegment(
            segment(2, 59.43, 24.75)
        )

        val point = GeoPoint(58.38, 26.72)

        val candidates = spatialIndex.candidateIds(
            point,
            100.0
        )

        assertTrue(candidates.contains(1L))
        assertFalse(candidates.contains(2L))

        val result = spatialIndex.nearbySegments(
            point,
            100.0
        )

        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun deletionKeepsTablesConsistent() = runBlocking {
        spatialIndex.insertSegment(
            segment(1, 58.38, 26.72)
        )

        assertEquals(
            1,
            database.networkDao().segmentCount()
        )

        assertEquals(
            1,
            database.spatialIndexDao().count()
        )

        spatialIndex.deleteSegment(1)

        assertEquals(
            0,
            database.networkDao().segmentCount()
        )

        assertEquals(
            0,
            database.spatialIndexDao().count()
        )
    }

    @Test
    fun exactDistanceFiltersCandidates() = runBlocking {
        val point = GeoPoint(58.38, 26.72)

        val latitude = point.latitude +
                metersToLatitudeDegrees(80.0)

        val longitude = point.longitude +
                metersToLongitudeDegrees(
                    80.0,
                    point.latitude
                )

        spatialIndex.insertSegment(
            segment(1, latitude, longitude)
        )

        assertTrue(
            spatialIndex.candidateIds(
                point,
                100.0
            ).contains(1L)
        )

        assertTrue(
            spatialIndex.nearbySegments(
                point,
                100.0
            ).isEmpty()
        )
    }

    @Test
    fun benchmark10000Segments() = runBlocking {
        for (i in 0 until 10000) {
            val latitude = 58.30 + (i / 100) * 0.001
            val longitude = 26.60 + (i % 100) * 0.001

            spatialIndex.insertSegment(
                segment(
                    i.toLong() + 1,
                    latitude,
                    longitude
                )
            )
        }

        val point = GeoPoint(58.35, 26.65)
        val radius = 100.0

        assertEquals(
            10000,
            database.networkDao().segmentCount()
        )

        assertEquals(
            10000,
            database.spatialIndexDao().count()
        )

        spatialIndex.naiveSearch(point, radius)
        spatialIndex.nearbySegments(point, radius)

        var naiveResult = emptyList<SegmentEntity>()
        var indexedResult = emptyList<SegmentEntity>()

        val naiveTime = measureNanoTime {
            repeat(5) {
                naiveResult = spatialIndex.naiveSearch(
                    point,
                    radius
                )
            }
        } / 5.0 / 1000000.0

        val indexedTime = measureNanoTime {
            repeat(5) {
                indexedResult = spatialIndex.nearbySegments(
                    point,
                    radius
                )
            }
        } / 5.0 / 1000000.0

        assertEquals(
            naiveResult.map { it.id }.toSet(),
            indexedResult.map { it.id }.toSet()
        )

        val candidates = spatialIndex.candidateIds(
            point,
            radius
        )

        println("Segments: 10000")
        println("Candidates: ${candidates.size}")
        println("Results: ${indexedResult.size}")
        println("Naive search: $naiveTime ms")
        println("Indexed search: $indexedTime ms")
        println("Speedup: ${naiveTime / indexedTime}x")
    }
}