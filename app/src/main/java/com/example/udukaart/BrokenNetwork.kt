package com.example.udukaart

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

const val PREVIEW_URL = "https://overpass-api.de/"

@Serializable
data class PreviewResponse(
    val elements: List<PreviewElement> = emptyList(),
)

@Serializable
data class PreviewElement(
    val id: Long = 0,
    val tags: Map<String, String> = emptyMap(),
    val geometry: List<PreviewPoint> = emptyList(),
)

@Serializable
data class PreviewPoint(
    @SerialName("lat") val latitude: Double = 0.0,
    @SerialName("lon") val longitude: Double = 0.0,
)

interface PreviewApi {
    @POST("api/interpreter")
    suspend fun interpreter(@Body query: RequestBody): PreviewResponse
}

fun buildPreviewApi(baseUrl: String = PREVIEW_URL): PreviewApi {
    val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .build()
            )
        }
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    }
                )
            }
        }
        .build()

    return Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(
            udukaartJson.asConverterFactory(
                "application/json".toMediaType()
            )
        )
        .build()
        .create(PreviewApi::class.java)
}

fun previewQuery(box: BoundingBox): RequestBody {
    val area = "(${box.minLat},${box.minLon},${box.maxLat},${box.maxLon})"
    val walkable = WALKABLE_HIGHWAYS.joinToString("|")

    val ql = """
        [out:json][timeout:60];
        way["highway"~"^($walkable)${'$'}"]$area;
        out geom;
    """.trimIndent()

    return ql.toRequestBody("text/plain".toMediaType())
}

fun lengthMeters(element: PreviewElement): Double =
    element.geometry.zipWithNext().sumOf { (a, b) ->
        distanceMeters(
            GeoPoint(a.latitude, a.longitude),
            GeoPoint(b.latitude, b.longitude)
        )
    }

val PREVIEW_BOXES: Map<String, BoundingBox> = mapOf(
    "Narva" to BoundingBox(59.34, 59.40, 28.12, 28.21),
    "Tallinn" to TALLINN_BOX,
)

class BrokenPreview(private val api: PreviewApi) {

    suspend fun networkKm(city: String): NetworkResult<Double> =
        networkKm(tilesOf(PREVIEW_BOXES.getValue(city)))

    suspend fun networkKm(
        tiles: List<BoundingBox>
    ): NetworkResult<Double> {
        val seen = HashSet<Long>()
        var meters = 0.0

        for (tile in tiles) {
            when (val result = safeCall {
                api.interpreter(previewQuery(tile))
            }) {
                is NetworkResult.Success -> {
                    meters += result.data.elements
                        .filter { seen.add(it.id) }
                        .sumOf { lengthMeters(it) }
                }

                is NetworkResult.HttpError ->
                    return NetworkResult.HttpError(result.code)

                NetworkResult.ConnectionError ->
                    return NetworkResult.ConnectionError

                NetworkResult.Timeout ->
                    return NetworkResult.Timeout

                NetworkResult.ParseError ->
                    return NetworkResult.ParseError

                is NetworkResult.UnknownError ->
                    return NetworkResult.UnknownError(result.message)
            }
        }

        return NetworkResult.Success(meters / 1000.0)
    }
}