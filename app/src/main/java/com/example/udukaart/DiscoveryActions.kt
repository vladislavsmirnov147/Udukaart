package com.example.udukaart

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

fun discoveryPermissionsGranted(
    context: Context
): Boolean =
    listOf(
        Manifest.permission.ACTIVITY_RECOGNITION,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_BACKGROUND_LOCATION
    ).all {
        ContextCompat.checkSelfPermission(
            context,
            it
        ) == PackageManager.PERMISSION_GRANTED
    }

fun discoveryActions(
    context: Context,
    subscribeAction: () -> Unit,
    unsubscribeAction: () -> Unit
): DiscoveryActions =
    object : DiscoveryActions {

        override suspend fun save(
            enabled: Boolean
        ) {
            context.getSharedPreferences(
                "discovery_settings",
                Context.MODE_PRIVATE
            ).edit()
                .putBoolean("enabled", enabled)
                .apply()
        }

        override fun permissionsGranted(): Boolean =
            discoveryPermissionsGranted(context)

        override fun subscribe() {
            subscribeAction()
        }

        override fun unsubscribe() {
            unsubscribeAction()
        }

        override fun stopRecording() {
            context.stopService(
                Intent(
                    context,
                    TrackingService::class.java
                )
            )
        }
    }