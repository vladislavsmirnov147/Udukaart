package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class MergeTest {

    private fun span(
        from: Double,
        to: Double,
        time: Long,
        segmentId: Long = 1
    ): MergeSpan {
        return MergeSpan(
            segmentId = segmentId,
            fromM = from,
            toM = to,
            openedAtMillis = time
        )
    }

    private fun state(
        vararg spans: MergeSpan
    ): MergeState {
        return MergeState(
            openings = spans.toSet()
        )
    }

    private val first = state(
        span(0.0, 60.0, 1000)
    )

    private val second = state(
        span(40.0, 100.0, 2000)
    )

    private val third = state(
        span(80.0, 120.0, 3000)
    )

    @Test
    fun overlappingMetersAreNotCountedTwice() {
        val merged = mergeStates(
            first,
            second
        )

        assertEquals(
            100.0,
            mergedMeters(merged),
            0.0001
        )

        println(
            "Meters before merge: " +
                    "${mergedMeters(first) + mergedMeters(second)}"
        )

        println(
            "Meters after merge: ${mergedMeters(merged)}"
        )
    }

    @Test
    fun overlappingMetersKeepEarliestTime() {
        val merged = mergeStates(
            first,
            second
        )

        val expected = listOf(
            span(0.0, 60.0, 1000),
            span(60.0, 100.0, 2000)
        )

        assertEquals(
            expected,
            mergedCoverage(merged)
        )

        println(
            "Earliest coverage: ${mergedCoverage(merged)}"
        )
    }

    @Test
    fun mergeIsIdempotent() {
        val merged = mergeStates(
            first,
            second
        )

        assertEquals(
            merged,
            mergeStates(merged, merged)
        )

        println("Idempotent: true")
    }

    @Test
    fun mergeIsCommutative() {
        assertEquals(
            mergeStates(first, second),
            mergeStates(second, first)
        )

        println("Commutative: true")
    }

    @Test
    fun mergeIsAssociative() {
        val left = mergeStates(
            mergeStates(first, second),
            third
        )

        val right = mergeStates(
            first,
            mergeStates(second, third)
        )

        assertEquals(left, right)

        println("Associative: true")
    }

    @Test
    fun differentSegmentsRemainSeparate() {
        val merged = mergeStates(
            state(span(0.0, 50.0, 1000, 1)),
            state(span(0.0, 50.0, 2000, 2))
        )

        assertEquals(
            100.0,
            mergedMeters(merged),
            0.0001
        )

        assertEquals(
            2,
            mergedCoverage(merged).size
        )
    }

    @Test
    fun adjacentIntervalsAreCombined() {
        val merged = mergeStates(
            state(span(0.0, 50.0, 1000)),
            state(span(50.0, 100.0, 1000))
        )

        assertEquals(
            listOf(
                span(0.0, 100.0, 1000)
            ),
            mergedCoverage(merged)
        )
    }

    @Test
    fun deletionRemovesOlderOpenings() {
        val original = state(
            span(0.0, 100.0, 1000)
        )

        val deleted = deleteMergeCity(
            original,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        assertEquals(
            0.0,
            mergedMeters(deleted),
            0.0001
        )

        assertEquals(
            1,
            deleted.markers.size
        )

        assertTrue(
            deleted.openings.isEmpty()
        )

        println(
            "Meters after deletion: ${mergedMeters(deleted)}"
        )
    }

    @Test
    fun deletionDoesNotAffectOtherSegments() {
        val original = state(
            span(0.0, 50.0, 1000, 1),
            span(0.0, 70.0, 1000, 2)
        )

        val deleted = deleteMergeCity(
            original,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        assertEquals(
            listOf(
                span(0.0, 70.0, 1000, 2)
            ),
            mergedCoverage(deleted)
        )
    }

    @Test
    fun sameMeterOpenedBeforeAndAfterDeletion() {
        val old = state(
            span(0.0, 100.0, 1000)
        )

        val newer = state(
            span(0.0, 100.0, 3000)
        )

        val marker = MergeState(
            markers = setOf(
                DeletionMarker(
                    cityId = 1,
                    segmentIds = setOf(1L),
                    deletedAtMillis = 2000
                )
            )
        )

        val combined = mergeStates(
            old,
            newer
        )

        assertEquals(
            2,
            combined.openings.size
        )

        val result = mergeStates(
            combined,
            marker
        )

        assertEquals(
            listOf(
                span(0.0, 100.0, 3000)
            ),
            mergedCoverage(result)
        )

        println(
            "Stored opening times before deletion: " +
                    "${combined.openings.size}"
        )

        println(
            "Opening time after deletion: " +
                    "${mergedCoverage(result).first().openedAtMillis}"
        )

        println(
            "Meters after reopening: ${mergedMeters(result)}"
        )
    }

    @Test
    fun keepingOnlyEarliestTimeLosesNewOpening() {
        val combined = mergeStates(
            state(span(0.0, 100.0, 1000)),
            state(span(0.0, 100.0, 3000))
        )

        val earliestOnly = MergeState(
            openings = mergedCoverage(
                combined
            ).toSet()
        )

        val incorrect = deleteMergeCity(
            earliestOnly,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        val correct = deleteMergeCity(
            combined,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        assertEquals(
            0.0,
            mergedMeters(incorrect),
            0.0001
        )

        assertEquals(
            100.0,
            mergedMeters(correct),
            0.0001
        )

        println(
            "Earliest only: ${mergedMeters(incorrect)} meters"
        )

        println(
            "All opening times: ${mergedMeters(correct)} meters"
        )
    }

    @Test
    fun deletionMergeIsAssociative() {
        val old = state(
            span(0.0, 100.0, 1000)
        )

        val newer = state(
            span(50.0, 150.0, 3000)
        )

        val deleted = deleteMergeCity(
            MergeState(),
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        val left = mergeStates(
            mergeStates(old, newer),
            deleted
        )

        val right = mergeStates(
            old,
            mergeStates(newer, deleted)
        )

        assertEquals(left, right)

        assertEquals(
            100.0,
            mergedMeters(left),
            0.0001
        )
    }

    @Test
    fun markerIsKeptBeforeExpiration() {
        val deleted = deleteMergeCity(
            first,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        val cleaned = cleanupMergeMarkers(
            deleted,
            nowMillis =
                2000 + MARKER_TTL_MILLIS - 1
        )

        assertEquals(
            1,
            cleaned.markers.size
        )
    }

    @Test
    fun expiredMarkerCleanupDoesNotRestoreHistory() {
        val deleted = deleteMergeCity(
            first,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        val cleaned = cleanupMergeMarkers(
            deleted,
            nowMillis =
                2000 + MARKER_TTL_MILLIS
        )

        assertTrue(
            cleaned.markers.isEmpty()
        )

        assertTrue(
            cleaned.openings.isEmpty()
        )

        assertEquals(
            0.0,
            mergedMeters(cleaned),
            0.0001
        )

        println("Expired markers: ${cleaned.markers.size}")

        println(
            "Meters after cleanup: ${mergedMeters(cleaned)}"
        )
    }

    @Test
    fun staleDeviceCanRestoreHistoryAfterExpiration() {
        val offlineDevice = state(
            span(0.0, 60.0, 1000)
        )

        val deleted = deleteMergeCity(
            offlineDevice,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        val beforeExpiration = mergeStates(
            deleted,
            offlineDevice
        )

        assertEquals(
            0.0,
            mergedMeters(beforeExpiration),
            0.0001
        )

        val cleaned = cleanupMergeMarkers(
            deleted,
            nowMillis =
                2000 + MARKER_TTL_MILLIS
        )

        val afterExpiration = mergeStates(
            cleaned,
            offlineDevice
        )

        assertEquals(
            60.0,
            mergedMeters(afterExpiration),
            0.0001
        )

        println(
            "Offline device before expiration: " +
                    "${mergedMeters(beforeExpiration)} meters"
        )

        println(
            "Offline device after expiration: " +
                    "${mergedMeters(afterExpiration)} meters"
        )
    }

    @Test
    fun clockSkewCanKeepOldHistory() {
        val realOpeningTime = 1000L

        val wrongOpeningTime =
            realOpeningTime + 3_600_000L

        val original = state(
            span(
                0.0,
                50.0,
                wrongOpeningTime
            )
        )

        val deleted = deleteMergeCity(
            original,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 2000
        )

        assertEquals(
            50.0,
            mergedMeters(deleted),
            0.0001
        )

        println(
            "Clock skew: 1 hour"
        )

        println(
            "Incorrectly retained meters: ${mergedMeters(deleted)}"
        )
    }

    @Test
    fun threeDeviceScenario() {
        val deviceA = state(
            span(0.0, 60.0, 1000)
        )

        val deviceB = state(
            span(40.0, 100.0, 2000)
        )

        val deviceC = state(
            span(80.0, 120.0, 4000)
        )

        val beforeDeletion = mergeStates(
            mergeStates(deviceA, deviceB),
            deviceC
        )

        assertEquals(
            120.0,
            mergedMeters(beforeDeletion),
            0.0001
        )

        val deletedA = deleteMergeCity(
            deviceA,
            cityId = 1,
            segmentIds = setOf(1L),
            deletedAtMillis = 3000
        )

        val reopenedB = mergeStates(
            deviceB,
            state(
                span(20.0, 90.0, 5000)
            )
        )

        val finalState = mergeStates(
            mergeStates(deletedA, reopenedB),
            deviceC
        )

        val anotherOrder = mergeStates(
            deviceC,
            mergeStates(reopenedB, deletedA)
        )

        assertEquals(
            finalState,
            anotherOrder
        )

        assertEquals(
            listOf(
                span(20.0, 80.0, 5000),
                span(80.0, 120.0, 4000)
            ),
            mergedCoverage(finalState)
        )

        assertEquals(
            100.0,
            mergedMeters(finalState),
            0.0001
        )

        println(
            "Three devices before deletion: " +
                    "${mergedMeters(beforeDeletion)} meters"
        )

        println(
            "Three devices after deletion and reopening: " +
                    "${mergedMeters(finalState)} meters"
        )

        println(
            "Final coverage: ${mergedCoverage(finalState)}"
        )
    }
}