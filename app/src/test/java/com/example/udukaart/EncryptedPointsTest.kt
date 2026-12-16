package com.example.udukaart

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import javax.crypto.KeyGenerator
import kotlin.system.measureNanoTime

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34],
    application = Application::class
)
class EncryptedPointsTest {

    private val cipher = AesSecretCipher(
        KeyGenerator.getInstance("AES").apply {
            init(256)
        }.generateKey()
    )

    private val encryption = PointEncryption(cipher)

    private val plainCipher = object : SecretCipher {
        override fun encryptToBase64(
            plain: String
        ): String = plain

        override fun decryptFromBase64(
            stored: String
        ): String = stored
    }

    private val point = PointEntity(
        id = 1,
        latitude = 59.437012,
        longitude = 24.753612,
        timeMillis = 1794589331000L,
        bearing = 90f,
        accuracyMeters = 5f
    )

    private fun contains(
        bytes: ByteArray,
        target: ByteArray
    ): Boolean {
        if (target.size > bytes.size) {
            return false
        }

        return (0..bytes.size - target.size).any { start ->
            target.indices.all { offset ->
                bytes[start + offset] == target[offset]
            }
        }
    }

    private fun containsCoordinate(
        file: File,
        coordinate: Double
    ): Boolean {
        val bytes = file.readBytes()

        val text = coordinate.toString().toByteArray()

        val real = ByteBuffer.allocate(8)
            .putDouble(coordinate)
            .array()

        return contains(bytes, text) ||
                contains(bytes, real)
    }

    @Test
    fun coordinatesAreEncrypted() {
        val encrypted = encryption.encrypt(point)

        assertNotEquals(
            point.latitude.toString(),
            encrypted.latitude
        )

        assertNotEquals(
            point.longitude.toString(),
            encrypted.longitude
        )

        assertEquals(
            point,
            encryption.decrypt(encrypted)
        )

        assertEquals(
            point.timeMillis,
            encrypted.timeMillis
        )

        assertEquals(
            point.accuracyMeters,
            encrypted.accuracyMeters
        )
    }

    @Test
    fun randomIvChangesCiphertext() {
        val first = encryption.encrypt(point)
        val second = encryption.encrypt(point)

        assertNotEquals(
            first.latitude,
            second.latitude
        )

        assertNotEquals(
            first.longitude,
            second.longitude
        )
    }

    @Test
    fun searchUsesCellsAndExactCoordinates() {
        val points = listOf(
            point,
            point.copy(
                id = 2,
                latitude = 59.4399
            ),
            point.copy(
                id = 3,
                latitude = 58.380121
            )
        ).map {
            encryption.encrypt(it)
        }

        val bounds = BoundingBox(
            minLat = 59.436,
            maxLat = 59.438,
            minLon = 24.752,
            maxLon = 24.755
        )

        val min = pointCell(
            bounds.minLat,
            bounds.minLon
        )

        val max = pointCell(
            bounds.maxLat,
            bounds.maxLon
        )

        val candidates = points.filter {
            it.latitudeCell in
                    min.latitudeCell..max.latitudeCell &&
                    it.longitudeCell in
                    min.longitudeCell..max.longitudeCell
        }

        val result = encryption.search(
            candidates,
            bounds
        )

        assertEquals(2, candidates.size)
        assertEquals(1, result.size)
        assertEquals(point, result.first())

        println("Candidates: ${candidates.size}")
        println("Exact results: ${result.size}")
    }

    @Test
    fun migrationRemovesPlainCoordinates() {
        val context =
            RuntimeEnvironment.getApplication()

        val name = "kt12-migration-test.db"

        context.deleteDatabase(name)

        val helper =
            FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration
                    .builder(context)
                    .name(name)
                    .callback(
                        object :
                            SupportSQLiteOpenHelper.Callback(6) {

                            override fun onCreate(
                                db: androidx.sqlite.db.SupportSQLiteDatabase
                            ) {
                                db.execSQL(
                                    """
                                    CREATE TABLE points (
                                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                        latitude REAL NOT NULL,
                                        longitude REAL NOT NULL,
                                        timeMillis INTEGER NOT NULL,
                                        bearing REAL
                                    )
                                    """.trimIndent()
                                )
                            }

                            override fun onUpgrade(
                                db: androidx.sqlite.db.SupportSQLiteDatabase,
                                oldVersion: Int,
                                newVersion: Int
                            ) {
                            }
                        }
                    )
                    .build()
            )

