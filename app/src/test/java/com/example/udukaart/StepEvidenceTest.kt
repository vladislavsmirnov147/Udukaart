package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class StepEvidenceTest {

    @Test
    fun firstReadingIsBaseline() {
        val counter = StepAccumulator()
        assertEquals(0L, counter.update(100L))
    }

    @Test
    fun countsNewSteps() {
        val counter = StepAccumulator()
        counter.update(100L)
        assertEquals(5L, counter.update(105L))
    }

    @Test
    fun restartKeepsTotal() {
        val counter = StepAccumulator(
            previous = 105L,
            total = 5L
        )

        assertEquals(8L, counter.update(108L))
    }

    @Test
    fun sensorResetKeepsTotal() {
        val counter = StepAccumulator(
            previous = 105L,
            total = 5L
        )

        assertEquals(7L, counter.update(2L))
    }

    @Test
    fun stepsBetweenPoints() {
        assertEquals(4L, stepDelta(10L, 14L))
    }

    @Test
    fun missingSensorData() {
        assertNull(stepDelta(null, 10L))
    }

    @Test
    fun walkingWithoutSensor() {
        assertTrue(
            walkingDecision(true, true, null)
        )
    }

    @Test
    fun stepsConfirmWalking() {
        assertTrue(
            walkingDecision(true, false, 5L)
        )
    }

    @Test
    fun stepsAloneAreNotEnough() {
        assertFalse(
            walkingDecision(false, false, 5L)
        )
    }

    @Test
    fun excludedActivityIsRejected() {
        assertFalse(
            walkingDecision(true, true, 5L, true)
        )
    }

    @Test
    fun fourSeparateStates() {
        val states = setOf(
            StepEvidence.NoSensor,
            StepEvidence.NoPermission,
            StepEvidence.Waiting,
            StepEvidence.Counting(5L)
        )

        assertEquals(4, states.size)
    }
}