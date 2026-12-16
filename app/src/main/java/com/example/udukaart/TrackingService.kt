package com.example.udukaart

import android.app.Service
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

class TrackingService : Service() {

    private val scope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var trackingJob: Job? = null

    private val preferences by lazy {
        getSharedPreferences("walking_session", MODE_PRIVATE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        when (intent?.action) {
            "STOP_WALKING" -> {
                trackingJob?.cancel()
                preferences.edit().clear().apply()
                stopSelf()
                return START_NOT_STICKY
            }

            "START_WALKING" -> {
                startTracking()
            }
        }

        return START_NOT_STICKY
    }

    private fun startTracking() {
        if (trackingJob?.isActive == true) return

        val manager =
            getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(
            NotificationChannel(
                "walking",
                "Kõnni jälgimine",
                NotificationManager.IMPORTANCE_LOW
            )
        )

        val notification = NotificationCompat.Builder(
            this,
            "walking"
        )
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Udukaart")
            .setContentText("Kõnni jälgimine")
            .setOngoing(true)
            .build()

        startForeground(10, notification)

        val accumulator = StepAccumulator(
            previous = preferences.getLong("raw", -1L)
                .takeIf { it >= 0 },
            total = preferences.getLong("total", 0L)
        )

        trackingJob = scope.launch {
            var steps: Long? = null
            var previousSteps: Long? = null
            var previousPoint: TrackPoint? = null

            val sensorJob = launch {
                stepEvidence(accumulator).collect { evidence ->
                    steps = when (evidence) {
                        is StepEvidence.Counting -> evidence.steps
                        StepEvidence.NoSensor -> null
                        StepEvidence.NoPermission -> null
                        StepEvidence.Waiting -> null
                    }

                    steps?.let {
                        preferences.edit()
                            .putLong("total", it)
                            .apply()
                    }
                }
            }

            try {
                brokenTrack().collect { point ->
                    val previous = previousPoint

                    if (point.accuracyMeters > TRACK_MAX_ACCURACY) {
                        return@collect
                    }

                    if (previous == null) {
                        previousPoint = point
                        previousSteps = steps
                        return@collect
                    }

                    val delta = stepDelta(
                        previousSteps,
                        steps
                    )

                    val speed = point.speedMs?.toDouble()
                        ?: (
                                trackDistance(previous, point) /
                                        ((point.timeMillis -
                                                previous.timeMillis) / 1000.0)
                                )

                    val accepted =
                        pairAccepts(previous, point) &&
                                walkingDecision(
                                    walkingTransition = true,
                                    walkingSpeed = speed in 0.3..2.5,
                                    steps = delta
                                )

                    android.util.Log.i(
                        "Tracking",
                        "Accepted=$accepted steps=$delta speed=$speed"
                    )

                    if (accepted) {
                        previousPoint = point
                        previousSteps = steps
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e(
                    "Tracking",
                    "Tracking stopped",
                    e
                )
            } finally {
                sensorJob.cancel()
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}