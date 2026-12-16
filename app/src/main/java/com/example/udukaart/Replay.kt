package com.example.udukaart

import java.io.File

data class ReplayThresholds(
    val maxAccuracy: Float = 30f,
    val minDistance: Double = 2.0,
    val minSpeed: Double = 0.3,
    val maxSpeed: Double = 2.5
)

data class ReplayDecision(
    val accepted: Boolean,
    val reason: String
)

data class ReplayEntry(
    val point: TrackPoint,
    val walking: Boolean,
    val steps: Long?,
    val expectedWalking: Boolean?,
    val decision: ReplayDecision
)

data class ReplayResult(
    val total: Int,
    val filtered: Int,
    val accepted: Int,
    val falsePositives: Int,
    val falseNegatives: Int
)

fun replayDecision(
    previous: TrackPoint?,
    current: TrackPoint,
    walking: Boolean,
    steps: Long?,
    thresholds: ReplayThresholds
): ReplayDecision {
    if (current.accuracyMeters > thresholds.maxAccuracy) {
        return ReplayDecision(false, "ACCURACY")
    }

    if (previous == null) {
        return ReplayDecision(false, "FIRST_POINT")
    }

    val seconds =
        (current.timeMillis - previous.timeMillis) / 1000.0

    if (seconds <= 0) {
        return ReplayDecision(false, "TIME")
    }

    val distance = trackDistance(previous, current)

    if (distance < thresholds.minDistance) {
        return ReplayDecision(false, "DISTANCE")
    }

    val speed = distance / seconds

    if (speed > thresholds.maxSpeed) {
        return ReplayDecision(false, "SPEED")
    }

    val accepted = walkingDecision(
        walkingTransition = walking,
        walkingSpeed = speed in
                thresholds.minSpeed..thresholds.maxSpeed,
        steps = steps
    )

    return if (accepted) {
        ReplayDecision(true, "WALKING")
    } else {
        ReplayDecision(false, "NOT_WALKING")
    }
}

class ReplayRecorder(private val file: File) {

    @Synchronized
    fun append(entry: ReplayEntry) {
        file.parentFile?.mkdirs()

        val point = entry.point

        val line = listOf(
            point.latitude,
            point.longitude,
            point.accuracyMeters,
            point.timeMillis,
            point.speedMs ?: "",
            entry.walking,
            entry.steps ?: "",
            entry.expectedWalking ?: "",
            entry.decision.accepted,
            entry.decision.reason
        ).joinToString(";")

        file.appendText(line + "\n")
    }

    @Synchronized
    fun read(): List<ReplayEntry> {
        if (!file.exists()) return emptyList()

        return file.readLines().mapNotNull { line ->
            runCatching {
                val parts = line.split(";")

                ReplayEntry(
                    point = TrackPoint(
                        latitude = parts[0].toDouble(),
                        longitude = parts[1].toDouble(),
                        accuracyMeters = parts[2].toFloat(),
                        timeMillis = parts[3].toLong(),
                        speedMs = parts[4].toFloatOrNull()
                    ),
                    walking = parts[5].toBoolean(),
                    steps = parts[6].toLongOrNull(),
                    expectedWalking =
                        parts[7].toBooleanStrictOrNull(),
                    decision = ReplayDecision(
                        parts[8].toBoolean(),
                        parts[9]
                    )
                )
            }.getOrNull()
        }
    }
}

fun replayTrack(
    entries: List<ReplayEntry>,
    thresholds: ReplayThresholds = ReplayThresholds()
): ReplayResult {
    var previous: TrackPoint? = null
    var accepted = 0
    var falsePositives = 0
    var falseNegatives = 0

    for (entry in entries) {
        val decision = replayDecision(
            previous,
            entry.point,
            entry.walking,
            entry.steps,
            thresholds
        )

        if (decision.accepted) {
            accepted++

            if (entry.expectedWalking == false) {
                falsePositives++
            }
        } else if (entry.expectedWalking == true) {
            falseNegatives++
        }

        if (
            decision.accepted ||
            decision.reason == "FIRST_POINT"
        ) {
            previous = entry.point
        }
    }

    return ReplayResult(
        total = entries.size,
        filtered = entries.size - accepted,
        accepted = accepted,
        falsePositives = falsePositives,
        falseNegatives = falseNegatives
    )
}