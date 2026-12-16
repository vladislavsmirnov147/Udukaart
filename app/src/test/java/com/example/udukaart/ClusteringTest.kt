package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class ClusteringTest {

    private val first = PhotoMarker(
        id = 1,
        latitude = 59.437,
        longitude = 24.753
    )

    private val second = PhotoMarker(
        id = 2,
        latitude = 59.43701,
        longitude = 24.75301
    )

    private val distant = PhotoMarker(
        id = 3,
        latitude = 58.378,
        longitude = 26.729
    )

    @Test
    fun emptyInputReturnsEmptyResult() {
        val result = clusterPhotos(
            emptyList(),
            zoom = 12.0
        )

        assertTrue(result.singles.isEmpty())
        assertTrue(result.clusters.isEmpty())
        assertEquals(0, result.totalCount)
    }

    @Test
    fun onePhotoRemainsSingle() {
        val result = clusterPhotos(
            listOf(first),
            zoom = 12.0
        )

        assertEquals(
            listOf(first),
            result.singles
        )

        assertTrue(result.clusters.isEmpty())
        assertEquals(1, result.totalCount)
    }

    @Test
    fun nearbyPhotosFormCluster() {
        val result = clusterPhotos(
            listOf(first, second),
            zoom = 12.0
        )

        assertTrue(result.singles.isEmpty())
        assertEquals(1, result.clusters.size)
        assertEquals(2, result.clusters.first().count)

        println(
            "Nearby photos: ${result.clusters.first().count}"
        )
    }

    @Test
    fun distantPhotosRemainSeparate() {
        val result = clusterPhotos(
            listOf(first, distant),
            zoom = 12.0
        )

        assertEquals(2, result.singles.size)
        assertTrue(result.clusters.isEmpty())

        println(
            "Distant single markers: ${result.singles.size}"
        )
    }

    @Test
    fun clusterCenterIsAverage() {
        val result = clusterPhotos(
            listOf(first, second),
            zoom = 12.0
        )

        val cluster = result.clusters.first()

        val expectedLatitude =
            (first.latitude + second.latitude) / 2

        val expectedLongitude =
            (first.longitude + second.longitude) / 2

        assertEquals(
            expectedLatitude,
            cluster.latitude,
            0.000000001
        )

        assertEquals(
            expectedLongitude,
            cluster.longitude,
            0.000000001
        )

        println(
            "Cluster center: ${cluster.latitude}, ${cluster.longitude}"
        )
    }

    @Test
    fun zoomSeparatesCluster() {
        val photos = listOf(first, second)

        val lowZoom = clusterPhotos(
            photos,
            zoom = 12.0
        )

        val highZoom = clusterPhotos(
            photos,
            zoom = 24.0
        )

        assertEquals(1, lowZoom.clusters.size)
        assertEquals(0, highZoom.clusters.size)
        assertEquals(2, highZoom.singles.size)

        println(
            "Zoom 12 clusters: ${lowZoom.clusters.size}"
        )

        println(
            "Zoom 24 singles: ${highZoom.singles.size}"
        )
    }

    @Test
    fun noPhotosAreLostOrDuplicated() {
        val photos = (1..100).map {
            PhotoMarker(
                id = it.toLong(),
                latitude = 59.437 + it * 0.0001,
                longitude = 24.753 + it * 0.0001
            )
        }

        val result = clusterPhotos(
            photos,
            zoom = 15.0
        )

        val returned = result.singles +
                result.clusters.flatMap {
                    it.members
                }

        assertEquals(
            photos.size,
            result.totalCount
        )

        assertEquals(
            photos.map { it.id }.sorted(),
            returned.map { it.id }.sorted()
        )

        println("Input photos: ${photos.size}")
        println("Output photos: ${result.totalCount}")
        println("Clusters: ${result.clusters.size}")
        println("Singles: ${result.singles.size}")
    }

    @Test
    fun sameInputProducesSameResult() {
        val photos = listOf(
            first,
            second,
            distant
        )

        val result = clusterPhotos(
            photos,
            zoom = 12.0
        )

        repeat(10) {
            assertEquals(
                result,
                clusterPhotos(
                    photos,
                    zoom = 12.0
                )
            )
        }

        println("Deterministic result: true")
    }

    @Test
    fun photosWithoutLocationAreNotMapped() {
        val photos = listOf(
            PhotoEntity(
                id = 1,
                fileName = "first.jpg",
                thumbnailName = "thumb_first.jpg",
                takenAtMillis = 1000,
                latitude = 59.437,
                longitude = 24.753,
                streetId = null
            ),
            PhotoEntity(
                id = 2,
                fileName = "second.jpg",
                thumbnailName = "thumb_second.jpg",
                takenAtMillis = 2000,
                latitude = null,
                longitude = null,
                streetId = null
            )
        )

        val result = clusterPhotoRows(
            photos,
            zoom = 12.0
        )

        assertEquals(1, result.totalCount)
        assertEquals(1L, result.singles.first().id)

        println("Photos in album: ${photos.size}")
        println("Photos on map: ${result.totalCount}")
    }

    @Test
    fun largeInputPreservesAllPhotos() {
        val photos = (1..10_000).map {
            PhotoMarker(
                id = it.toLong(),
                latitude = 59.4 + (it % 100) * 0.0001,
                longitude = 24.7 + (it / 100) * 0.0001
            )
        }

        val start = System.nanoTime()

        val result = clusterPhotos(
            photos,
            zoom = 15.0
        )

        val elapsed =
            (System.nanoTime() - start) / 1_000_000.0

        assertEquals(
            photos.size,
            result.totalCount
        )

        println("Large input: ${photos.size}")
        println("Large output: ${result.totalCount}")
        println("Large clusters: ${result.clusters.size}")
        println("Clustering time ms: $elapsed")
    }
}