package com.example.udukaart

import android.app.Application
import androidx.room.Room
import app.cash.turbine.test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BrokenPersistenceTest {

    private lateinit var database: UdukaartDatabase
    private lateinit var networkDao: NetworkDao
    private lateinit var statsDao: BrokenStatsDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            UdukaartDatabase::class.java
        ).allowMainThreadQueries().build()

        networkDao = database.networkDao()
        statsDao = database.brokenStatsDao()

        runBlocking {
            networkDao.insertCity(CityEntity(1, "Tallinn"))
            networkDao.insertWay(WayEntity(1, 1))
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun segmentLengthCountedOnce() = runBlocking {
        networkDao.insertSegment(
            SegmentEntity(1, 1, 100.0, "Kesklinn")
        )

        networkDao.insertOpenedSpan(
            OpenedSpanEntity(
                segmentId = 1,
                fromM = 0.0,
                toM = 20.0,
                openedAtMillis = 0L
            )
        )

        networkDao.insertOpenedSpan(
            OpenedSpanEntity(
                segmentId = 1,
                fromM = 40.0,
                toM = 70.0,
                openedAtMillis = 0L
            )
        )

        val district = statsDao.districtsInCity("Tallinn")
            .first().single()

        assertEquals(100.0, district.meters, 0.001)
        assertEquals(50.0, district.walkedMeters, 0.001)
    }

    @Test
    fun districtlessSegmentIncluded() = runBlocking {
        networkDao.insertSegment(
            SegmentEntity(1, 1, 100.0, "Kesklinn")
        )

        networkDao.insertSegment(
            SegmentEntity(2, 1, 60.0, null)
        )

        val districts = statsDao.districtsInCity("Tallinn").first()
        val coverage = statsDao.coverageOnce("Tallinn")

        assertEquals(
            coverage.totalMeters,
            districts.sumOf { it.meters },
            0.001
        )

        assertEquals(2, districts.size)

        assertEquals(
            60.0,
            districts.single { it.district == null }.meters,
            0.001
        )
    }

    @Test
    fun coverageUpdatesAfterWrite() = runBlocking {
        networkDao.insertSegment(
            SegmentEntity(1, 1, 100.0, "Kesklinn")
        )

        val stats = BrokenStats(statsDao)

        stats.coveragePercent("Tallinn").test {
            assertEquals(0.0, awaitItem(), 0.001)

            networkDao.insertOpenedSpan(
                OpenedSpanEntity(
                    segmentId = 1,
                    fromM = 0.0,
                    toM = 25.0,
                    openedAtMillis = 0L
                )
            )

            assertEquals(25.0, awaitItem(), 0.001)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun daysSortedChronologically() = runBlocking {
        networkDao.insertSegment(
            SegmentEntity(1, 1, 100.0, "Kesklinn")
        )

        networkDao.insertOpenedSpan(
            OpenedSpanEntity(
                segmentId = 1,
                fromM = 0.0,
                toM = 20.0,
                openedAtMillis = Instant.parse(
                    "2026-01-31T12:00:00Z"
                ).toEpochMilli()
            )
        )

        networkDao.insertOpenedSpan(
            OpenedSpanEntity(
                segmentId = 1,
                fromM = 30.0,
                toM = 50.0,
                openedAtMillis = Instant.parse(
                    "2026-02-01T12:00:00Z"
                ).toEpochMilli()
            )
        )

        val days = statsDao.openedByDay("Tallinn")
            .first().map { it.day }

        assertEquals(
            listOf("01.02.2026", "31.01.2026"),
            days
        )
    }
}