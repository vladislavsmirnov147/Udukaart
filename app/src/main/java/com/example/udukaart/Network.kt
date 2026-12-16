package com.example.udukaart

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import kotlin.math.*

const val USER_AGENT = "Udukaart/1.0"
const val NETWORK_TIMEOUT_MS = 60_000L
const val TILE_SIZE = 0.05

val udukaartJson = Json {
    ignoreUnknownKeys = true
}

val TALLINN_BOX = BoundingBox(
    59.35, 59.49, 24.55, 24.90
)

val WALKABLE_HIGHWAYS = setOf(
    "footway",
    "path",
    "pedestrian",
    "steps",
    "living_street",
    "residential",
    "service",
    "track",
    "unclassified",
    "tertiary",
    "secondary",
    "primary"
)

sealed interface NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>
    data class HttpError(val code: Int) : NetworkResult<Nothing>
    data object ConnectionError : NetworkResult<Nothing>
    data object Timeout : NetworkResult<Nothing>
    data object ParseError : NetworkResult<Nothing>
    data class UnknownError(val message: String?) : NetworkResult<Nothing>
}

suspend fun <T> safeCall(
    block: suspend () -> T
): NetworkResult<T> {
    return try {
        NetworkResult.Success(
            withTimeout(NETWORK_TIMEOUT_MS) {
                block()
            }
        )
    } catch (e: TimeoutCancellationException) {
        NetworkResult.Timeout
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        NetworkResult.HttpError(e.code())
    } catch (e: SerializationException) {
        NetworkResult.ParseError
    } catch (e: IOException) {
        NetworkResult.ConnectionError
    } catch (e: Exception) {
        NetworkResult.UnknownError(e.message)
    }
}

fun tilesOf(box: BoundingBox): List<BoundingBox> {
    val tiles = mutableListOf<BoundingBox>()

    var lat = box.minLat

    while (lat < box.maxLat) {
        val nextLat = minOf(lat + TILE_SIZE, box.maxLat)
        var lon = box.minLon

        while (lon < box.maxLon) {
            val nextLon = minOf(lon + TILE_SIZE, box.maxLon)

            tiles.add(
                BoundingBox(lat, nextLat, lon, nextLon)
            )

            lon = nextLon
        }

        lat = nextLat
    }

    return tiles
}

fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
    val radius = 6_371_000.0
    val lat1 = Math.toRadians(a.latitude)
    val lat2 = Math.toRadians(b.latitude)
    val dLat = lat2 - lat1
    val dLon = Math.toRadians(b.longitude - a.longitude)

    val h = (
            sin(dLat / 2).pow(2) +
                    cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
            ).coerceIn(0.0, 1.0)

    return 2 * radius * asin(sqrt(h))
}