package com.example.udukaart

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

sealed interface StepEvidence {
    data object NoSensor : StepEvidence
    data object NoPermission : StepEvidence
    data object Waiting : StepEvidence
    data class Counting(val steps: Long) : StepEvidence
}

class StepAccumulator(
    private var previous: Long? = null,
    private var total: Long = 0L
) {
    fun update(raw: Long): Long {
        val old = previous

        if (old != null) {
            total += if (raw >= old) {
                raw - old
            } else {
                raw.coerceAtLeast(0L)
            }
        }

        previous = raw
        return total
    }

    fun current(): Long = total
}

fun stepDelta(
    previous: Long?,
    current: Long?
): Long? {
    if (previous == null || current == null) return null

    return (current - previous).coerceAtLeast(0L)
}

fun Context.stepEvidence(
    accumulator: StepAccumulator = StepAccumulator()
): Flow<StepEvidence> = callbackFlow {
    val manager =
        getSystemService(Context.SENSOR_SERVICE) as SensorManager

    val sensor =
        manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    if (sensor == null) {
        trySend(StepEvidence.NoSensor)
        close()
        return@callbackFlow
    }

    if (
        Build.VERSION.SDK_INT >= 29 &&
        ContextCompat.checkSelfPermission(
            this@stepEvidence,
            Manifest.permission.ACTIVITY_RECOGNITION
        ) != PackageManager.PERMISSION_GRANTED
    ) {
        trySend(StepEvidence.NoPermission)
        close()
        return@callbackFlow
    }

    trySend(StepEvidence.Waiting)

    val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val total = accumulator.update(
                event.values[0].toLong()
            )

            trySend(StepEvidence.Counting(total))
        }

        override fun onAccuracyChanged(
            sensor: Sensor?,
            accuracy: Int
        ) = Unit
    }

    val registered = try {
        manager.registerListener(
            listener,
            sensor,
            SensorManager.SENSOR_DELAY_NORMAL
        )
    } catch (e: SecurityException) {
        trySend(StepEvidence.NoPermission)
        close()
        return@callbackFlow
    }

    if (!registered) {
        trySend(StepEvidence.NoSensor)
        close()
        return@callbackFlow
    }

    awaitClose {
        manager.unregisterListener(listener)
    }
}

fun walkingDecision(
    walkingTransition: Boolean,
    walkingSpeed: Boolean,
    steps: Long?,
    excludedActivity: Boolean = false
): Boolean {
    if (excludedActivity) return false

    val evidence = listOf(
        walkingTransition,
        walkingSpeed,
        steps != null && steps > 0
    ).count { it }

    return evidence >= 2
}