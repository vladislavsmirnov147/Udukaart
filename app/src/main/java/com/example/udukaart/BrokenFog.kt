package com.example.udukaart

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.util.LruCache
import com.google.android.gms.maps.model.Tile
import com.google.android.gms.maps.model.TileProvider
import java.io.ByteArrayOutputStream

class SimpleFogProvider(
    private val state: FogState,
    private val cityBox: () -> BoundingBox? = { null }
) : TileProvider {

    private val cache =
        object : LruCache<String, ByteArray>(
            4 * 1024 * 1024
        ) {
            override fun sizeOf(
                key: String,
                value: ByteArray
            ): Int = value.size
        }

    override fun getTile(
        x: Int,
        y: Int,
        zoom: Int
    ): Tile {
        val tile = TileId(zoom, x, y)
        val bounds = tileBounds(tile)

        val key = "$zoom/$x/$y@${state.version()}"

        cache.get(key)?.let {
            return Tile(FOG_TILE_SIZE, FOG_TILE_SIZE, it)
        }

        val bitmap = Bitmap.createBitmap(
            FOG_TILE_SIZE,
            FOG_TILE_SIZE,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)

        canvas.drawColor(
            Color.argb(210, 206, 214, 224)
        )

        val centerLat =
            (bounds.minLat + bounds.maxLat) / 2.0

        val width = metersToPixels(
            20.0,
            centerLat,
            zoom
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = width

            xfermode = PorterDuffXfermode(
                PorterDuff.Mode.CLEAR
            )
        }

        val padding = 10.0

        val latDelta =
            metersToLatitudeDegrees(padding)

        val lonDelta =
            metersToLongitudeDegrees(
                padding,
                centerLat
            )

        val expanded = BoundingBox(
            bounds.minLat - latDelta,
            bounds.maxLat + latDelta,
            bounds.minLon - lonDelta,
            bounds.maxLon + lonDelta
        )

        for (hole in state.holesIn(expanded)) {
            val start = fogPointAt(
                hole.segment,
                hole.fromM
            ) ?: continue

            val end = fogPointAt(
                hole.segment,
                hole.toM
            ) ?: continue

            val (ax, ay) = pointInTile(
                start.latitude,
                start.longitude,
                tile
            )

            val (bx, by) = pointInTile(
                end.latitude,
                end.longitude,
                tile
            )

            canvas.drawLine(
                ax, ay, bx, by, paint
            )
        }

        val output = ByteArrayOutputStream()

        bitmap.compress(
            Bitmap.CompressFormat.PNG,
            100,
            output
        )

        bitmap.recycle()

        val bytes = output.toByteArray()

        cache.put(key, bytes)

        return Tile(FOG_TILE_SIZE, FOG_TILE_SIZE, bytes)
    }
}

class SimplePendingFog(
    private val fog: FogState,
    private val record:
    suspend (TrackPoint) -> List<SpanWrite>
) {
    suspend fun onPoint(point: TrackPoint) {
        val p = GeoPoint(
            point.latitude,
            point.longitude
        )

        val guess = fog.near(p).minByOrNull {
            distanceToSegment(p, it)
        }

        if (guess != null) {
            fog.showPending(
                guess.id,
                fogMeterAlong(p, guess)
            )
        }

        try {
            val writes = record(point)
            fog.confirm(writes)
        } finally {
            if (guess != null) {
                fog.clearPending(guess.id)
            }
        }
    }
}
