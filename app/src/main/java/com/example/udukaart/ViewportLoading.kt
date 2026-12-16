package com.example.udukaart

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.*

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS " +
                    "index_segments_startLat_startLon " +
                    "ON segments (startLat, startLon)"
        )
    }
}

fun expandViewport(
    bounds: BoundingBox,
    meters: Double
): BoundingBox {
    val latitude = maxOf(
        abs(bounds.minLat),
        abs(bounds.maxLat)
    )

    val latDelta = metersToLatitudeDegrees(meters)

    val lonDelta = metersToLongitudeDegrees(
        meters,
        latitude
    )

    return BoundingBox(
        bounds.minLat - latDelta,
        bounds.maxLat + latDelta,
        bounds.minLon - lonDelta,
        bounds.maxLon + lonDelta
    )
}

class ViewportGrid(
    segments: List<SegmentEntity>
) {
    private val cellSize = 0.001

    private val cells =
        mutableMapOf<Pair<Int, Int>, MutableList<SegmentEntity>>()

    private fun cell(value: Double): Int =
        floor(value / cellSize).toInt()

    init {
        for (segment in segments) {
            val start = fogPointAt(
                segment,
                0.0
            ) ?: continue

            val end = fogPointAt(
                segment,
                segment.lengthMeters
            ) ?: continue

            val bounds = segmentBounds(start, end)

            for (
            x in cell(bounds.minLon)..cell(bounds.maxLon)
            ) {
                for (
                y in cell(bounds.minLat)..cell(bounds.maxLat)
                ) {
                    cells.getOrPut(x to y) {
                        mutableListOf()
                    }.add(segment)
                }
            }
        }
    }

    fun nearby(
        point: GeoPoint,
        radius: Double
    ): List<SegmentEntity> {
        val bounds = searchBounds(point, radius)

        val candidates =
            mutableMapOf<Long, SegmentEntity>()

        for (
        x in cell(bounds.minLon)..cell(bounds.maxLon)
        ) {
            for (
            y in cell(bounds.minLat)..cell(bounds.maxLat)
            ) {
                cells[x to y]?.forEach {
                    candidates[it.id] = it
                }
            }
        }

        return candidates.values.filter {
            distanceToSegment(point, it) <= radius
        }
    }
}

data class LoadedViewport(
    val bounds: BoundingBox,
    val segments: List<SegmentEntity>,
    val grid: ViewportGrid
)

class ViewportLoader(
    private val dao: NetworkDao
) {
    private val mutex = Mutex()

    private val cache =
        mutableListOf<LoadedViewport>()

    var queryCount = 0
        private set

    private fun contains(
        outer: BoundingBox,
        inner: BoundingBox
    ): Boolean =
        outer.minLat <= inner.minLat &&
                outer.maxLat >= inner.maxLat &&
                outer.minLon <= inner.minLon &&
                outer.maxLon >= inner.maxLon

    suspend fun load(
        bounds: BoundingBox
    ): LoadedViewport = withContext(Dispatchers.IO) {
        mutex.withLock {
            val cached = cache.firstOrNull {
                contains(it.bounds, bounds)
            }

            if (cached != null) {
                cache.remove(cached)
                cache.add(cached)
                return@withLock cached
            }

            val area = expandViewport(
                bounds,
                100.0
            )

            val longest =
                dao.longestViewportSegment()

            val expanded = expandViewport(
                area,
                longest
            )

            val segments = dao.viewportSegments(
                expanded.minLat,
                expanded.maxLat,
                expanded.minLon,
                expanded.maxLon
            )

            queryCount++

            val result = LoadedViewport(
                area,
                segments,
                ViewportGrid(segments)
            )

            cache.add(result)

            if (cache.size > 4) {
                cache.removeAt(0)
            }

            result
        }
    }

    suspend fun clear() {
        mutex.withLock {
            cache.clear()
        }
    }
}