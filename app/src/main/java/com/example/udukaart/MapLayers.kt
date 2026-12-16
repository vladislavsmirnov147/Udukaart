package com.example.udukaart

import kotlin.math.*

const val FOG_Z_INDEX = 0f
const val DISTRICT_Z_INDEX = 1f
const val ROUTE_Z_INDEX = 2f
const val MAX_ROUTE_POINTS = 10000

enum class MapLayerType {
    TILE,
    POLYLINE,
    POLYGON
}

val mapLayerRules = listOf(
    "Plaadikiht: kogu maailma udu ja üle 10000 punktiga rada.",
    "Polüjoon: kuni 10000 punktiga muutuv päevane rada.",
    "Hulknurk: vähemalt kolme tipuga suletud ala, millel on täide ja äär."
)

fun routeLayerType(pointCount: Int): MapLayerType =
    if (pointCount > MAX_ROUTE_POINTS) {
        MapLayerType.TILE
    } else {
        MapLayerType.POLYLINE
    }

fun routeTolerance(zoom: Float): Double =
    (2.0 * 2.0.pow(17.0 - zoom))
        .coerceIn(0.5, 100.0)

private fun distanceFromLine(
    point: GeoPoint,
    start: GeoPoint,
    end: GeoPoint
): Double {
    val factor = 111320.0 *
            cos(Math.toRadians(start.latitude))

    val ax = (point.longitude - start.longitude) * factor
    val ay = (point.latitude - start.latitude) * 111320.0

    val bx = (end.longitude - start.longitude) * factor
    val by = (end.latitude - start.latitude) * 111320.0

    val length = bx * bx + by * by

    if (length == 0.0) {
        return hypot(ax, ay)
    }

    val t = ((ax * bx + ay * by) / length)
        .coerceIn(0.0, 1.0)

    return hypot(
        ax - t * bx,
        ay - t * by
    )
}

fun simplifyRoute(
    points: List<GeoPoint>,
    tolerance: Double
): List<GeoPoint> {
    require(tolerance >= 0)

    if (points.size <= 2) {
        return points.toList()
    }

    val keep = BooleanArray(points.size)

    keep[0] = true
    keep[points.lastIndex] = true

    val stack = ArrayDeque<Pair<Int, Int>>()

    stack.addLast(0 to points.lastIndex)

    while (stack.isNotEmpty()) {
        val (first, last) = stack.removeLast()

        var maxDistance = 0.0
        var selected = -1

        for (i in first + 1 until last) {
            val distance = distanceFromLine(
                points[i],
                points[first],
                points[last]
            )

            if (distance > maxDistance) {
                maxDistance = distance
                selected = i
            }
        }

        if (selected >= 0 && maxDistance > tolerance) {
            keep[selected] = true
            stack.addLast(first to selected)
            stack.addLast(selected to last)
        }
    }

    return points.filterIndexed { index, _ ->
        keep[index]
    }
}

private fun hullCross(
    a: GeoPoint,
    b: GeoPoint,
    c: GeoPoint
): Double =
    (b.longitude - a.longitude) *
            (c.latitude - a.latitude) -
            (b.latitude - a.latitude) *
            (c.longitude - a.longitude)

fun districtHull(
    segments: List<SegmentEntity>
): List<GeoPoint> {
    val points = segments.flatMap { segment ->
        listOfNotNull(
            fogPointAt(segment, 0.0),
            fogPointAt(
                segment,
                segment.lengthMeters
            )
        )
    }.distinct().sortedWith(
        compareBy<GeoPoint> { it.longitude }
            .thenBy { it.latitude }
    )

    if (points.size < 3) {
        return emptyList()
    }

    val lower = mutableListOf<GeoPoint>()

    for (point in points) {
        while (
            lower.size >= 2 &&
            hullCross(
                lower[lower.size - 2],
                lower.last(),
                point
            ) <= 0
        ) {
            lower.removeAt(lower.lastIndex)
        }

        lower.add(point)
    }

    val upper = mutableListOf<GeoPoint>()

    for (point in points.asReversed()) {
        while (
            upper.size >= 2 &&
            hullCross(
                upper[upper.size - 2],
                upper.last(),
                point
            ) <= 0
        ) {
            upper.removeAt(upper.lastIndex)
        }

        upper.add(point)
    }

    val hull =
        lower.dropLast(1) + upper.dropLast(1)

    return if (hull.size >= 3) {
        hull
    } else {
        emptyList()
    }
}