package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class DeepLinkTest {

    private fun assertRejected(
        link: String,
        error: DeepLinkError
    ) {
        val result = parseDeepLink(link)

        assertEquals(
            DeepLinkResult.Rejected(error),
            result
        )

        println("$link -> ${error.name}")
    }

    @Test
    fun validPlaceLink() {
        val result = parseDeepLink(
            "udukaart://koht?lat=59.437&lon=24.745"
        )

        assertEquals(
            DeepLinkResult.Success(
                DeepLinkRoute.Place(
                    59.437,
                    24.745
                )
            ),
            result
        )

        println("Valid place: $result")
    }

    @Test
    fun similarSchemeIsRejected() {
        assertRejected(
            "udukaartfake://koht?lat=59&lon=24",
            DeepLinkError.INVALID_SCHEME
        )
    }

    @Test
    fun httpsSchemeIsRejected() {
        assertRejected(
            "https://koht?lat=59&lon=24",
            DeepLinkError.INVALID_SCHEME
        )
    }

    @Test
    fun adminTargetIsRejected() {
        assertRejected(
            "udukaart://admin",
            DeepLinkError.UNKNOWN_TARGET
        )
    }

    @Test
    fun malformedLinkIsRejected() {
        assertRejected(
            "udukaart://koht?lat=%ZZ&lon=24",
            DeepLinkError.INVALID_LINK
        )
    }

    @Test
    fun missingLatitudeIsRejected() {
        assertRejected(
            "udukaart://koht?lon=24",
            DeepLinkError.MISSING_PARAMETER
        )
    }

    @Test
    fun missingLongitudeIsRejected() {
        assertRejected(
            "udukaart://koht?lat=59",
            DeepLinkError.MISSING_PARAMETER
        )
    }

    @Test
    fun emptyParameterIsRejected() {
        assertRejected(
            "udukaart://koht?lat=&lon=24",
            DeepLinkError.MISSING_PARAMETER
        )
    }

    @Test
    fun unknownParameterIsRejected() {
        assertRejected(
            "udukaart://koht?lat=59&lon=24&admin=true",
            DeepLinkError.UNKNOWN_PARAMETER
        )
    }

    @Test
    fun duplicateParameterIsRejected() {
        assertRejected(
            "udukaart://koht?lat=59&lat=60&lon=24",
            DeepLinkError.DUPLICATE_PARAMETER
        )
    }

    @Test
    fun nonNumericCoordinateIsRejected() {
        assertRejected(
            "udukaart://koht?lat=abc&lon=24",
            DeepLinkError.INVALID_COORDINATE
        )
    }

    @Test
    fun nanCoordinateIsRejected() {
        assertRejected(
            "udukaart://koht?lat=NaN&lon=24",
            DeepLinkError.INVALID_COORDINATE
        )
    }

    @Test
    fun infiniteCoordinateIsRejected() {
        assertRejected(
            "udukaart://koht?lat=Infinity&lon=24",
            DeepLinkError.INVALID_COORDINATE
        )
    }

    @Test
    fun latitudeOutsideEarthIsRejected() {
        assertRejected(
            "udukaart://koht?lat=91&lon=24",
            DeepLinkError.OUT_OF_RANGE
        )
    }

    @Test
    fun longitudeOutsideEarthIsRejected() {
        assertRejected(
            "udukaart://koht?lat=59&lon=181",
            DeepLinkError.OUT_OF_RANGE
        )
    }

    @Test
    fun negativeCoordinateOutsideEarthIsRejected() {
        assertRejected(
            "udukaart://koht?lat=-91&lon=-181",
            DeepLinkError.OUT_OF_RANGE
        )
    }

    @Test
    fun earthBoundaryIsAccepted() {
        val result = parseDeepLink(
            "udukaart://koht?lat=-90&lon=180"
        )

        assertEquals(
            DeepLinkResult.Success(
                DeepLinkRoute.Place(
                    -90.0,
                    180.0
                )
            ),
            result
        )
    }

    @Test
    fun fragmentIsRejected() {
        assertRejected(
            "udukaart://koht?lat=59&lon=24#admin",
            DeepLinkError.INVALID_LINK
        )
    }

    @Test
    fun userInfoIsRejected() {
        assertRejected(
            "udukaart://admin@koht?lat=59&lon=24",
            DeepLinkError.INVALID_LINK
        )
    }

    @Test
    fun portIsRejected() {
        assertRejected(
            "udukaart://koht:123?lat=59&lon=24",
            DeepLinkError.INVALID_LINK
        )
    }

    @Test
    fun extraPathIsRejected() {
        assertRejected(
            "udukaart://koht/admin?lat=59&lon=24",
            DeepLinkError.INVALID_LINK
        )
    }

    @Test
    fun oversizedLinkIsRejected() {
        assertRejected(
            "udukaart://koht?lat=" +
                    "1".repeat(3000),
            DeepLinkError.INVALID_LINK
        )
    }

    @Test
    fun placeLinkRoundTrip() {
        val link = buildPlaceLink(
            59.437,
            24.745
        )

        assertEquals(
            DeepLinkResult.Success(
                DeepLinkRoute.Place(
                    59.437,
                    24.745
                )
            ),
            parseDeepLink(link)
        )

        println("Place round trip: $link")
    }

    @Test
    fun districtLinkRoundTrip() {
        val link = buildDistrictLink(
            "Tallinn",
            "Põhja-Tallinn"
        )

        val result = parseDeepLink(link) {
                city, district ->
            city == "Tallinn" &&
                    district == "Põhja-Tallinn"
        }

        assertEquals(
            DeepLinkResult.Success(
                DeepLinkRoute.District(
                    "Tallinn",
                    "Põhja-Tallinn"
                )
            ),
            result
        )

        println("District round trip: $link")
    }

    @Test
    fun lockedDistrictIsRejected() {
        assertRejected(
            buildDistrictLink(
                "Tallinn",
                "Kesklinn"
            ),
            DeepLinkError.LOCKED_CONTENT
        )
    }

    @Test
    fun districtCannotUnlockItself() {
        assertRejected(
            "udukaart://linnaosa" +
                    "?linn=Tallinn&nimi=Kesklinn" +
                    "&unlocked=true",
            DeepLinkError.UNKNOWN_PARAMETER
        )
    }

    @Test
    fun districtWithSpecialCharactersRoundTrip() {
        val city = "Tallinn"
        val district = "Põhja & Lääne"

        val link = buildDistrictLink(
            city,
            district
        )

        val result = parseDeepLink(link) {
                c, d ->
            c == city && d == district
        }

        assertEquals(
            DeepLinkResult.Success(
                DeepLinkRoute.District(
                    city,
                    district
                )
            ),
            result
        )

        println("Encoded district: $link")
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPlaceCannotBeBuilt() {
        buildPlaceLink(
            100.0,
            24.0
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyDistrictCannotBeBuilt() {
        buildDistrictLink(
            "Tallinn",
            ""
        )
    }
}