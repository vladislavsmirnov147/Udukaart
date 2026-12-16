package com.example.udukaart

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34],
    application = Application::class
)
class BrokenPhotosTest {

    private lateinit var context: Context
    private lateinit var store: PhotoStore
    private lateinit var rows: MemoryRows
    private lateinit var library: PhotoLibrary
    private lateinit var gallery: File

    private val pickedAt = 1795000000000L

    private class MemoryRows : PhotoRows {

        private val data =
            mutableMapOf<Long, PhotoEntity>()

        private var nextId = 1L

        override suspend fun insert(
            photo: PhotoEntity
        ): Long {
            val id = nextId++
            data[id] = photo.copy(id = id)
            return id
        }

        override suspend fun photo(
            id: Long
        ): PhotoEntity? = data[id]

        override suspend fun delete(id: Long) {
            data.remove(id)
        }
    }

    @Before
    fun setup() {
        context = RuntimeEnvironment.getApplication()

        store = PhotoStore(context)

        store.photos.listFiles()?.forEach {
            it.deleteRecursively()
        }

        store.thumbnails.listFiles()?.forEach {
            it.deleteRecursively()
        }

        gallery = File(
            context.cacheDir,
            "test-gallery"
        ).apply {
            deleteRecursively()
            mkdirs()
        }

        rows = MemoryRows()

        library = PhotoLibrary(
            context = context,
            rows = rows,
            store = store
        )
    }

    @After
    fun cleanup() {
        store.photos.deleteRecursively()
        store.thumbnails.deleteRecursively()
        gallery.deleteRecursively()
    }

    private fun jpeg(
        directory: File,
        name: String,
        date: String? = null,
        offset: String? = null
    ): File {
        val file = File(directory, name)

        val bitmap = Bitmap.createBitmap(
            32,
            32,
            Bitmap.Config.ARGB_8888
        )

        file.outputStream().use {
            bitmap.compress(
                Bitmap.CompressFormat.JPEG,
                90,
                it
            )
        }

        bitmap.recycle()

        val exif = ExifInterface(file)

        if (date != null) {
            exif.setAttribute(
                ExifInterface.TAG_DATETIME_ORIGINAL,
                date
            )
        }

        if (offset != null) {
            exif.setAttribute(
                ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
                offset
            )
        }

        exif.saveAttributes()

        return file
    }

    @Test
    fun pickedPhotoUsesExifTime() {
        runBlocking {
            val source = jpeg(
                gallery,
                "dated.jpg",
                "2026:01:15 12:30:00"
            )

            val expected = LocalDateTime.of(
                2026,
                1,
                15,
                12,
                30
            ).atZone(
                ZoneId.systemDefault()
            ).toInstant().toEpochMilli()

            val id = library.addPicked(
                Uri.fromFile(source),
                pickedAt
            )

            val actual =
                requireNotNull(rows.photo(id))
                    .takenAtMillis

            println("Expected EXIF time: $expected")
            println("Actual photo time: $actual")
            println("Picker time: $pickedAt")

            assertEquals(expected, actual)
        }
    }

    @Test
    fun pickedPhotoSurvivesSourceDeletion() {
        runBlocking {
            val source = jpeg(
                gallery,
                "external.jpg"
            )

            val id = library.addPicked(
                Uri.fromFile(source),
                pickedAt
            )

            val row = requireNotNull(
                rows.photo(id)
            )

            assertTrue(source.delete())

            val saved = library.fileFor(row)

            println("Source exists: ${source.exists()}")
            println("Saved photo exists: ${saved.exists()}")

            assertTrue(saved.isFile)
            assertTrue(saved.readBytes().isNotEmpty())
            assertEquals(
                store.photos.canonicalFile,
                saved.parentFile?.canonicalFile
            )

            assertTrue(
                store.thumbnailFile(
                    row.thumbnailName
                ).isFile
            )

            assertFalse(
                row.fileName.startsWith("file:")
            )
        }
    }

