package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ReplayTest {

    private fun point(
        meters: Double,
        seconds: Long,
        accuracy: Float = 5f
    ) = TrackPoint(
        latitude = 59.4 + meters / 111195.0,
        longitude = 24.7,
        accuracyMeters = accuracy,
        timeMillis = seconds * 1000L
    )

    private fun entry(
        point: TrackPoint,
        walking: Boolean = true,
        expected: Boolean? = true
    ) = ReplayEntry(
        point = point,
        walking = walking,
        steps = 5L,
        expectedWalking = expected,
        decision = ReplayDecision(false, "TEST")
    )

    @Test
    fun emptyReplay() {
        val result = replayTrack(emptyList())

        assertEquals(0, result.total)
        assertEquals(0, result.accepted)
    }

    @Test
    fun walkingIsAccepted() {
        val decision = replayDecision(
            point(0.0, 0),
            point(5.0, 5),
            true,
            5L,
            ReplayThresholds()
        )

        assertTrue(decision.accepted)
        assertEquals("WALKING", decision.reason)
    }

    @Test
    fun inaccuratePointIsRejected() {
        val decision = replayDecision(
            point(0.0, 0),
            point(5.0, 5, 100f),
            true,
            5L,
            ReplayThresholds()
        )

        assertFalse(decision.accepted)
        assertEquals("ACCURACY", decision.reason)
    }

    @Test
    fun fastMovementIsRejected() {
        val decision = replayDecision(
            point(0.0, 0),
            point(100.0, 1),
            false,
            null,
            ReplayThresholds()
        )

        assertFalse(decision.accepted)
        assertEquals("SPEED", decision.reason)
    }

    @Test
    fun changingOneThresholdChangesResult() {
        val entries = listOf(
            entry(point(0.0, 0), expected = null),
            entry(point(5.0, 5, 20f))
        )

        val original = ReplayThresholds()

        val changed = original.copy(
            maxAccuracy = 10f
        )

        assertEquals(
            1,
            replayTrack(entries, original).accepted
        )

        assertEquals(
            0,
            replayTrack(entries, changed).accepted
        )
    }

    @Test
    fun falsePositiveIsCounted() {
        val entries = listOf(
            entry(point(0.0, 0), expected = null),
            entry(point(5.0, 5), expected = false)
        )

        assertEquals(
            1,
            replayTrack(entries).falsePositives
        )
    }

    @Test
    fun falseNegativeIsCounted() {
        val entries = listOf(
            entry(point(0.0, 0), expected = null),
            entry(point(100.0, 1), expected = true)
        )

        assertEquals(
            1,
            replayTrack(entries).falseNegatives
        )
    }

    @Test
    fun rejectedPointIsSaved() {
        val file = File.createTempFile(
            "replay",
            ".csv"
        )

        try {
            val recorder = ReplayRecorder(file)

            val original = entry(
                point(0.0, 0)
            ).copy(
                decision = ReplayDecision(
                    false,
                    "ACCURACY"
                )
            )

            recorder.append(original)

            val restored = ReplayRecorder(file).read()

            assertEquals(1, restored.size)
            assertFalse(restored.first().decision.accepted)
            assertEquals(
                "ACCURACY",
                restored.first().decision.reason
            )
        } finally {
            file.delete()
        }
    }
}