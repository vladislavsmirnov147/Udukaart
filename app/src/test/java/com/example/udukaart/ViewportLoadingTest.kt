package com.example.udukaart

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34],
    application = android.app.Application::class
)
class ViewportLoadingTest {

    private fun createNetwork(): List<SegmentEntity> =
        List(20000) { index ->
            val lat =
                59.4 + (index / 200) * 0.0005

            val lon =
                24.7 + (index % 200) * 0.0005

            SegmentEntity(
                id = index.toLong() + 1,
                wayId = 1L,
                lengthMeters = 30.0,
                startLat = lat,
                startLon = lon,
                endLat = lat + 0.0002,
                endLon = lon
            )
        }

    private fun usedMemory(): Long {
        System.gc()
        Thread.sleep(100)

        val runtime = Runtime.getRuntime()

        return runtime.totalMemory() -
                runtime.freeMemory()
    }

    private fun elapsed(
        start: Long
    ): Double =
        (System.nanoTime() - start) / 1000000.0

    @Test
    fun viewportExpansion() {
        val original = BoundingBox(
            59.4,
            59.41,
            24.7,
            24.71
        )

        val expanded = expandViewport(
            original,
            100.0
        )

        assertTrue(
            expanded.minLat < original.minLat
        )

        assertTrue(
            expanded.maxLat > original.maxLat
        )

        assertTrue(
            expanded.minLon < original.minLon
        )

        assertTrue(
            expanded.maxLon > original.maxLon
        )
    }

    @Test
    fun gridMatchesNaiveSearch() {
        val segments = createNetwork()

        val point = GeoPoint(
            59.405,
            24.705
        )

        val expected = segments.filter {
            distanceToSegment(point, it) <= 25.0
        }.map {
            it.id
        }.toSet()

        val actual = ViewportGrid(segments)
            .nearby(point, 25.0)
            .map {
                it.id
            }.toSet()

        assertEquals(expected, actual)
    }

    @Test
    fun benchmarkAndCache() = runBlocking {
        val context: Context =
            RuntimeEnvironment.getApplication()

        val database = Room.inMemoryDatabaseBuilder(
            context,
            UdukaartDatabase::class.java
        ).build()

        try {
            val dao = database.networkDao()

            dao.insertCity(
                CityEntity(1L, "Tallinn")
            )

            dao.insertWay(
                WayEntity(1L, 1L)
            )

            dao.insertViewportSegments(
                createNetwork()
            )

            assertEquals(
                20000,
                dao.segmentCount()
            )

            val route = List(100) {
                GeoPoint(
                    59.405 + it * 0.00001,
                    24.705
                )
            }

            val bounds = BoundingBox(
                59.403,
                59.408,
                24.703,
                24.708
            )

            var all: List<SegmentEntity> =
                emptyList()

            val memoryBeforeNaive =
                usedMemory()

            all = dao.allSegments()

            val naiveMemory =
                usedMemory() - memoryBeforeNaive

            val naiveStart =
                System.nanoTime()

            val naiveResults = route.map { point ->
                all.filter {
                    distanceToSegment(point, it) <= 25.0
                }.map {
                    it.id
                }.toSet()
            }

            val naiveTime =
                elapsed(naiveStart)

            var grid: ViewportGrid? = null

            val memoryBeforeGrid =
                usedMemory()

            grid = ViewportGrid(all)

            val gridMemory =
                naiveMemory +
                        usedMemory() - memoryBeforeGrid

            val gridStart =
                System.nanoTime()

            val gridResults = route.map { point ->
                requireNotNull(grid)
                    .nearby(point, 25.0)
                    .map {
                        it.id
                    }.toSet()
            }

            val gridTime =
                elapsed(gridStart)

            assertEquals(
                naiveResults,
                gridResults
            )

            grid = null
            all = emptyList()

            val loader = ViewportLoader(dao)

            val memoryBeforeViewport =
                usedMemory()

            val loadingStart =
                System.nanoTime()

            val viewport = loader.load(bounds)

            val loadingTime =
                elapsed(loadingStart)

            val viewportMemory =
                usedMemory() - memoryBeforeViewport

            val viewportStart =
                System.nanoTime()

            val viewportResults = route.map { point ->
                viewport.grid.nearby(
                    point,
                    25.0
                ).map {
                    it.id
                }.toSet()
            }

            val viewportTime =
                elapsed(viewportStart)

            assertEquals(
                naiveResults,
                viewportResults
            )

            assertTrue(
                viewport.segments.size < 20000
            )

            loader.load(bounds)

            assertEquals(
                1,
                loader.queryCount
            )

            val plan = withContext(Dispatchers.IO) {
                val rows = mutableListOf<String>()

                database.openHelper.readableDatabase.query(
                    """
                    EXPLAIN QUERY PLAN
                    SELECT * FROM segments
                    WHERE startLat BETWEEN 59.403 AND 59.408
                    AND startLon BETWEEN 24.703 AND 24.708
                    """.trimIndent()
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        rows.add(cursor.getString(3))
                    }
                }

                rows
            }

            assertTrue(
                plan.any {
                    it.contains(
                        "index_segments_startLat_startLon"
                    )
                }
            )

            println("KT11 BENCHMARK")
            println("Network: 20000 segments")
            println("Route: 100 points")
            println("Naive time ms: $naiveTime")
            println("Naive memory bytes: $naiveMemory")
            println("Grid time ms: $gridTime")
            println("Grid memory bytes: $gridMemory")
            println("Viewport loading ms: $loadingTime")
            println("Viewport matching ms: $viewportTime")
            println("Viewport memory bytes: $viewportMemory")
            println("Viewport segments: ${viewport.segments.size}")
            println("Viewport queries: ${loader.queryCount}")
            println("Query plan: $plan")
            println("Java: ${System.getProperty("java.version")}")
            println("OS: ${System.getProperty("os.name")}")
            println("CPU: ${System.getenv("PROCESSOR_IDENTIFIER")}")

            Unit
        } finally {
            database.close()
        }
    }

    @Test
    fun segmentCrossingViewportEdgeIsLoaded() = runBlocking {
        val context: Context =
            RuntimeEnvironment.getApplication()

        val database = Room.inMemoryDatabaseBuilder(
            context,
            UdukaartDatabase::class.java
        ).build()

        try {
            val dao = database.networkDao()

            dao.insertCity(
                CityEntity(1L, "Tallinn")
            )

            dao.insertWay(
                WayEntity(1L, 1L)
            )

            dao.insertSegment(
                SegmentEntity(
                    id = 1L,
                    wayId = 1L,
                    lengthMeters = 400.0,
                    startLat = 59.397,
                    startLon = 24.705,
                    endLat = 59.4005,
                    endLon = 24.705
                )
            )

            val loader = ViewportLoader(dao)

            val viewport = loader.load(
                BoundingBox(
                    59.4,
                    59.41,
                    24.7,
                    24.71
                )
            )

            assertTrue(
                viewport.segments.any {
                    it.id == 1L
                }
            )

            Unit
        } finally {
            database.close()
        }
    }
}