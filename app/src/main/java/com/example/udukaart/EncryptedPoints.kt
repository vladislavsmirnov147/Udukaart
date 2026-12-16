package com.example.udukaart

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlin.math.floor

const val POINT_CELL_SIZE = 0.01

data class PointCell(
    val latitudeCell: Int,
    val longitudeCell: Int
)

fun pointCell(
    latitude: Double,
    longitude: Double
): PointCell {
    require(latitude in -90.0..90.0)
    require(longitude in -180.0..180.0)

    return PointCell(
        floor(latitude / POINT_CELL_SIZE).toInt(),
        floor(longitude / POINT_CELL_SIZE).toInt()
    )
}

@Entity(
    tableName = "points",
    indices = [
        Index(
            value = ["timeMillis", "bearing"],
            name = "index_points_timeMillis_bearing"
        ),
        Index(
            value = ["latitudeCell", "longitudeCell"]
        )
    ]
)
data class EncryptedPoint(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val latitude: String,
    val longitude: String,
    val latitudeCell: Int,
    val longitudeCell: Int,
    val timeMillis: Long,
    val accuracyMeters: Float? = null,
    val bearing: Float? = null
)

class PointEncryption(
    private val cipher: SecretCipher
) {
    fun encrypt(
        point: PointEntity,
        accuracyMeters: Float? = point.accuracyMeters
    ): EncryptedPoint {
        val cell = pointCell(
            point.latitude,
            point.longitude
        )

        return EncryptedPoint(
            id = point.id,
            latitude = cipher.encryptToBase64(
                point.latitude.toString()
            ),
            longitude = cipher.encryptToBase64(
                point.longitude.toString()
            ),
            latitudeCell = cell.latitudeCell,
            longitudeCell = cell.longitudeCell,
            timeMillis = point.timeMillis,
            accuracyMeters = accuracyMeters,
            bearing = point.bearing
        )
    }

    fun decrypt(
        point: EncryptedPoint
    ): PointEntity {
        return PointEntity(
            id = point.id,
            latitude = cipher.decryptFromBase64(
                point.latitude
            ).toDouble(),
            longitude = cipher.decryptFromBase64(
                point.longitude
            ).toDouble(),
            timeMillis = point.timeMillis,
            bearing = point.bearing,
            accuracyMeters = point.accuracyMeters
        )
    }

    fun search(
        points: List<EncryptedPoint>,
        bounds: BoundingBox
    ): List<PointEntity> {
        val min = pointCell(
            bounds.minLat,
            bounds.minLon
        )

        val max = pointCell(
            bounds.maxLat,
            bounds.maxLon
        )

        return points.filter {
            it.latitudeCell in
                    min.latitudeCell..max.latitudeCell &&
                    it.longitudeCell in
                    min.longitudeCell..max.longitudeCell
        }.map {
            decrypt(it)
        }.filter {
            it.latitude in bounds.minLat..bounds.maxLat &&
                    it.longitude in bounds.minLon..bounds.maxLon
        }
    }
}

fun pointMigration(
    cipher: SecretCipher
): Migration {
    return object : Migration(6, 7) {

        override fun migrate(
            db: SupportSQLiteDatabase
        ) {
            val encryption = PointEncryption(cipher)

            db.query("PRAGMA secure_delete = ON").use {
                it.moveToFirst()
            }

            db.execSQL(
                """
                CREATE TABLE points_new (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    latitude TEXT NOT NULL,
                    longitude TEXT NOT NULL,
                    latitudeCell INTEGER NOT NULL,
                    longitudeCell INTEGER NOT NULL,
                    timeMillis INTEGER NOT NULL,
                    accuracyMeters REAL,
                    bearing REAL
                )
                """.trimIndent()
            )

            db.query(
                """
                SELECT id, latitude, longitude,
                       timeMillis, bearing
                FROM points
                """.trimIndent()
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val point = PointEntity(
                        id = cursor.getLong(0),
                        latitude = cursor.getDouble(1),
                        longitude = cursor.getDouble(2),
                        timeMillis = cursor.getLong(3),
                        bearing = if (cursor.isNull(4)) {
                            null
                        } else {
                            cursor.getFloat(4)
                        }
                    )

                    val encrypted =
                        encryption.encrypt(point)

                    db.execSQL(
                        """
                        INSERT INTO points_new (
                            id, latitude, longitude,
                            latitudeCell, longitudeCell,
                            timeMillis, accuracyMeters,
                            bearing
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf<Any?>(
                            encrypted.id,
                            encrypted.latitude,
                            encrypted.longitude,
                            encrypted.latitudeCell,
                            encrypted.longitudeCell,
                            encrypted.timeMillis,
                            encrypted.accuracyMeters,
                            encrypted.bearing
                        )
                    )
                }
            }

            db.execSQL("DROP TABLE points")

            db.execSQL(
                "ALTER TABLE points_new RENAME TO points"
            )

            db.execSQL(
                """
                CREATE INDEX index_points_timeMillis_bearing
                ON points(timeMillis, bearing)
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE INDEX index_points_latitudeCell_longitudeCell
                ON points(latitudeCell, longitudeCell)
                """.trimIndent()
            )
        }
    }
}