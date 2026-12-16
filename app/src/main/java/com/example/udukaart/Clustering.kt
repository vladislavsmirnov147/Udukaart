package com.example.udukaart

import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

data class PhotoMarker(
    val id: Long,
    val latitude: Double,
    val longitude: Double
)

data class PhotoCluster(
    val latitude: Double,
    val longitude: Double,
    val members: List<PhotoMarker>
) {
    val count: Int
        get() = members.size
}

data class ClusteringResult(
    val singles: List<PhotoMarker>,
    val clusters: List<PhotoCluster>
) {
    val totalCount: Int
        get() = singles.size + clusters.sumOf { it.count }
}

data class PhotoGridCell(
    val x: Long,
    val y: Long
)

fun gridCell(
    photo: PhotoMarker,
    zoom: Double,
    cellSizePx: Double = 64.0
): PhotoGridCell {
    require(zoom.isFinite() && zoom in 0.0..24.0)
    require(cellSizePx.isFinite() && cellSizePx > 0)
    require(photo.latitude in -90.0..90.0)
    require(photo.longitude in -180.0..180.0)

    val worldSize = 256.0 * 2.0.pow(zoom)

    val latitude = photo.latitude.coerceIn(
        -85.05112878,
        85.05112878
    )

    val sine = sin(
        Math.toRadians(latitude)
    )

    val x = (photo.longitude + 180.0) /
            360.0 * worldSize

    val y = (
            0.5 - ln(
                (1.0 + sine) / (1.0 - sine)
            ) / (4.0 * Math.PI)
            ) * worldSize

    return PhotoGridCell(
        x = floor(x / cellSizePx).toLong(),
        y = floor(y / cellSizePx).toLong()
    )
}

fun bucketsOf(
    photos: List<PhotoMarker>,
    zoom: Double,
    cellSizePx: Double = 64.0
): Map<PhotoGridCell, List<PhotoMarker>> {
    return photos.groupBy {
        gridCell(it, zoom, cellSizePx)
    }
}

fun clusterPhotos(
    photos: List<PhotoMarker>,
    zoom: Double,
    cellSizePx: Double = 64.0
): ClusteringResult {
    val singles = mutableListOf<PhotoMarker>()
    val clusters = mutableListOf<PhotoCluster>()

    val buckets = bucketsOf(
        photos,
        zoom,
        cellSizePx
    )

    for (members in buckets.values) {
        if (members.size == 1) {
            singles.add(members.first())
        } else {
            clusters.add(
                PhotoCluster(
                    latitude = members
                        .map { it.latitude }
                        .average(),
                    longitude = members
                        .map { it.longitude }
                        .average(),
                    members = members.toList()
                )
            )
        }
    }

    return ClusteringResult(
        singles = singles,
        clusters = clusters
    )
}

fun clusterPhotoRows(
    photos: List<PhotoEntity>,
    zoom: Double,
    cellSizePx: Double = 64.0
): ClusteringResult {
    val markers = photos.mapNotNull { photo ->
        val latitude = photo.latitude
            ?: return@mapNotNull null

        val longitude = photo.longitude
            ?: return@mapNotNull null

        PhotoMarker(
            id = photo.id,
            latitude = latitude,
            longitude = longitude
        )
    }

    return clusterPhotos(
        markers,
        zoom,
        cellSizePx
    )
}