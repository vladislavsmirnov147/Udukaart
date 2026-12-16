package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class WorkChainTest {

    @Test
    fun correctStepOrder() {
        assertEquals(
            listOf(
                ChainStep.DOWNLOAD,
                ChainStep.PROCESS,
                ChainStep.SAVE
            ),
            chainPlan()
        )
    }

    @Test
    fun chainStartsAtZero() {
        assertEquals(
            0,
            chainProgress(
                ChainStep.DOWNLOAD,
                0
            )
        )
    }

    @Test
    fun firstStepHalfway() {
        assertEquals(
            16,
            chainProgress(
                ChainStep.DOWNLOAD,
                50
            )
        )
    }

    @Test
    fun firstStepCompleted() {
        assertEquals(
            33,
            chainProgress(
                ChainStep.DOWNLOAD,
                100
            )
        )
    }

    @Test
    fun secondStepHalfway() {
        assertEquals(
            50,
            chainProgress(
                ChainStep.PROCESS,
                50
            )
        )
    }

    @Test
    fun secondStepCompleted() {
        assertEquals(
            66,
            chainProgress(
                ChainStep.PROCESS,
                100
            )
        )
    }

    @Test
    fun thirdStepHalfway() {
        assertEquals(
            83,
            chainProgress(
                ChainStep.SAVE,
                50
            )
        )
    }

    @Test
    fun chainEndsAtHundred() {
        assertEquals(
            100,
            chainProgress(
                ChainStep.SAVE,
                100
            )
        )
    }

    @Test
    fun negativeProgressIsLimited() {
        assertEquals(
            0,
            chainProgress(
                ChainStep.DOWNLOAD,
                -20
            )
        )
    }

    @Test
    fun excessiveProgressIsLimited() {
        assertEquals(
            100,
            chainProgress(
                ChainStep.SAVE,
                150
            )
        )
    }

    @Test
    fun progressNeverDecreases() {
        val values = chainPlan().flatMap { step ->
            (0..100).map {
                chainProgress(step, it)
            }
        }

        assertTrue(
            values.zipWithNext().all {
                it.first <= it.second
            }
        )
    }

    @Test
    fun firstStepCanStart() {
        assertTrue(
            canStartChainStep(
                ChainStep.DOWNLOAD,
                emptyMap()
            )
        )
    }

    @Test
    fun secondStepWaitsForFirst() {
        assertFalse(
            canStartChainStep(
                ChainStep.PROCESS,
                mapOf(
                    ChainStep.DOWNLOAD to
                            ChainState.RUNNING
                )
            )
        )
    }

    @Test
    fun secondStepStartsAfterSuccess() {
        assertTrue(
            canStartChainStep(
                ChainStep.PROCESS,
                mapOf(
                    ChainStep.DOWNLOAD to
                            ChainState.SUCCESS
                )
            )
        )
    }

    @Test
    fun failedFirstStepBlocksNext() {
        assertFalse(
            canStartChainStep(
                ChainStep.PROCESS,
                mapOf(
                    ChainStep.DOWNLOAD to
                            ChainState.FAILED
                )
            )
        )
    }

    @Test
    fun cancelledStepBlocksNext() {
        assertFalse(
            canStartChainStep(
                ChainStep.SAVE,
                mapOf(
                    ChainStep.DOWNLOAD to
                            ChainState.SUCCESS,
                    ChainStep.PROCESS to
                            ChainState.CANCELLED
                )
            )
        )
    }

    @Test
    fun failedSecondStepBlocksSaving() {
        assertFalse(
            canStartChainStep(
                ChainStep.SAVE,
                mapOf(
                    ChainStep.DOWNLOAD to
                            ChainState.SUCCESS,
                    ChainStep.PROCESS to
                            ChainState.FAILED
                )
            )
        )
    }

    @Test
    fun thirdStepRequiresBothPreviousSteps() {
        assertTrue(
            canStartChainStep(
                ChainStep.SAVE,
                mapOf(
                    ChainStep.DOWNLOAD to
                            ChainState.SUCCESS,
                    ChainStep.PROCESS to
                            ChainState.SUCCESS
                )
            )
        )
    }
}