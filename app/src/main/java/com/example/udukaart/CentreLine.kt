package com.example.udukaart

import kotlin.math.cos

data class CentreRange(
    val fromM: Double,
    val toM: Double
)

data class CentreSideRange(
    val side: Int,
    val range: CentreRange
)

fun mergeCentreRanges(
    ranges: List<CentreRange>
): List<CentreRange> {
    val sorted = ranges
        .filter { it.toM > it.fromM }
        .sortedBy { it.fromM }

    val result = mutableListOf<CentreRange>()

    for (range in sorted) {
        val last = result.lastOrNull()

        if (last != null && range.fromM <= last.toM) {
            result[result.lastIndex] = CentreRange(
                last.fromM,
                maxOf(last.toM, range.toM)
            )
        } else {
            result.add(range)
        }
    }

    return result
}

fun centreIntersection(
    left: List<CentreRange>,
    right: List<CentreRange>
): List<CentreRange> {
    val result = mutableListOf<CentreRange>()

    for (a in mergeCentreRanges(left)) {
        for (b in mergeCentreRanges(right)) {
            val from = maxOf(a.fromM, b.fromM)
            val to = minOf(a.toM, b.toM)

            if (to > from) {
                result.add(CentreRange(from, to))
            }
        }
    }

    return mergeCentreRanges(result)
}

fun projectCentreRange(
    centre: SegmentEntity,
    start: GeoPoint,
    end: GeoPoint
): CentreSideRange? {
    val a = fogPointAt(centre, 0.0)
        ?: return null

    val b = fogPointAt(
        centre,
        centre.lengthMeters
    ) ?: return null

    val middle = GeoPoint(
        (start.latitude + end.latitude) / 2.0,
        (start.longitude + end.longitude) / 2.0
    )

    val factor = cos(
        Math.toRadians(a.latitude)
    )

    val dx = (b.longitude - a.longitude) * factor
    val dy = b.latitude - a.latitude

    val px =
        (middle.longitude - a.longitude) * factor

    val py = middle.latitude - a.latitude

    val cross = dx * py - dy * px

    if (cross == 0.0) return null

    val from = fogMeterAlong(start, centre)
    val to = fogMeterAlong(end, centre)

    return CentreSideRange(
        side = if (cross > 0) 1 else -1,
        range = CentreRange(
            minOf(from, to),
            maxOf(from, to)
        )
    )
}

fun centreLineHoles(
    centre: SegmentEntity,
    sidewalkHoles: List<FogHole>
): List<FogHole> {
    val projected = sidewalkHoles.mapNotNull {
        val start = fogPointAt(
            it.segment,
            it.fromM
        ) ?: return@mapNotNull null

        val end = fogPointAt(
            it.segment,
            it.toM
        ) ?: return@mapNotNull null

        projectCentreRange(centre, start, end)
    }

    val left = projected
        .filter { it.side == 1 }
        .map { it.range }

    val right = projected
        .filter { it.side == -1 }
        .map { it.range }

    return centreIntersection(left, right).map {
        FogHole(centre, it.fromM, it.toM)
    }
}