        try {
            val db = helper.writableDatabase

            db.query("PRAGMA journal_mode = DELETE").use {
                it.moveToFirst()
            }

            db.execSQL(
                """
                INSERT INTO points
                (id, latitude, longitude, timeMillis, bearing)
                VALUES (?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>(
                    point.id,
                    point.latitude,
                    point.longitude,
                    point.timeMillis,
                    point.bearing
                )
            )

            val file = context.getDatabasePath(name)

            val beforeLat = containsCoordinate(
                file,
                point.latitude
            )

            val beforeLon = containsCoordinate(
                file,
                point.longitude
            )

            assertTrue(beforeLat)
            assertTrue(beforeLon)

            db.beginTransaction()

            try {
                pointMigration(cipher).migrate(db)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }

            db.query(
                "SELECT latitude, longitude FROM points"
            ).use {
                assertTrue(it.moveToFirst())

                assertEquals(
                    point.latitude,
                    cipher.decryptFromBase64(
                        it.getString(0)
                    ).toDouble(),
                    0.0
                )

                assertEquals(
                    point.longitude,
                    cipher.decryptFromBase64(
                        it.getString(1)
                    ).toDouble(),
                    0.0
                )
            }

            db.execSQL("VACUUM")

            helper.close()

            val afterLat = containsCoordinate(
                file,
                point.latitude
            )

            val afterLon = containsCoordinate(
                file,
                point.longitude
            )

            println("Before migration latitude: $beforeLat")
            println("Before migration longitude: $beforeLon")
            println("After migration latitude: $afterLat")
            println("After migration longitude: $afterLon")

            assertFalse(afterLat)
            assertFalse(afterLon)

        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

    private fun writePoints(
        file: File,
        selectedCipher: SecretCipher,
        count: Int
    ): Double {
        val db = SQLiteDatabase.openOrCreateDatabase(
            file,
            null
        )

        val converter = PointEncryption(
            selectedCipher
        )

        try {
            db.execSQL(
                """
                CREATE TABLE points (
                    latitude TEXT,
                    longitude TEXT,
                    latitudeCell INTEGER,
                    longitudeCell INTEGER,
                    timeMillis INTEGER,
                    accuracyMeters REAL
                )
                """.trimIndent()
            )

            val elapsed = measureNanoTime {
                db.beginTransaction()

                try {
                    repeat(count) { index ->
                        val encrypted = converter.encrypt(
                            point.copy(
                                timeMillis =
                                    point.timeMillis + index
                            )
                        )

                        db.execSQL(
                            """
                            INSERT INTO points
                            VALUES (?, ?, ?, ?, ?, ?)
                            """.trimIndent(),
                            arrayOf<Any?>(
                                encrypted.latitude,
                                encrypted.longitude,
                                encrypted.latitudeCell,
                                encrypted.longitudeCell,
                                encrypted.timeMillis,
                                encrypted.accuracyMeters
                            )
                        )
                    }

                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }

            return elapsed / 1_000_000.0
        } finally {
            db.close()
        }
    }

    @Test
    fun fileScanAndWritePerformance() {
        val context =
            RuntimeEnvironment.getApplication()

        val plain = File.createTempFile(
            "kt12-plain",
            ".db",
            context.cacheDir
        )

        val encrypted = File.createTempFile(
            "kt12-encrypted",
            ".db",
            context.cacheDir
        )

        try {
            val plainMs = writePoints(
                plain,
                plainCipher,
                1000
            )

            val encryptedMs = writePoints(
                encrypted,
                cipher,
                1000
            )

            assertTrue(
                containsCoordinate(
                    plain,
                    point.latitude
                )
            )

            assertTrue(
                containsCoordinate(
                    plain,
                    point.longitude
                )
            )

            assertFalse(
                containsCoordinate(
                    encrypted,
                    point.latitude
                )
            )

            assertFalse(
                containsCoordinate(
                    encrypted,
                    point.longitude
                )
            )

            println("Plain coordinates found: true")
            println("Encrypted coordinates found: false")
            println("1000 plain points: $plainMs ms")
            println("1000 encrypted points: $encryptedMs ms")
            println(
                "Encryption overhead: " +
                        "${encryptedMs - plainMs} ms"
            )

        } finally {
            plain.delete()
            encrypted.delete()
        }
    }
}