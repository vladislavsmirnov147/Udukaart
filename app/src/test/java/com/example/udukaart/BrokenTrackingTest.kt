package com.example.udukaart

import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.DetectedActivity
import org.junit.Assert.*
import org.junit.Test

class BrokenTrackingTest {

    @Test
    fun walkingStarts() {
        assertTrue(
            brokenWalkingAfter(
                DetectedActivity.WALKING,
                ActivityTransition.ACTIVITY_TRANSITION_ENTER
            )
        )
    }

    @Test
    fun walkingStops() {
        assertFalse(
            brokenWalkingAfter(
                DetectedActivity.WALKING,
                ActivityTransition.ACTIVITY_TRANSITION_EXIT
            )
        )
    }

    @Test
    fun runningIsNotWalking() {
        assertFalse(
            brokenWalkingAfter(
                DetectedActivity.RUNNING,
                ActivityTransition.ACTIVITY_TRANSITION_ENTER
            )
        )
    }
}