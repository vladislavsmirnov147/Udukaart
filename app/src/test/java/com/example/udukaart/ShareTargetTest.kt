package com.example.udukaart

import org.junit.Assert.assertEquals
import org.junit.Test

class ShareTargetTest {

    private val send =
        "android.intent.action.SEND"

    private val multiple =
        "android.intent.action.SEND_MULTIPLE"

    private val first =
        "content://gallery/images/1"

    private val second =
        "content://gallery/images/2"

    @Test
    fun oneImage() {
        assertEquals(
            ShareResult.Success(listOf(first)),
            parseSharedImages(
                send,
                "image/jpeg",
                listOf(first)
            )
        )
    }

    @Test
    fun multipleImages() {
        assertEquals(
            ShareResult.Success(
                listOf(first, second)
            ),
            parseSharedImages(
                multiple,
                "image/*",
                listOf(first, second)
            )
        )
    }

    @Test
    fun wrongType() {
        assertEquals(
            ShareResult.Rejected(
                ShareError.INVALID_TYPE
            ),
            parseSharedImages(
                send,
                "text/plain",
                listOf(first)
            )
        )
    }

    @Test
    fun fileUriRejected() {
        assertEquals(
            ShareResult.Rejected(
                ShareError.INVALID_URI
            ),
            parseSharedImages(
                send,
                "image/jpeg",
                listOf("file:///storage/photo.jpg")
            )
        )
    }

    @Test
    fun emptyIntent() {
        assertEquals(
            ShareResult.Rejected(
                ShareError.INVALID_ACTION
            ),
            parseSharedImages(
                null,
                null,
                emptyList()
            )
        )
    }

    @Test
    fun emptyStream() {
        assertEquals(
            ShareResult.Rejected(
                ShareError.EMPTY_STREAM
            ),
            parseSharedImages(
                send,
                "image/jpeg",
                emptyList()
            )
        )
    }

    @Test
    fun tooManyImages() {
        val images = List(10) {
            "content://gallery/images/$it"
        }

        assertEquals(
            ShareResult.Rejected(
                ShareError.TOO_MANY_PHOTOS
            ),
            parseSharedImages(
                multiple,
                "image/jpeg",
                images
            )
        )
    }

    @Test
    fun maximumImagesAccepted() {
        val images = List(9) {
            "content://gallery/images/$it"
        }

        assertEquals(
            ShareResult.Success(images),
            parseSharedImages(
                multiple,
                "image/jpeg",
                images
            )
        )
    }

    @Test
    fun internetUriRejected() {
        assertEquals(
            ShareResult.Rejected(
                ShareError.INVALID_URI
            ),
            parseSharedImages(
                send,
                "image/jpeg",
                listOf("https://example.com/photo.jpg")
            )
        )
    }

    @Test
    fun districtShortcutRoundTrip() {
        val link = buildDistrictLink(
            "Tallinn",
            "Kesklinn"
        )

        assertEquals(
            DeepLinkResult.Success(
                DeepLinkRoute.District(
                    "Tallinn",
                    "Kesklinn"
                )
            ),
            parseDeepLink(link) { city, district ->
                city == "Tallinn" &&
                        district == "Kesklinn"
            }
        )

        println("District shortcut: $link")
    }

    @Test
    fun mapShortcutRoundTrip() {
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

        println("Map shortcut: $link")
    }
}