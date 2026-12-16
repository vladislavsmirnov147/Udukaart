package com.example.udukaart

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.provider.MediaStore
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID

data class CollageProgress(
    val completed: Int,
    val total: Int
)

data class CollageImage(
    val bitmap: Bitmap,
    val layout: CollageLayout,
    val bitmapBytes: Long,
    val largestSourceBytes: Long
) {
    val estimatedWorkingBitmapBytes: Long
        get() = bitmapBytes + largestSourceBytes
}

fun drawCityCoverage(
    canvas: Canvas,
    footer: CollageRect,
    city: String,
    percent: Double
) {
    val paint = Paint(
        Paint.ANTI_ALIAS_FLAG
    )

    paint.color = Color.rgb(25, 45, 55)

    canvas.drawRect(
        footer.left.toFloat(),
        footer.top.toFloat(),
        footer.right.toFloat(),
        footer.bottom.toFloat(),
        paint
    )

    paint.color = Color.WHITE
    paint.textSize = 36f
    paint.typeface = Typeface.DEFAULT_BOLD

    canvas.drawText(
        city.take(35),
        32f,
        footer.top + 46f,
        paint
    )

    paint.textSize = 26f
    paint.typeface = Typeface.DEFAULT

    val coverage = String.format(
        Locale.US,
        "%.1f%%",
        percent.coerceIn(0.0, 100.0)
    )

    canvas.drawText(
        "Avastatud: $coverage",
        32f,
        footer.top + 88f,
        paint
    )
}

class CollageRenderer(
    private val context: Context,
    private val imageLoader: ImageLoader =
        ImageLoader(context)
) {
    suspend fun render(
        sources: List<Uri>,
        city: String,
        percent: Double,
        onProgress: (CollageProgress) -> Unit = {}
    ): CollageImage = withContext(
        Dispatchers.IO
    ) {
        val layout = collageLayout(
            sources.size
        )

        val output = Bitmap.createBitmap(
            layout.width,
            layout.height,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(output)

        canvas.drawColor(Color.WHITE)

        val paint = Paint(
            Paint.ANTI_ALIAS_FLAG or
                    Paint.FILTER_BITMAP_FLAG
        )

        var largestSourceBytes = 0L

        try {
            onProgress(
                CollageProgress(
                    0,
                    sources.size
                )
            )

            sources.forEachIndexed { index, uri ->
                val cell = layout.cells[index]

                val request = ImageRequest.Builder(
                    context
                )
                    .data(uri)
                    .size(
                        cell.width,
                        cell.height
                    )
                    .scale(Scale.FILL)
                    .allowHardware(false)
                    .memoryCachePolicy(
                        coil.request.CachePolicy.DISABLED
                    )
                    .build()

                val result =
                    imageLoader.execute(request)

                if (result !is SuccessResult) {
                    throw IOException(
                        "Pilti ei saa laadida"
                    )
                }

                val bitmap =
                    result.drawable.toBitmap()

                largestSourceBytes = maxOf(
                    largestSourceBytes,
                    bitmap.allocationByteCount.toLong()
                )

                val crop = centerCrop(
                    bitmap.width,
                    bitmap.height,
                    cell.width,
                    cell.height
                )

                canvas.drawBitmap(
                    bitmap,
                    Rect(
                        crop.left,
                        crop.top,
                        crop.right,
                        crop.bottom
                    ),
                    Rect(
                        cell.left,
                        cell.top,
                        cell.right,
                        cell.bottom
                    ),
                    paint
                )

                onProgress(
                    CollageProgress(
                        index + 1,
                        sources.size
                    )
                )
            }

            drawCityCoverage(
                canvas,
                layout.footer,
                city,
                percent
            )

            CollageImage(
                bitmap = output,
                layout = layout,
                bitmapBytes =
                    output.allocationByteCount.toLong(),
                largestSourceBytes =
                    largestSourceBytes
            )
        } catch (e: Throwable) {
            output.recycle()
            throw e
        }
    }
}

suspend fun writeCollageFile(
    context: Context,
    bitmap: Bitmap
): File = withContext(Dispatchers.IO) {
    val directory = File(
        context.cacheDir,
        "collages"
    ).apply {
        mkdirs()
    }

    val file = File(
        directory,
        "collage_${UUID.randomUUID()}.jpg"
    )

    try {
        file.outputStream().use {
            check(
                bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    90,
                    it
                )
            )
        }

        file
    } catch (e: Throwable) {
        file.delete()
        throw e
    }
}

suspend fun saveCollageToGallery(
    context: Context,
    bitmap: Bitmap
): Uri = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver

    val values = ContentValues().apply {
        put(
            MediaStore.Images.Media.DISPLAY_NAME,
            "Udukaart_${UUID.randomUUID()}.jpg"
        )

        put(
            MediaStore.Images.Media.MIME_TYPE,
            "image/jpeg"
        )

        put(
            MediaStore.Images.Media.RELATIVE_PATH,
            "Pictures/Udukaart"
        )

        put(
            MediaStore.Images.Media.IS_PENDING,
            1
        )
    }

    val uri = resolver.insert(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        values
    ) ?: throw IOException(
        "Galerii kirjet ei saa luua"
    )

    try {
        val output =
            resolver.openOutputStream(uri)
                ?: throw IOException(
                    "Faili ei saa avada"
                )

        output.use {
            check(
                bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    90,
                    it
                )
            )
        }

        val completed = ContentValues().apply {
            put(
                MediaStore.Images.Media.IS_PENDING,
                0
            )
        }

        check(
            resolver.update(
                uri,
                completed,
                null,
                null
            ) == 1
        )

        uri
    } catch (e: Throwable) {
        resolver.delete(
            uri,
            null,
            null
        )

        throw e
    }
}