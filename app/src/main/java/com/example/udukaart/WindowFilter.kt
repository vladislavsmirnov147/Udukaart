package com.example.udukaart

const val TRACK_MAX_ACCURACY = 30f
const val TRACK_MIN_DISTANCE = 2.0
const val TRACK_MAX_SPEED = 2.5
const val WINDOW_JUMP_METERS = 20.0

fun trackDistance(
    a: TrackPoint,
    b: TrackPoint
): Double = distanceMeters(
    GeoPoint(a.latitude, a.longitude),
    GeoPoint(b.latitude, b.longitude)
)

fun pairAccepts(
    previous: TrackPoint,
    current: TrackPoint
): Boolean {
    if (current.accuracyMeters > TRACK_MAX_ACCURACY) {
        return false
    }

    val seconds =
        (current.timeMillis - previous.timeMillis) / 1000.0

    if (seconds <= 0) return false

    val distance = trackDistance(previous, current)

    return distance >= TRACK_MIN_DISTANCE &&
            distance / seconds <= TRACK_MAX_SPEED
}

fun pairFilter(
    points: List<TrackPoint>
): List<TrackPoint> {
    val result = mutableListOf<TrackPoint>()

    for (point in points) {
        if (point.accuracyMeters > TRACK_MAX_ACCURACY) {
            continue
        }

        if (
            result.isEmpty() ||
            pairAccepts(result.last(), point)
        ) {
            result.add(point)
        }
    }

    return result
}

fun windowFilter(
    points: List<TrackPoint>,
    jumpMeters: Double = WINDOW_JUMP_METERS
): List<TrackPoint> {
    require(jumpMeters > 0)

    if (points.size < 3) return points.toList()

    return points.filterIndexed { index, point ->
        if (index == 0 || index == points.lastIndex) {
            true
        } else {
            val previous = points[index - 1]
            val next = points[index + 1]

            val fromPrevious = trackDistance(previous, point)
            val toNext = trackDistance(point, next)
            val neighbors = trackDistance(previous, next)

            val isolatedJump =
                fromPrevious > jumpMeters &&
                        toNext > jumpMeters &&
                        neighbors <= jumpMeters

            !isolatedJump
        }
    }
}

fun filterTrack(
    points: List<TrackPoint>
): List<TrackPoint> =
    windowFilter(pairFilter(points))