package com.example.udukaart

import kotlin.math.*

const val FOG_TILE_SIZE = 256

data class TileId(
    val zoom: Int,
    val x: Int,
    val y: Int
)

fun worldPixel(
    latitude: Double,
    longitude: Double,
    zoom: Int
): Pair<Double, Double> {
    val size = FOG_TILE_SIZE * 2.0.pow(zoom)
    val lat = Math.toRadians(
        latitude.coerceIn(-85.05112878, 85.05112878)
    )

    val x = (longitude + 180.0) / 360.0 * size
    val y = (1.0 - ln(tan(lat) + 1.0 / cos(lat)) / PI) /
            2.0 * size

    return x to y
}

fun tileBounds(tile: TileId): BoundingBox {
    val n = 2.0.pow(tile.zoom)

    val west = tile.x / n * 360.0 - 180.0
    val east = (tile.x + 1.0) / n * 360.0 - 180.0

    val north = Math.toDegrees(
        atan(sinh(PI * (1.0 - 2.0 * tile.y / n)))
    )

    val south = Math.toDegrees(
        atan(sinh(PI * (1.0 - 2.0 * (tile.y + 1) / n)))
    )

    return BoundingBox(south, north, west, east)
}

fun pointInTile(
    latitude: Double,
    longitude: Double,
    tile: TileId
): Pair<Float, Float> {
    val (x, y) = worldPixel(
        latitude,
        longitude,
        tile.zoom
    )

    return (
            x - tile.x.toDouble() * FOG_TILE_SIZE
            ).toFloat() to (
            y - tile.y.toDouble() * FOG_TILE_SIZE
            ).toFloat()
}

fun metersToPixels(
    meters: Double,
    latitude: Double,
    zoom: Int
): Float {
    val metersPerPixel =
        40075016.686 *
                cos(Math.toRadians(latitude))
                    .coerceAtLeast(0.000001) /
                (FOG_TILE_SIZE * 2.0.pow(zoom))

    return (meters / metersPerPixel).toFloat()
}

fun BoundingBox.simpleOverlaps(
    other: BoundingBox
): Boolean =
    minLat <= other.maxLat &&
            other.minLat <= maxLat &&
            minLon <= other.maxLon &&
            other.minLon <= maxLon
