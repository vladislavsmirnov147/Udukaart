package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class CollageTest {

    @Test
    fun onePhotoLayout() {
        val layout = collageLayout(1)

        assertEquals(1, layout.columns)
        assertEquals(1, layout.rows)
        assertEquals(1, layout.cells.size)
        assertEquals(1080, layout.width)
        assertEquals(1032, layout.cells.first().width)

        println(
            "One photo: ${layout.width} x ${layout.height}"
        )
    }

    @Test
    fun fourPhotoLayout() {
        val layout = collageLayout(4)

        assertEquals(2, layout.columns)
        assertEquals(2, layout.rows)
        assertEquals(4, layout.cells.size)

        println(
            "Four photos: ${layout.width} x ${layout.height}"
        )
    }

    @Test
    fun ninePhotoLayout() {
        val layout = collageLayout(9)

        assertEquals(3, layout.columns)
        assertEquals(3, layout.rows)
        assertEquals(9, layout.cells.size)

        println(
            "Nine photos: ${layout.width} x ${layout.height}"
        )
    }

    @Test
    fun incompleteRowContainsOnlyExistingPhotos() {
        val layout = collageLayout(5)

        assertEquals(3, layout.columns)
        assertEquals(2, layout.rows)
        assertEquals(5, layout.cells.size)
    }

    @Test
    fun cellsFitExactWidth() {
        for (count in 1..9) {
            val layout = collageLayout(count)

            val firstRow = layout.cells.take(
                layout.columns
            )

            assertEquals(
                24,
                firstRow.first().left
            )

            assertEquals(
                1056,
                firstRow.last().right
            )

            val totalWidth =
                firstRow.sumOf { it.width } +
                        48 +
                        12 * (layout.columns - 1)

            assertEquals(
                1080,
                totalWidth
            )
        }
    }

    @Test
    fun gapsAreCorrect() {
        val layout = collageLayout(9)

        assertEquals(
            12,
            layout.cells[1].left -
                    layout.cells[0].right
        )

        assertEquals(
            12,
            layout.cells[3].top -
                    layout.cells[0].bottom
        )
    }

    @Test
    fun footerDoesNotOverlapPhotos() {
        for (count in 1..9) {
            val layout = collageLayout(count)

            assertTrue(
                layout.cells.all {
                    it.bottom < layout.footer.top
                }
            )

            assertEquals(
                120,
                layout.footer.height
            )

            assertEquals(
                layout.height,
                layout.footer.bottom
            )
        }
    }

    @Test
    fun landscapeImageIsCroppedFromCenter() {
        val crop = centerCrop(
            4000,
            3000,
            300,
            300
        )

        assertEquals(
            CollageRect(
                500,
                0,
                3500,
                3000
            ),
            crop
        )

        println("Landscape crop: $crop")
    }

    @Test
    fun portraitImageIsCroppedFromCenter() {
        val crop = centerCrop(
            3000,
            4000,
            300,
            300
        )

        assertEquals(
            CollageRect(
                0,
                500,
                3000,
                3500
            ),
            crop
        )

        println("Portrait crop: $crop")
    }

    @Test
    fun sameAspectRatioDoesNotCrop() {
        val crop = centerCrop(
            1200,
            800,
            600,
            400
        )

        assertEquals(
            CollageRect(
                0,
                0,
                1200,
                800
            ),
            crop
        )
    }

    @Test
    fun rectangularTargetPreservesAspectRatio() {
        val crop = centerCrop(
            4000,
            3000,
            600,
            300
        )

        assertEquals(
            2.0,
            crop.width.toDouble() / crop.height,
            0.000001
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyCollageIsRejected() {
        collageLayout(0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun tooManyPhotosAreRejected() {
        collageLayout(10)
    }

    @Test
    fun ninePhotoBitmapMemoryEstimate() {
        val layout = collageLayout(9)

        val outputBytes =
            layout.width.toLong() *
                    layout.height * 4

        val largestCellBytes =
            layout.cells.maxOf {
                it.width.toLong() *
                        it.height * 4
            }

        val estimate =
            outputBytes + largestCellBytes

        println("Output bitmap bytes: $outputBytes")
        println("Largest cell bytes: $largestCellBytes")
        println("Estimated bitmap bytes: $estimate")
        println(
            "Estimated bitmap MiB: ${
                estimate / 1048576.0
            }"
        )

        assertTrue(
            estimate < 10 * 1024 * 1024
        )
    }
}