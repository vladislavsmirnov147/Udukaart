package com.example.udukaart

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

interface PhotoRows {
    suspend fun insert(photo: PhotoEntity): Long
    suspend fun photo(id: Long): PhotoEntity?
    suspend fun delete(id: Long)
}

fun pickedPhotoTime(
    file: File,
    pickedAtMillis: Long
): Long {
    return try {
        val exif = ExifInterface(file)

        val date = exif.getAttribute(
            ExifInterface.TAG_DATETIME_ORIGINAL
        ) ?: return pickedAtMillis

        val formatter = DateTimeFormatter
            .ofPattern("uuuu:MM:dd HH:mm:ss")
            .withResolverStyle(ResolverStyle.STRICT)

        val local = LocalDateTime.parse(
            date,
            formatter
        )

        val offset = exif.getAttribute(
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL
        )

        val instant = if (offset.isNullOrBlank()) {
            local.atZone(
                ZoneId.systemDefault()
            ).toInstant()
        } else {
            local.toInstant(
                ZoneOffset.of(offset)
            )
        }

        val millis = instant.toEpochMilli()

        if (millis > pickedAtMillis) {
            pickedAtMillis
        } else {
            millis
        }
    } catch (e: Exception) {
        pickedAtMillis
    }
}

class PhotoLibrary(
    private val context: Context,
    private val rows: PhotoRows,
    private val store: PhotoStore = PhotoStore(context),
    private val thumbnail: suspend (File) -> File = {
        store.writeThumbnail(
            it,
            thumbnailFileName(it.name)
        )
    },
) {
    suspend fun addTaken(
        source: File,
        takenAtMillis: Long,
        place: Point?
    ): Long {
        store.stripLocation(source)

        val thumb = thumbnail(source)

        return rows.insert(
            PhotoEntity(
                fileName = source.name,
                thumbnailName = thumb.name,
                takenAtMillis = takenAtMillis,
                latitude = place?.lat,
                longitude = place?.lon,
                streetId = null
            )
        )
    }

    suspend fun addPicked(
        uri: Uri,
        pickedAtMillis: Long
    ): Long {
        val target = store.photoFile(
            photoFileName()
        )

        val thumbFile = store.thumbnailFile(
            thumbnailFileName(target.name)
        )

        try {
            val input = context.contentResolver
                .openInputStream(uri)
                ?: throw IOException(
                    "Fotot ei saa avada"
                )

            input.use { source ->
                target.outputStream().use { output ->
                    source.copyTo(output)
                }
            }

            val takenAt = pickedPhotoTime(
                target,
                pickedAtMillis
            )

            store.stripLocation(target)

            val thumb = thumbnail(target)

            return rows.insert(
                PhotoEntity(
                    fileName = target.name,
                    thumbnailName = thumb.name,
                    takenAtMillis = takenAt,
                    latitude = null,
                    longitude = null,
                    streetId = null
                )
            )
        } catch (e: Exception) {
            target.delete()
            thumbFile.delete()
            throw e
        }
    }

    suspend fun deletePhoto(id: Long) {
        val photo = rows.photo(id) ?: return

        val original = store.photoFile(
            photo.fileName
        )

        val thumb = store.thumbnailFile(
            photo.thumbnailName
        )

        if (original.exists() && !original.delete()) {
            throw IOException(
                "Foto kustutamine ebaõnnestus"
            )
        }

        if (thumb.exists() && !thumb.delete()) {
            throw IOException(
                "Pisipildi kustutamine ebaõnnestus"
            )
        }

        rows.delete(id)
    }

    fun fileFor(photo: PhotoEntity): File =
        store.photoFile(photo.fileName)
}