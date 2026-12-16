package com.example.udukaart

import android.service.quicksettings.Tile

data class DiscoveryStatus(
    val enabled: Boolean,
    val permissionsGranted: Boolean,
    val recording: Boolean,
    val openedMeters: Int,
    val percent: Int,
    val batteryExempt: Boolean
)

data class DiscoveryTileModel(
    val state: Int,
    val label: String,
    val subtitle: String
)

fun discoveryTileModel(
    status: DiscoveryStatus
): DiscoveryTileModel =
    when {
        !status.enabled ->
            DiscoveryTileModel(
                Tile.STATE_INACTIVE,
                "Udukaart",
                "Välja lülitatud"
            )

        !status.permissionsGranted ->
            DiscoveryTileModel(
                Tile.STATE_UNAVAILABLE,
                "Udukaart",
                "Luba puudub"
            )

        status.recording ->
            DiscoveryTileModel(
                Tile.STATE_ACTIVE,
                "Salvestab",
                "${status.openedMeters} m · ${status.percent}%"
            )

        else ->
            DiscoveryTileModel(
                Tile.STATE_ACTIVE,
                "Ootab kõndi",
                if (status.batteryExempt) {
                    "${status.percent}% avastatud"
                } else {
                    "Aku piirangud · ${status.percent}%"
                }
            )
    }

fun shouldUpdateDiscoveryTile(
    panelOpen: Boolean,
    previous: DiscoveryTileModel?,
    current: DiscoveryTileModel
): Boolean =
    panelOpen && previous != current