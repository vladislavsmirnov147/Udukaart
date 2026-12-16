package com.example.udukaart

import android.app.Application
import android.content.Context
import androidx.room.Room
import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [33],
    application = Application::class
)
class RetentionDatabaseTest {

    private lateinit var database: UdukaartDatabase
    private lateinit var cipher: SecretCipher

    private val now = RETENTION_MS * 3

    private val oldTime =
        now - RETENTION_MS - 1000

    @Before
    fun setup() {
        val context =
            RuntimeEnvironment.getApplication()

        database = Room.inMemoryDatabaseBuilder(
            context,
            UdukaartDatabase::class.java
        ).allowMainThreadQueries().build()

        val generator =
            KeyGenerator.getInstance("AES")

        generator.init(256)

        cipher = AesSecretCipher(
            generator.generateKey()
        )
    }

    @After
    fun close() {
        database.close()
    }

    private suspend fun downloadTallinn() {
        val cityId =
            DOWNLOAD_CITY_IDS.getValue("Tallinn")

        database.networkDao().ensureCity(
            CityEntity(cityId, "Tallinn")
        )

        val bounds =
            DOWNLOAD_BOXES.getValue("Tallinn")

        for (index in tilesOf(bounds).indices) {
            database.cityDownloadDao().insertTile(
                DownloadedTile(cityId, index)
            )
        }
    }

    private suspend fun insertPoint(
        id: Long,
        time: Long,
        inside: Boolean = true
    ) {
        val bounds =
            DOWNLOAD_BOXES.getValue("Tallinn")

        val point = PointEntity(
            id = id,
            latitude = if (inside) {
                (bounds.minLat + bounds.maxLat) / 2
            } else {
                0.0
            },
            longitude = if (inside) {
                (bounds.minLon + bounds.maxLon) / 2
            } else {
                0.0
            },
            timeMillis = time
        )

        database.encryptedPointDao().insert(
            PointEncryption(cipher).encrypt(point)
        )
    }

    private fun count(table: String): Int {
        return database.openHelper
            .readableDatabase
            .query("SELECT COUNT(*) FROM $table")
            .use {
                it.moveToFirst()
                it.getInt(0)
            }
    }

    private fun pointIds(): List<Long> {
        return database.openHelper
            .readableDatabase
            .query("SELECT id FROM points ORDER BY id")
            .use { cursor ->
                val result = mutableListOf<Long>()

                while (cursor.moveToNext()) {
                    result.add(cursor.getLong(0))
                }

                result
            }
    }

    @Test
    fun deletesOnlyEligiblePoints() = runBlocking {
        downloadTallinn()

        insertPoint(1, oldTime)
        insertPoint(2, now - 1000)
        insertPoint(3, oldTime, false)
        insertPoint(4, oldTime)

        val deleted = cleanExpiredPoints(
            database,
            cipher,
            now,
            setOf(1L, 2L, 3L)
        )

        assertEquals(1, deleted)

        assertEquals(
            listOf(2L, 3L, 4L),
            pointIds()
        )

        println("Deleted points: $deleted")
        println("Remaining points: ${pointIds()}")
    }

    @Test
    fun repeatedCleanupDeletesNothing() = runBlocking {
        downloadTallinn()
        insertPoint(1, oldTime)

        val first = cleanExpiredPoints(
            database,
            cipher,
            now,
            setOf(1L)
        )

        val second = cleanExpiredPoints(
            database,
            cipher,
            now,
            setOf(1L)
        )

        assertEquals(1, first)
        assertEquals(0, second)
        assertEquals(0, count("points"))

        println("First cleanup: $first")
        println("Second cleanup: $second")
    }

    @Test
    fun emptyDatabaseIsSafe() = runBlocking {
        val deleted = cleanExpiredPoints(
            database,
            cipher,
            now,
            emptySet()
        )

        assertEquals(0, deleted)
        assertEquals(0, count("points"))
    }

    @Test
    fun cityWithoutDownloadPreservesPoint() = runBlocking {
        insertPoint(1, oldTime)

        val deleted = cleanExpiredPoints(
            database,
            cipher,
            now,
            setOf(1L)
        )

        assertEquals(0, deleted)
        assertEquals(listOf(1L), pointIds())
    }

    @Test
    fun openedMetersAndVisitsArePreserved() = runBlocking {
        downloadTallinn()

        val dao = database.networkDao()

        dao.insertWay(
            WayEntity(
                osmId = 100,
                cityId = 2
            )
        )

        dao.insertSegment(
            SegmentEntity(
                id = 100,
                wayId = 100,
                lengthMeters = 200.0
            )
        )

        dao.insertOpenedSpan(
            OpenedSpanEntity(
                segmentId = 100,
                fromM = 0.0,
                toM = 120.0,
                openedAtMillis = oldTime
            )
        )

        database.visitDao().insert(
            VisitEntity(
                startedAtMillis = oldTime,
                lastNewAtMillis = oldTime,
                endedAtMillis = oldTime + 1000,
                openedMeters = 120.0
            )
        )

        insertPoint(1, oldTime)

        val deleted = cleanExpiredPoints(
            database,
            cipher,
            now,
            setOf(1L)
        )

        assertEquals(1, deleted)
        assertEquals(0, count("points"))
        assertEquals(1, count("opened_spans"))
        assertEquals(1, count("visits"))
        assertEquals(1, count("segments"))

        val meters = database.openHelper
            .readableDatabase
            .query(
                "SELECT SUM(toM - fromM) FROM opened_spans"
            )
            .use {
                it.moveToFirst()
                it.getDouble(0)
            }

        assertEquals(120.0, meters, 0.001)

        println("Opened meters preserved: $meters")
        println("Visits preserved: ${count("visits")}")
    }

    @Test
    fun failedDecryptionPreservesDatabase() = runBlocking {
        downloadTallinn()
        insertPoint(1, oldTime)

        val generator =
            KeyGenerator.getInstance("AES")

        generator.init(256)

        val wrongCipher = AesSecretCipher(
            generator.generateKey()
        )

        var failed = false

        try {
            cleanExpiredPoints(
                database,
                wrongCipher,
                now,
                setOf(1L)
            )
        } catch (e: Exception) {
            failed = true
        }

        assertTrue(failed)
        assertEquals(listOf(1L), pointIds())
    }
}