package com.example.udukaart

import android.app.Service
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import java.io.File

class TrackingService : Service() {

    private val scope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var trackingJob: Job? = null

    private val preferences by lazy {
        getSharedPreferences("walking_session", MODE_PRIVATE)
    }

    private val recorder by lazy {
        ReplayRecorder(
            File(filesDir, "walking_track.csv")
        )
    }

    private val settings by lazy {
        ReplaySettings(this)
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
            }

            "START_WALKING" -> {
                startTracking(
                    walking = intent.getBooleanExtra(
                        "walking",
                        false
                    ),
                    expectedWalking =
                        if (intent.hasExtra("expected_walking")) {
                            intent.getBooleanExtra(
                                "expected_walking",
                                false
                            )
                        } else {
                            null
                        }
                )
            }

            "REPLAY_TRACK" -> {
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        replayTrack(
                            recorder.read(),
                            settings.load()
                        )
                    }

                    android.util.Log.i(
                        "Replay",
                        result.toString()
                    )

                    if (trackingJob?.isActive != true) {
                        stopSelf()
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun startTracking(
        walking: Boolean,
        expectedWalking: Boolean?
    ) {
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
        DiscoveryRuntime.setRecording(true)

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
                    val delta = stepDelta(
                        previousSteps,
                        steps
                    )

                    val decision = replayDecision(
                        previousPoint,
                        point,
                        walking,
                        delta,
                        settings.load()
                    )

                    val entry = ReplayEntry(
                        point = point,
                        walking = walking,
                        steps = delta,
                        expectedWalking = expectedWalking,
                        decision = decision
                    )

                    withContext(Dispatchers.IO) {
                        recorder.append(entry)
                    }

                    android.util.Log.i(
                        "Tracking",
                        "Accepted=${decision.accepted} " +
                                "Reason=${decision.reason}"
                    )

                    if (
                        decision.accepted ||
                        decision.reason == "FIRST_POINT"
                    ) {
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
        DiscoveryRuntime.setRecording(false)
        scheduleVisitCheck(this)
        scope.cancel()
        super.onDestroy()
    }
}