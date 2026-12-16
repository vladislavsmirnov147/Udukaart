package com.example.udukaart

data class MergeSpan(
    val segmentId: Long,
    val fromM: Double,
    val toM: Double,
    val openedAtMillis: Long
) {
    init {
        require(fromM.isFinite())
        require(toM.isFinite())
        require(fromM >= 0)
        require(toM > fromM)
        require(openedAtMillis >= 0)
    }
}

data class DeletionMarker(
    val cityId: Long,
    val segmentIds: Set<Long>,
    val deletedAtMillis: Long
)

data class MergeState(
    val openings: Set<MergeSpan> = emptySet(),
    val markers: Set<DeletionMarker> = emptySet()
)

const val MARKER_TTL_MILLIS =
    30L * 24 * 60 * 60 * 1000

private fun removeDeleted(
    openings: Set<MergeSpan>,
    markers: Set<DeletionMarker>
): Set<MergeSpan> {
    return openings.filterNot { span ->
        markers.any { marker ->
            span.segmentId in marker.segmentIds &&
                    span.openedAtMillis <= marker.deletedAtMillis
        }
    }.toSet()
}

fun mergeStates(
    first: MergeState,
    second: MergeState
): MergeState {
    val markers = first.markers + second.markers

    val openings = removeDeleted(
        first.openings + second.openings,
        markers
    )

    return MergeState(
        openings = openings,
        markers = markers
    )
}

fun deleteMergeCity(
    state: MergeState,
    cityId: Long,
    segmentIds: Set<Long>,
    deletedAtMillis: Long
): MergeState {
    val marker = DeletionMarker(
        cityId = cityId,
        segmentIds = segmentIds,
        deletedAtMillis = deletedAtMillis
    )

    return mergeStates(
        state,
        MergeState(
            markers = setOf(marker)
        )
    )
}

fun cleanupMergeMarkers(
    state: MergeState,
    nowMillis: Long,
    ttlMillis: Long = MARKER_TTL_MILLIS
): MergeState {
    require(ttlMillis > 0)

    val remainingOpenings = removeDeleted(
        state.openings,
        state.markers
    )

    val remainingMarkers = state.markers.filter {
        nowMillis < it.deletedAtMillis ||
                nowMillis - it.deletedAtMillis < ttlMillis
    }.toSet()

    return MergeState(
        openings = remainingOpenings,
        markers = remainingMarkers
    )
}

fun mergedCoverage(
    state: MergeState
): List<MergeSpan> {
    val openings = removeDeleted(
        state.openings,
        state.markers
    )

    val result = mutableListOf<MergeSpan>()

    val groups = openings
        .groupBy { it.segmentId }
        .toSortedMap()

    for ((segmentId, spans) in groups) {
        val boundaries = spans.flatMap {
            listOf(it.fromM, it.toM)
        }.distinct().sorted()

        for (index in 0 until boundaries.lastIndex) {
            val from = boundaries[index]
            val to = boundaries[index + 1]

            val earliest = spans.filter {
                it.fromM <= from &&
                        it.toM >= to
            }.minOfOrNull {
                it.openedAtMillis
            } ?: continue

            val previous = result.lastOrNull()

            if (
                previous != null &&
                previous.segmentId == segmentId &&
                previous.toM == from &&
                previous.openedAtMillis == earliest
            ) {
                result[result.lastIndex] = previous.copy(
                    toM = to
                )
            } else {
                result.add(
                    MergeSpan(
                        segmentId = segmentId,
                        fromM = from,
                        toM = to,
                        openedAtMillis = earliest
                    )
                )
            }
        }
    }

    return result
}

fun mergedMeters(
    state: MergeState
): Double {
    return mergedCoverage(state).sumOf {
        it.toM - it.fromM
    }
}