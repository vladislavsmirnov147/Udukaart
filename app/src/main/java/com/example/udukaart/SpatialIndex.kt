package com.example.udukaart

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlin.math.cos
import kotlin.math.abs
import androidx.room.withTransaction

@Entity(
    tableName = "spatial_index",
    foreignKeys = [
        ForeignKey(
            entity = SegmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["segmentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("minLat"),
        Index("maxLat"),
        Index("minLon"),
        Index("maxLon")
    ]
)
data class SpatialIndexEntity(
    @PrimaryKey val segmentId: Long,
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double
)

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class BoundingBox(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double
)

fun segmentBounds(
    start: GeoPoint,
    end: GeoPoint
): BoundingBox {
    return BoundingBox(
        minLat = minOf(start.latitude, end.latitude),
        maxLat = maxOf(start.latitude, end.latitude),
        minLon = minOf(start.longitude, end.longitude),
        maxLon = maxOf(start.longitude, end.longitude)
    )
}

private const val METERS_PER_DEGREE = 111320.0

fun metersToLatitudeDegrees(meters: Double): Double {
    return meters / METERS_PER_DEGREE
}

fun metersToLongitudeDegrees(
    meters: Double,
    latitude: Double
): Double {
    val factor = abs(
        cos(Math.toRadians(latitude))
    ).coerceAtLeast(0.000001)

    return meters / (METERS_PER_DEGREE * factor)
}

fun searchBounds(
    point: GeoPoint,
    radiusMeters: Double
): BoundingBox {
    require(radiusMeters >= 0)

    val latDelta = metersToLatitudeDegrees(radiusMeters)

    val lonDelta = metersToLongitudeDegrees(
        radiusMeters,
        point.latitude
    )

    return BoundingBox(
        minLat = point.latitude - latDelta,
        maxLat = point.latitude + latDelta,
        minLon = point.longitude - lonDelta,
        maxLon = point.longitude + lonDelta
    )
}

@Dao
interface SpatialIndexDao {

    @Insert
    suspend fun insert(entry: SpatialIndexEntity)

    @Query(
        """
        SELECT segmentId FROM spatial_index
        WHERE minLat <= :maxLat
        AND maxLat >= :minLat
        AND minLon <= :maxLon
        AND maxLon >= :minLon
        """
    )
    suspend fun candidates(
        minLat: Double,
        maxLat: Double,
        minLon: Double,
        maxLon: Double
    ): List<Long>

    @Query("SELECT COUNT(*) FROM spatial_index")
    suspend fun count(): Int
}

class SpatialIndex(
    private val database: UdukaartDatabase
) {
    private val networkDao = database.networkDao()
    private val indexDao = database.spatialIndexDao()

    suspend fun insertSegment(segment: SegmentEntity) {
        val start = GeoPoint(
            requireNotNull(segment.startLat),
            requireNotNull(segment.startLon)
        )

        val end = GeoPoint(
            requireNotNull(segment.endLat),
            requireNotNull(segment.endLon)
        )

        val bounds = segmentBounds(start, end)

        database.withTransaction {
            networkDao.insertSegment(segment)

            indexDao.insert(
                SpatialIndexEntity(
                    segmentId = segment.id,
                    minLat = bounds.minLat,
                    maxLat = bounds.maxLat,
                    minLon = bounds.minLon,
                    maxLon = bounds.maxLon
                )
            )
        }
    }

    suspend fun deleteSegment(segmentId: Long) {
        networkDao.deleteSegment(segmentId)
    }

    suspend fun candidateIds(
        point: GeoPoint,
        radiusMeters: Double
    ): List<Long> {
        val bounds = searchBounds(point, radiusMeters)

        return indexDao.candidates(
            bounds.minLat,
            bounds.maxLat,
            bounds.minLon,
            bounds.maxLon
        )
    }

    suspend fun nearbySegments(
        point: GeoPoint,
        radiusMeters: Double
    ): List<SegmentEntity> {
        val ids = candidateIds(point, radiusMeters)

        return ids.chunked(900)
            .flatMap { networkDao.segmentsByIds(it) }
            .filter {
                distanceToSegment(point, it) <= radiusMeters
            }
    }

    suspend fun naiveSearch(
        point: GeoPoint,
        radiusMeters: Double
    ): List<SegmentEntity> {
        return networkDao.allSegments().filter {
            distanceToSegment(point, it) <= radiusMeters
        }
    }
}

fun distanceToSegment(
    point: GeoPoint,
    segment: SegmentEntity
): Double {
    val startLat = segment.startLat ?: return Double.POSITIVE_INFINITY
    val startLon = segment.startLon ?: return Double.POSITIVE_INFINITY
    val endLat = segment.endLat ?: return Double.POSITIVE_INFINITY
    val endLon = segment.endLon ?: return Double.POSITIVE_INFINITY

    val lonFactor = METERS_PER_DEGREE *
            cos(Math.toRadians(point.latitude))

    val ax = (startLon - point.longitude) * lonFactor
    val ay = (startLat - point.latitude) * METERS_PER_DEGREE

    val bx = (endLon - point.longitude) * lonFactor
    val by = (endLat - point.latitude) * METERS_PER_DEGREE

    val dx = bx - ax
    val dy = by - ay

    val lengthSquared = dx * dx + dy * dy

    val t = if (lengthSquared == 0.0) {
        0.0
    } else {
        (-(ax * dx + ay * dy) / lengthSquared)
            .coerceIn(0.0, 1.0)
    }

    val x = ax + t * dx
    val y = ay + t * dy

    return kotlin.math.sqrt(x * x + y * y)
}