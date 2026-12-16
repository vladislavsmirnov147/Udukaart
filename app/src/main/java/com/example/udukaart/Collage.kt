package com.example.udukaart

data class CollageRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int
        get() = right - left

    val height: Int
        get() = bottom - top
}

data class CollageLayout(
    val width: Int,
    val height: Int,
    val columns: Int,
    val rows: Int,
    val cells: List<CollageRect>,
    val footer: CollageRect
)

fun collageColumns(count: Int): Int {
    require(count in 1..9)

    return when {
        count == 1 -> 1
        count <= 4 -> 2
        else -> 3
    }
}

fun collageLayout(
    count: Int,
    width: Int = 1080,
    margin: Int = 24,
    gap: Int = 12,
    footerHeight: Int = 120
): CollageLayout {
    require(count in 1..9)
    require(width > 0)
    require(margin >= 0)
    require(gap >= 0)
    require(footerHeight > 0)

    val columns = collageColumns(count)

    val rows = (count + columns - 1) / columns

    val availableWidth =
        width - margin * 2 - gap * (columns - 1)

    require(availableWidth >= columns)

    val cellHeight = availableWidth / columns

    val cells = (0 until count).map { index ->
        val row = index / columns
        val column = index % columns

        val left = margin +
                column * gap +
                column * availableWidth / columns

        val right = margin +
                column * gap +
                (column + 1) * availableWidth / columns

        val top = margin +
                row * (cellHeight + gap)

        CollageRect(
            left = left,
            top = top,
            right = right,
            bottom = top + cellHeight
        )
    }

    val footerTop = margin +
            rows * cellHeight +
            (rows - 1) * gap +
            margin

    val height = footerTop + footerHeight

    return CollageLayout(
        width = width,
        height = height,
        columns = columns,
        rows = rows,
        cells = cells,
        footer = CollageRect(
            left = 0,
            top = footerTop,
            right = width,
            bottom = height
        )
    )
}

fun centerCrop(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int
): CollageRect {
    require(sourceWidth > 0)
    require(sourceHeight > 0)
    require(targetWidth > 0)
    require(targetHeight > 0)

    val sourceRatio =
        sourceWidth.toDouble() / sourceHeight

    val targetRatio =
        targetWidth.toDouble() / targetHeight

    return if (sourceRatio > targetRatio) {
        val cropWidth =
            (sourceHeight * targetRatio)
                .toInt()
                .coerceIn(1, sourceWidth)

        val left =
            (sourceWidth - cropWidth) / 2

        CollageRect(
            left = left,
            top = 0,
            right = left + cropWidth,
            bottom = sourceHeight
        )
    } else {
        val cropHeight =
            (sourceWidth / targetRatio)
                .toInt()
                .coerceIn(1, sourceHeight)

        val top =
            (sourceHeight - cropHeight) / 2

        CollageRect(
            left = 0,
            top = top,
            right = sourceWidth,
            bottom = top + cropHeight
        )
    }
}