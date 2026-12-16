package com.example.udukaart

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

sealed interface DeepLinkRoute {

    data class Place(
        val latitude: Double,
        val longitude: Double
    ) : DeepLinkRoute

    data class District(
        val city: String,
        val district: String
    ) : DeepLinkRoute
}

enum class DeepLinkError(val message: String) {
    INVALID_LINK("Vigane link"),
    INVALID_SCHEME("Vale lingi skeem"),
    UNKNOWN_TARGET("Tundmatu siht"),
    MISSING_PARAMETER("Puuduv parameeter"),
    UNKNOWN_PARAMETER("Tundmatu parameeter"),
    DUPLICATE_PARAMETER("Korduv parameeter"),
    INVALID_COORDINATE("Vigane koordinaat"),
    OUT_OF_RANGE("Koordinaat on väljaspool maakera"),
    LOCKED_CONTENT("Sisu on lukustatud"),
    INVALID_VALUE("Vigane parameetri väärtus")
}

sealed interface DeepLinkResult {

    data class Success(
        val route: DeepLinkRoute
    ) : DeepLinkResult

    data class Rejected(
        val error: DeepLinkError
    ) : DeepLinkResult
}

private fun rejected(
    error: DeepLinkError
): DeepLinkResult =
    DeepLinkResult.Rejected(error)

private fun decodeLinkValue(
    value: String
): String =
    URLDecoder.decode(value, "UTF-8")

private fun encodeLinkValue(
    value: String
): String =
    URLEncoder.encode(value, "UTF-8")

private fun validLinkName(
    value: String
): Boolean =
    value.isNotBlank() &&
            value.length <= 100 &&
            value.none { it.isISOControl() }

fun parseDeepLink(
    text: String,
    districtUnlocked: (String, String) -> Boolean =
        { _, _ -> false }
): DeepLinkResult {

    if (text.length > 2048) {
        return rejected(
            DeepLinkError.INVALID_LINK
        )
    }

    val uri = try {
        URI(text)
    } catch (e: Exception) {
        return rejected(
            DeepLinkError.INVALID_LINK
        )
    }

    if (uri.scheme != "udukaart") {
        return rejected(
            DeepLinkError.INVALID_SCHEME
        )
    }

    if (
        uri.rawUserInfo != null ||
        uri.port != -1 ||
        uri.rawFragment != null ||
        !uri.rawPath.isNullOrEmpty()
    ) {
        return rejected(
            DeepLinkError.INVALID_LINK
        )
    }

    val target = uri.host

    val required = when (target) {
        "koht" -> setOf("lat", "lon")

        "linnaosa" -> setOf(
            "linn",
            "nimi"
        )

        else -> return rejected(
            DeepLinkError.UNKNOWN_TARGET
        )
    }

    val parameters =
        mutableMapOf<String, String>()

    val query = uri.rawQuery.orEmpty()

    if (query.isNotEmpty()) {
        for (part in query.split("&")) {
            val pieces = part.split(
                "=",
                limit = 2
            )

            if (pieces.size != 2) {
                return rejected(
                    DeepLinkError.INVALID_LINK
                )
            }

            val key: String
            val value: String

            try {
                key = decodeLinkValue(pieces[0])
                value = decodeLinkValue(pieces[1])
            } catch (e: Exception) {
                return rejected(
                    DeepLinkError.INVALID_LINK
                )
            }

            if (key !in required) {
                return rejected(
                    DeepLinkError.UNKNOWN_PARAMETER
                )
            }

            if (key in parameters) {
                return rejected(
                    DeepLinkError.DUPLICATE_PARAMETER
                )
            }

            parameters[key] = value
        }
    }

    if (
        required.any {
            parameters[it].isNullOrBlank()
        }
    ) {
        return rejected(
            DeepLinkError.MISSING_PARAMETER
        )
    }

    return when (target) {
        "koht" -> {
            val lat =
                parameters["lat"]?.toDoubleOrNull()

            val lon =
                parameters["lon"]?.toDoubleOrNull()

            if (
                lat == null ||
                lon == null ||
                !lat.isFinite() ||
                !lon.isFinite()
            ) {
                return rejected(
                    DeepLinkError.INVALID_COORDINATE
                )
            }

            if (
                lat !in -90.0..90.0 ||
                lon !in -180.0..180.0
            ) {
                return rejected(
                    DeepLinkError.OUT_OF_RANGE
                )
            }

            DeepLinkResult.Success(
                DeepLinkRoute.Place(
                    latitude = lat,
                    longitude = lon
                )
            )
        }

        "linnaosa" -> {
            val city =
                parameters.getValue("linn")

            val district =
                parameters.getValue("nimi")

            if (
                !validLinkName(city) ||
                !validLinkName(district)
            ) {
                return rejected(
                    DeepLinkError.INVALID_VALUE
                )
            }

            if (!districtUnlocked(city, district)) {
                return rejected(
                    DeepLinkError.LOCKED_CONTENT
                )
            }

            DeepLinkResult.Success(
                DeepLinkRoute.District(
                    city = city,
                    district = district
                )
            )
        }

        else -> rejected(
            DeepLinkError.UNKNOWN_TARGET
        )
    }
}

fun buildPlaceLink(
    latitude: Double,
    longitude: Double
): String {
    require(latitude in -90.0..90.0)
    require(longitude in -180.0..180.0)

    return "udukaart://koht?lat=$latitude&lon=$longitude"
}

fun buildDistrictLink(
    city: String,
    district: String
): String {
    require(validLinkName(city))
    require(validLinkName(district))

    return "udukaart://linnaosa" +
            "?linn=${encodeLinkValue(city)}" +
            "&nimi=${encodeLinkValue(district)}"
}