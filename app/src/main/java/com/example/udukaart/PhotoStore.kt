package com.example.udukaart

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID

data class Point(
    val lat: Double,
    val lon: Double
)

data class PhotoEntity(
    val id: Long = 0,
    val fileName: String,
    val thumbnailName: String,
    val takenAtMillis: Long,
    val latitude: Double?,
    val longitude: Double?,
    val streetId: Long?
)

fun photoFileName(): String =
    "${UUID.randomUUID()}.jpg"

fun thumbnailFileName(name: String): String =
    "thumb_$name"

class PhotoStore(context: Context) {

    val photos = File(context.filesDir, "photos")
        .apply { mkdirs() }

    val thumbnails = File(context.filesDir, "thumbnails")
        .apply { mkdirs() }

    fun photoFile(name: String): File =
        File(photos, name)

    fun thumbnailFile(name: String): File =
        File(thumbnails, name)

    fun stripLocation(file: File) {
        val exif = ExifInterface(file)

        val tags = listOf(
            "GPSLatitude",
            "GPSLatitudeRef",
            "GPSLongitude",
            "GPSLongitudeRef",
            "GPSAltitude",
            "GPSAltitudeRef",
            "GPSTimeStamp",
            "GPSDateStamp",
            "GPSProcessingMethod",
            "GPSAreaInformation",
            "GPSDestLatitude",
            "GPSDestLatitudeRef",
            "GPSDestLongitude",
            "GPSDestLongitudeRef",
            "GPSDestBearing",
            "GPSDestBearingRef",
            "GPSDestDistance",
            "GPSDestDistanceRef",
            "GPSMapDatum",
            "GPSHPositioningError"
        )

        tags.forEach {
            exif.setAttribute(it, null)
        }

        exif.saveAttributes()
    }

    fun writeThumbnail(
        source: File,
        name: String
    ): File {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        BitmapFactory.decodeFile(
            source.absolutePath,
            bounds
        )

        require(bounds.outWidth > 0)
        require(bounds.outHeight > 0)

        var sample = 1

        while (
            maxOf(
                bounds.outWidth,
                bounds.outHeight
            ) / sample > 600
        ) {
            sample *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
        }

        val bitmap = requireNotNull(
            BitmapFactory.decodeFile(
                source.absolutePath,
                options
            )
        )

        val scale = minOf(
            1.0,
            300.0 / maxOf(
                bitmap.width,
                bitmap.height
            )
        )

        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )

        val target = thumbnailFile(name)

        try {
            target.outputStream().use {
                check(
                    scaled.compress(
                        Bitmap.CompressFormat.JPEG,
                        85,
                        it
                    )
                )
            }
        } finally {
            if (scaled !== bitmap) {
                scaled.recycle()
            }

            bitmap.recycle()
        }

        return target
    }
}