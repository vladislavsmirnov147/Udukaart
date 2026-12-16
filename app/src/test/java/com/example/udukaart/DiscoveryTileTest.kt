package com.example.udukaart

import android.service.quicksettings.Tile
import org.junit.Assert.*
import org.junit.Test

class DiscoveryTileTest {

    private val base = DiscoveryStatus(
        enabled = true,
        permissionsGranted = true,
        recording = false,
        openedMeters = 120,
        percent = 25,
        batteryExempt = true
    )

    @Test
    fun recordingIsActive() {
        val model = discoveryTileModel(
            base.copy(recording = true)
        )

        assertEquals(
            Tile.STATE_ACTIVE,
            model.state
        )

        assertEquals(
            "Salvestab",
            model.label
        )

        assertEquals(
            "120 m · 25%",
            model.subtitle
        )
    }

    @Test
    fun waitingIsActive() {
        val model = discoveryTileModel(base)

        assertEquals(
            Tile.STATE_ACTIVE,
            model.state
        )

        assertEquals(
            "Ootab kõndi",
            model.label
        )
    }

    @Test
    fun missingPermissionIsUnavailable() {
        val model = discoveryTileModel(
            base.copy(
                permissionsGranted = false
            )
        )

        assertEquals(
            Tile.STATE_UNAVAILABLE,
            model.state
        )

        assertEquals(
            "Luba puudub",
            model.subtitle
        )
    }

    @Test
    fun disabledIsInactive() {
        val model = discoveryTileModel(
            base.copy(enabled = false)
        )

        assertEquals(
            Tile.STATE_INACTIVE,
            model.state
        )
    }

    @Test
    fun disabledOverridesMissingPermission() {
        val model = discoveryTileModel(
            base.copy(
                enabled = false,
                permissionsGranted = false,
                recording = true
            )
        )

        assertEquals(
            Tile.STATE_INACTIVE,
            model.state
        )

        assertEquals(
            "Välja lülitatud",
            model.subtitle
        )
    }

    @Test
    fun batteryRestrictionChangesWaitingText() {
        val allowed = discoveryTileModel(base)

        val restricted = discoveryTileModel(
            base.copy(batteryExempt = false)
        )

        assertNotEquals(
            allowed.subtitle,
            restricted.subtitle
        )

        assertEquals(
            Tile.STATE_ACTIVE,
            restricted.state
        )

        assertTrue(
            restricted.subtitle.contains(
                "Aku piirangud"
            )
        )
    }

    @Test
    fun sameModelDoesNotUpdate() {
        val model = discoveryTileModel(base)

        assertFalse(
            shouldUpdateDiscoveryTile(
                true,
                model,
                model
            )
        )
    }

    @Test
    fun newMeterUpdatesOpenPanel() {
        val previous = discoveryTileModel(
            base.copy(recording = true)
        )

        val current = discoveryTileModel(
            base.copy(
                recording = true,
                openedMeters = 121
            )
        )

        assertTrue(
            shouldUpdateDiscoveryTile(
                true,
                previous,
                current
            )
        )
    }

    @Test
    fun closedPanelDoesNotUpdate() {
        val previous = discoveryTileModel(base)

        val current = discoveryTileModel(
            base.copy(recording = true)
        )

        assertFalse(
            shouldUpdateDiscoveryTile(
                false,
                previous,
                current
            )
        )
    }

    @Test
    fun firstModelUpdatesOpenPanel() {
        assertTrue(
            shouldUpdateDiscoveryTile(
                true,
                null,
                discoveryTileModel(base)
            )
        )
    }

    @Test
    fun changedPercentageUpdatesPanel() {
        val previous = discoveryTileModel(base)

        val current = discoveryTileModel(
            base.copy(percent = 26)
        )

        assertTrue(
            shouldUpdateDiscoveryTile(
                true,
                previous,
                current
            )
        )
    }

    @Test
    fun recordingIgnoresBatteryRestrictionText() {
        val first = discoveryTileModel(
            base.copy(
                recording = true,
                batteryExempt = true
            )
        )

        val second = discoveryTileModel(
            base.copy(
                recording = true,
                batteryExempt = false
            )
        )

        assertEquals(first, second)
    }
}