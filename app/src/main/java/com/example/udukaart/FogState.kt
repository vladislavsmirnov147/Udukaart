package com.example.udukaart

data class FogHole(
    val segment: SegmentEntity,
    val fromM: Double,
    val toM: Double
)

data class SpanWrite(
    val segmentId: Long,
    val fromM: Double,
    val toM: Double
)

fun fogPointAt(
    segment: SegmentEntity,
    meters: Double
): GeoPoint? {
    val startLat = segment.startLat ?: return null
    val startLon = segment.startLon ?: return null
    val endLat = segment.endLat ?: return null
    val endLon = segment.endLon ?: return null

    if (segment.lengthMeters <= 0) return null

    val t = (meters / segment.lengthMeters)
        .coerceIn(0.0, 1.0)

    return GeoPoint(
        startLat + (endLat - startLat) * t,
        startLon + (endLon - startLon) * t
    )
}

fun fogMeterAlong(
    point: GeoPoint,
    segment: SegmentEntity
): Double {
    val start = fogPointAt(segment, 0.0) ?: return 0.0
    val end = fogPointAt(
        segment,
        segment.lengthMeters
    ) ?: return 0.0

    val factor = kotlin.math.cos(
        Math.toRadians(point.latitude)
    )

    val dx = (end.longitude - start.longitude) * factor
    val dy = end.latitude - start.latitude

    val px = (point.longitude - start.longitude) * factor
    val py = point.latitude - start.latitude

    val length = dx * dx + dy * dy

    if (length == 0.0) return 0.0

    val t = ((px * dx + py * dy) / length)
        .coerceIn(0.0, 1.0)

    return t * segment.lengthMeters
}

class FogState {

    private var generation = 0L

    private var segments = emptyList<SegmentEntity>()

    private var opened = emptyList<FogHole>()

    private val pending =
        mutableMapOf<Long, FogHole>()

    @Synchronized
    fun version(): Long = generation

    @Synchronized
    fun replace(
        newSegments: List<SegmentEntity>,
        spans: List<OpenedSpanEntity>
    ) {
        segments = newSegments.toList()

        val byId = segments.associateBy { it.id }

        opened = spans.mapNotNull { span ->
            byId[span.segmentId]?.let {
                FogHole(it, span.fromM, span.toM)
            }
        }

        pending.clear()
        generation++
    }

    @Synchronized
    fun near(point: GeoPoint): List<SegmentEntity> =
        segments.filter {
            distanceToSegment(point, it) <= 25.0
        }

    @Synchronized
    fun showPending(
        segmentId: Long,
        meter: Double
    ) {
        val segment = segments.firstOrNull {
            it.id == segmentId
        } ?: return

        pending[segmentId] = FogHole(
            segment,
            (meter - 10.0).coerceAtLeast(0.0),
            (meter + 10.0)
                .coerceAtMost(segment.lengthMeters)
        )

        generation++
    }

    @Synchronized
    fun clearPending(segmentId: Long) {
        if (pending.remove(segmentId) != null) {
            generation++
        }
    }

    @Synchronized
    fun confirm(writes: List<SpanWrite>) {
        val byId = segments.associateBy { it.id }

        opened = opened + writes.mapNotNull { write ->
            byId[write.segmentId]?.let {
                FogHole(it, write.fromM, write.toM)
            }
        }

        generation++
    }

    @Synchronized
    fun holesIn(bounds: BoundingBox): List<FogHole> =
        (opened + pending.values).filter { hole ->
            val start = fogPointAt(
                hole.segment,
                hole.fromM
            )

            val end = fogPointAt(
                hole.segment,
                hole.toM
            )

            start != null &&
                    end != null &&
                    segmentBounds(start, end)
                        .simpleOverlaps(bounds)
        }
}