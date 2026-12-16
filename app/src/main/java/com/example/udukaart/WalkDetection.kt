package com.example.udukaart

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity

interface WalkDetection {
    fun subscribe(onWalkDetected: () -> Unit)
    fun unsubscribe()
}

class DemoWalkDetection : WalkDetection {
    private var listener: (() -> Unit)? = null

    override fun subscribe(onWalkDetected: () -> Unit) {
        listener = onWalkDetected
    }

    override fun unsubscribe() {
        listener = null
    }
}

class RealWalkDetection(
    private val context: Context
) : WalkDetection {

    private val client =
        ActivityRecognition.getClient(context)

    private val pendingIntent: PendingIntent
        get() = PendingIntent.getBroadcast(
            context,
            1402,
            Intent(
                context,
                WalkingReceiver::class.java
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_MUTABLE
        )

    @SuppressLint("MissingPermission")
    override fun subscribe(onWalkDetected: () -> Unit) {
        if (!discoveryPermissionsGranted(context)) return

        client.requestActivityTransitionUpdates(
            ActivityTransitionRequest(
                brokenTransitions()
            ),
            pendingIntent
        ).addOnFailureListener {
            Log.e("Walking", "Subscription failed", it)
        }
    }

    override fun unsubscribe() {
        try {
            client.removeActivityTransitionUpdates(
                pendingIntent
            ).addOnFailureListener {
                Log.e("Walking", "Removal failed", it)
            }
        } catch (e: SecurityException) {
            Log.e("Walking", "Permission missing", e)
        }
    }
}

class WalkingReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {
        val enabled = context.getSharedPreferences(
            "discovery_settings",
            Context.MODE_PRIVATE
        ).getBoolean("enabled", false)

        if (!enabled ||
            !discoveryPermissionsGranted(context)
        ) {
            context.stopService(
                Intent(context, TrackingService::class.java)
            )
            return
        }

        val result =
            ActivityTransitionResult.extractResult(intent)
                ?: return

        result.transitionEvents.forEach { event ->
            if (event.activityType != DetectedActivity.WALKING) {
                return@forEach
            }

            val service =
                Intent(context, TrackingService::class.java)

            if (
                event.transitionType ==
                ActivityTransition.ACTIVITY_TRANSITION_ENTER
            ) {
                service.action = "START_WALKING"
                service.putExtra("walking", true)

                try {
                    ContextCompat.startForegroundService(
                        context,
                        service
                    )
                } catch (e: Exception) {
                    Log.e("Walking", "Start failed", e)
                }
            } else if (
                event.transitionType ==
                ActivityTransition.ACTIVITY_TRANSITION_EXIT
            ) {
                context.stopService(service)
            }
        }
    }
}