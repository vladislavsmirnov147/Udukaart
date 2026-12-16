package com.example.udukaart

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class LocationPermission {
    NOT_ASKED,
    DENIED_ONCE,
    DENIED_PERMANENTLY,
    COARSE,
    FINE
}

data class TrackPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timeMillis: Long,
    val speedMs: Float? = null
)

private fun Context.hasTrackingPermission(
    permission: String
): Boolean {
    return ContextCompat.checkSelfPermission(
        this,
        permission
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun BrokenLocationButton(onGranted: () -> Unit) {
    val context = LocalContext.current

    val preferences = remember {
        context.getSharedPreferences(
            "tracking_permissions",
            Context.MODE_PRIVATE
        )
    }

    var fineGranted by remember {
        mutableStateOf(
            context.hasTrackingPermission(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )
    }

    val backgroundLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) onGranted()
        }

    val foregroundLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            fineGranted =
                results[Manifest.permission.ACCESS_FINE_LOCATION] == true

            if (fineGranted) onGranted()
        }

    Button(
        onClick = {
            if (!fineGranted) {
                preferences.edit()
                    .putBoolean("asked", true)
                    .apply()

                foregroundLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } else if (
                Build.VERSION.SDK_INT >= 29 &&
                !context.hasTrackingPermission(
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION
                )
            ) {
                backgroundLauncher.launch(
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION
                )
            } else {
                onGranted()
            }
        }
    ) {
        Text(
            if (fineGranted) {
                "Taustaluba"
            } else {
                "Luba täpne asukoht"
            }
        )
    }
}

fun Context.brokenPermissionState(
    activity: Activity
): LocationPermission {
    if (hasTrackingPermission(
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    ) return LocationPermission.FINE

    if (hasTrackingPermission(
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    ) return LocationPermission.COARSE

    val asked = getSharedPreferences(
        "tracking_permissions",
        Context.MODE_PRIVATE
    ).getBoolean("asked", false)

    if (!asked) return LocationPermission.NOT_ASKED

    val rationale =
        ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION
        )

    return if (rationale) {
        LocationPermission.DENIED_ONCE
    } else {
        LocationPermission.DENIED_PERMANENTLY
    }
}

fun brokenTransitions(): List<ActivityTransition> =
    listOf(
        ActivityTransition.ACTIVITY_TRANSITION_ENTER,
        ActivityTransition.ACTIVITY_TRANSITION_EXIT
    ).map { transition ->
        ActivityTransition.Builder()
            .setActivityType(DetectedActivity.WALKING)
            .setActivityTransition(transition)
            .build()
    }

fun brokenWalkingAfter(
    activityType: Int,
    transitionType: Int
): Boolean =
    activityType == DetectedActivity.WALKING &&
            transitionType ==
            ActivityTransition.ACTIVITY_TRANSITION_ENTER

@SuppressLint("MissingPermission")
fun Context.brokenTrack(): Flow<TrackPoint> = callbackFlow {
    if (!hasTrackingPermission(
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    ) {
        close(SecurityException("Location permission missing"))
        return@callbackFlow
    }

    val client =
        LocationServices.getFusedLocationProviderClient(
            this@brokenTrack
        )

    val request = LocationRequest.Builder(
        Priority.PRIORITY_HIGH_ACCURACY,
        5000L
    )
        .setMinUpdateIntervalMillis(2000L)
        .setMaxUpdateAgeMillis(0L)
        .build()

    val callback = object : LocationCallback() {
        override fun onLocationResult(
            result: LocationResult
        ) {
            result.locations.forEach { location ->
                val age =
                    System.currentTimeMillis() - location.time

                if (age in 0L..10000L) {
                    trySend(location.toBrokenTrackPoint())
                }
            }
        }
    }

    client.requestLocationUpdates(
        request,
        callback,
        Looper.getMainLooper()
    ).addOnFailureListener {
        close(it)
    }

    awaitClose {
        client.removeLocationUpdates(callback)
    }
}

private fun Location.toBrokenTrackPoint() =
    TrackPoint(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else 999f,
        timeMillis = time,
        speedMs = if (hasSpeed()) speed else null
    )