package com.example.udukaart

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cities")
data class CityEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val refreshedAtMillis: Long? = null
)

@Entity(
    tableName = "ways",
    foreignKeys = [
        ForeignKey(
            entity = CityEntity::class,
            parentColumns = ["id"],
            childColumns = ["cityId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("cityId")]
)
data class WayEntity(
    @PrimaryKey val osmId: Long,
    val cityId: Long,
    val counted: Boolean = true
)

@Entity(
    tableName = "segments",
    foreignKeys = [
        ForeignKey(
            entity = WayEntity::class,
            parentColumns = ["osmId"],
            childColumns = ["wayId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("wayId"),
        Index(value = ["startLat", "startLon"])
    ]
)
data class SegmentEntity(
    @PrimaryKey val id: Long,
    val wayId: Long,
    val lengthMeters: Double,
    val district: String? = null,
    val startLat: Double? = null,
    val startLon: Double? = null,
    val endLat: Double? = null,
    val endLon: Double? = null
)

@Entity(
    tableName = "opened_spans",
    foreignKeys = [
        ForeignKey(
            entity = SegmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["segmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("segmentId")]
)
data class OpenedSpanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val segmentId: Long,
    val fromM: Double,
    val toM: Double,
    val openedAtMillis: Long
)

data class PointEntity(
    val id: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val timeMillis: Long,
    val bearing: Float? = null,
    val accuracyMeters: Float? = null
)

data class CoverageRow(
    val openedMeters: Double,
    val totalMeters: Double
) {
    val percent: Double
        get() = if (totalMeters > 0) {
            openedMeters / totalMeters * 100.0
        } else {
            0.0
        }
}

data class CityStorageRow(
    val cityId: Long,
    val cityName: String,
    val segmentCount: Long,
    val spanCount: Long,
    val openedMeters: Double
)

@Dao
interface NetworkDao {

    @Insert
    suspend fun insertCity(city: CityEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensureCity(city: CityEntity)

    @Insert
    suspend fun insertWay(way: WayEntity)

    @Insert
    suspend fun insertSegment(segment: SegmentEntity)

    @Insert
    suspend fun insertOpenedSpan(span: OpenedSpanEntity)

    @Query("SELECT * FROM cities WHERE id = :cityId")
    fun observeCity(cityId: Long): Flow<CityEntity?>

    @Query("SELECT * FROM cities")
    suspend fun allCities(): List<CityEntity>

    @Query("UPDATE cities SET refreshedAtMillis = :time WHERE id = :cityId")
    suspend fun updateRefreshTime(cityId: Long, time: Long)

    @Query("SELECT * FROM segments")
    suspend fun allSegments(): List<SegmentEntity>

    @Query("SELECT * FROM segments WHERE id IN (:ids)")
    suspend fun segmentsByIds(
        ids: List<Long>
    ): List<SegmentEntity>

    @Query("DELETE FROM segments WHERE id = :segmentId")
    suspend fun deleteSegment(segmentId: Long): Int

    @Query("SELECT COUNT(*) FROM segments")
    suspend fun segmentCount(): Int

    @Query(
        """
        SELECT COALESCE(MAX(lengthMeters), 0.0)
        FROM segments
        WHERE startLat IS NOT NULL
        AND startLon IS NOT NULL
        AND endLat IS NOT NULL
        AND endLon IS NOT NULL
        """
    )
    suspend fun longestViewportSegment(): Double

    @Query(
        """
        SELECT * FROM segments
        WHERE startLat BETWEEN :minLat AND :maxLat
        AND startLon BETWEEN :minLon AND :maxLon
        """
    )
    suspend fun viewportSegments(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<SegmentEntity>

    @Insert
    suspend fun insertViewportSegments(
        segments: List<SegmentEntity>
    )

    @Query(
        """SELECT c.id AS cityId,
                  c.name AS cityName,
                  COUNT(DISTINCT s.id) AS segmentCount,
                  COUNT(o.id) AS spanCount,
                  COALESCE(SUM(o.toM - o.fromM), 0.0) AS openedMeters
           FROM cities c
           LEFT JOIN ways w ON w.cityId = c.id
           LEFT JOIN segments s ON s.wayId = w.osmId
           LEFT JOIN opened_spans o ON o.segmentId = s.id
           GROUP BY c.id, c.name
           ORDER BY c.name"""
    )
    fun cityStorage(): Flow<List<CityStorageRow>>

    @Query(
        """DELETE FROM cities
           WHERE id = :cityId
           AND (SELECT COUNT(*) FROM cities) > 1"""
    )
    suspend fun deleteCity(cityId: Long): Int
}

@Dao
interface EncryptedPointDao {

    @Query("SELECT * FROM points WHERE timeMillis <= :cutoff")
    suspend fun retentionCandidates(
        cutoff: Long
    ): List<EncryptedPoint>

    @Query("DELETE FROM points WHERE id IN (:ids)")
    suspend fun deleteRetentionPoints(
        ids: List<Long>
    ): Int

    @Insert
    suspend fun insert(point: EncryptedPoint)

    @Query(
        """SELECT * FROM points
           WHERE timeMillis BETWEEN :fromMillis AND :toMillis
           AND bearing IS NOT NULL
           ORDER BY timeMillis ASC"""
    )
    suspend fun pointsWithBearing(
        fromMillis: Long,
        toMillis: Long
    ): List<EncryptedPoint>

    @Query(
        """SELECT * FROM points
           WHERE latitudeCell BETWEEN :minLat AND :maxLat
           AND longitudeCell BETWEEN :minLon AND :maxLon"""
    )
    suspend fun candidates(
        minLat: Int,
        maxLat: Int,
        minLon: Int,
        maxLon: Int
    ): List<EncryptedPoint>
}

class PointDao(
    private val dao: EncryptedPointDao,
    cipher: SecretCipher
) {
    private val encryption = PointEncryption(cipher)

    suspend fun insertPoint(point: PointEntity) {
        dao.insert(
            encryption.encrypt(
                point,
                point.accuracyMeters
            )
        )
    }

    suspend fun pointsWithBearing(
        fromMillis: Long,
        toMillis: Long
    ): List<PointEntity> {
        return dao.pointsWithBearing(
            fromMillis,
            toMillis
        ).map {
            encryption.decrypt(it)
        }
    }

    suspend fun pointsInBounds(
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

        return encryption.search(
            dao.candidates(
                min.latitudeCell,
                max.latitudeCell,
                min.longitudeCell,
                max.longitudeCell
            ),
            bounds
        )
    }
}

@Entity(
    tableName = "downloaded_tiles",
    primaryKeys = ["cityId", "tileIndex"]
)
data class DownloadedTile(
    val cityId: Long,
    val tileIndex: Int
)

@Entity(
    tableName = "downloaded_streets",
    primaryKeys = ["cityId", "name"]
)
data class DownloadedStreet(
    val cityId: Long,
    val name: String
)

@Dao
interface CityDownloadDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTile(tile: DownloadedTile)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStreets(streets: List<DownloadedStreet>)

    @Query("SELECT tileIndex FROM downloaded_tiles WHERE cityId = :cityId")
    suspend fun savedTiles(cityId: Long): List<Int>

    @Query("SELECT COUNT(*) FROM downloaded_streets WHERE cityId = :cityId")
    fun streetCount(cityId: Long): Flow<Int>

    @Query("SELECT * FROM downloaded_streets WHERE cityId = :cityId ORDER BY name")
    fun streets(cityId: Long): Flow<List<DownloadedStreet>>

    @Query("DELETE FROM downloaded_streets WHERE cityId = :cityId")
    suspend fun clearStreets(cityId: Long)

    @Query("SELECT DISTINCT cityId FROM downloaded_tiles")
    suspend fun downloadedCityIds(): List<Long>
}

@Database(
    entities = [
        CityEntity::class,
        WayEntity::class,
        SegmentEntity::class,
        OpenedSpanEntity::class,
        EncryptedPoint::class,
        SpatialIndexEntity::class,
        DownloadedTile::class,
        DownloadedStreet::class,
        VisitEntity::class
    ],
    version = 8,
    exportSchema = true
)
abstract class UdukaartDatabase : RoomDatabase() {

    abstract fun networkDao(): NetworkDao
    abstract fun brokenStatsDao(): BrokenStatsDao
    abstract fun encryptedPointDao(): EncryptedPointDao
    abstract fun spatialIndexDao(): SpatialIndexDao
    abstract fun cityDownloadDao(): CityDownloadDao
    abstract fun visitDao(): VisitDao

    fun pointDao(): PointDao {
        return PointDao(
            encryptedPointDao(),
            AesSecretCipher(pointsKey())
        )
    }

    companion object {
        fun create(context: Context): UdukaartDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                UdukaartDatabase::class.java,
                "udukaart.db"
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    pointMigration(
                        AesSecretCipher(pointsKey())
                    ),
                    MIGRATION_7_8
                )
                .build()
        }
    }
}