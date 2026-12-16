package com.example.udukaart

import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow

fun matchPoint(
    point: GeoPoint,
    segments: List<SegmentEntity>,
    maxDistance: Double = 25.0
): SegmentEntity? {
    return segments
        .minByOrNull {
            distanceToSegment(point, it)
        }
        ?.takeIf {
            distanceToSegment(point, it) <= maxDistance
        }
}

fun sampleSizeFor(
    width: Int,
    height: Int,
    target: Int
): Int {
    require(width > 0)
    require(height > 0)
    require(target > 0)

    var sample = 1

    while (
        maxOf(width, height).toLong() / sample >
        target.toLong() * 2
    ) {
        sample *= 2
    }

    return sample
}

class FakeLocationSource(
    private val points: List<GeoPoint>
) {
    fun locations(): Flow<GeoPoint> =
        points.asFlow()
}

enum class LocationConfidence {
    FRESH,
    STALE,
    UNKNOWN
}

fun locationConfidence(
    pointTime: Long,
    now: Long
): LocationConfidence {
    val age = now - pointTime

    return when {
        age < 0 -> LocationConfidence.UNKNOWN
        age <= 60_000 -> LocationConfidence.FRESH
        age <= 300_000 -> LocationConfidence.STALE
        else -> LocationConfidence.UNKNOWN
    }
}

enum class DistanceUnit {
    METRIC,
    IMPERIAL
}

fun formatDistance(
    meters: Double,
    locale: Locale,
    unit: DistanceUnit
): String {
    require(meters.isFinite() && meters >= 0)

    return when (unit) {
        DistanceUnit.METRIC -> {
            if (meters < 1000) {
                String.format(locale, "%.0f m", meters)
            } else {
                String.format(
                    locale,
                    "%.1f km",
                    meters / 1000
                )
            }
        }

        DistanceUnit.IMPERIAL -> {
            String.format(
                locale,
                "%.1f mi",
                meters / 1609.344
            )
        }
    }
}