    @Test
    fun deletionRemovesPhotoAndThumbnail() {
        runBlocking {
            val source = jpeg(
                store.photos,
                "camera.jpg"
            )

            val id = library.addTaken(
                source,
                pickedAt,
                null
            )

            val row = requireNotNull(
                rows.photo(id)
            )

            val thumb = store.thumbnailFile(
                row.thumbnailName
            )

            assertTrue(source.exists())
            assertTrue(thumb.exists())

            library.deletePhoto(id)

            val photoCount =
                store.photos.listFiles()?.size ?: 0

            val thumbnailCount =
                store.thumbnails.listFiles()?.size ?: 0

            println("Remaining photos: $photoCount")
            println("Remaining thumbnails: $thumbnailCount")

            assertNull(rows.photo(id))
            assertEquals(0, photoCount)
            assertEquals(0, thumbnailCount)
        }
    }

    @Test
    fun missingExifTimeUsesPickerTime() {
        runBlocking {
            val source = jpeg(
                gallery,
                "missing.jpg"
            )

            val id = library.addPicked(
                Uri.fromFile(source),
                pickedAt
            )

            val actual =
                requireNotNull(rows.photo(id))
                    .takenAtMillis

            println("Missing EXIF time: $actual")

            assertEquals(pickedAt, actual)
        }
    }

    @Test
    fun invalidExifTimeUsesPickerTime() {
        runBlocking {
            val source = jpeg(
                gallery,
                "invalid.jpg",
                "2026:02:30 12:30:00"
            )

            val id = library.addPicked(
                Uri.fromFile(source),
                pickedAt
            )

            val actual =
                requireNotNull(rows.photo(id))
                    .takenAtMillis

            println("Invalid EXIF time: $actual")

            assertEquals(pickedAt, actual)
        }
    }

    @Test
    fun futureExifTimeUsesPickerTime() {
        runBlocking {
            val source = jpeg(
                gallery,
                "future.jpg",
                "2099:01:15 12:30:00"
            )

            val id = library.addPicked(
                Uri.fromFile(source),
                pickedAt
            )

            val actual =
                requireNotNull(rows.photo(id))
                    .takenAtMillis

            println("Future EXIF time: $actual")

            assertEquals(pickedAt, actual)
        }
    }

    @Test
    fun exifOffsetIsRespected() {
        runBlocking {
            val source = jpeg(
                gallery,
                "offset.jpg",
                "2026:01:15 12:30:00",
                "+03:00"
            )

            val expected = LocalDateTime.of(
                2026,
                1,
                15,
                12,
                30
            ).toInstant(
                ZoneOffset.of("+03:00")
            ).toEpochMilli()

            val id = library.addPicked(
                Uri.fromFile(source),
                pickedAt
            )

            val actual =
                requireNotNull(rows.photo(id))
                    .takenAtMillis

            println("EXIF with offset: $actual")

            assertEquals(expected, actual)
        }
    }

    @Test
    fun pickedPhotoHasNoGpsMetadata() {
        runBlocking {
            val source = jpeg(
                gallery,
                "gps.jpg"
            )

            ExifInterface(source).apply {
                setLatLong(59.437, 24.7536)
                saveAttributes()
            }

            assertNotNull(
                ExifInterface(source).latLong
            )

            val id = library.addPicked(
                Uri.fromFile(source),
                pickedAt
            )

            val row = requireNotNull(
                rows.photo(id)
            )

            val saved = library.fileFor(row)

            val savedExif = ExifInterface(saved)

            println(
                "Original GPS exists: ${
                    ExifInterface(source).latLong != null
                }"
            )

            println(
                "Saved GPS exists: ${
                    savedExif.latLong != null
                }"
            )

            assertNull(savedExif.latLong)
            assertNull(row.latitude)
            assertNull(row.longitude)

            assertNotNull(
                ExifInterface(source).latLong
            )
        }
    }
}