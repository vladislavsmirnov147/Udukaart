package com.example.udukaart

import android.content.Context

class ReplaySettings(context: Context) {

    private val preferences =
        context.getSharedPreferences(
            "replay_settings",
            Context.MODE_PRIVATE
        )

    fun load(): ReplayThresholds =
        ReplayThresholds(
            maxAccuracy =
                preferences.getFloat("accuracy", 30f),
            minDistance =
                preferences.getFloat("distance", 2f).toDouble(),
            minSpeed =
                preferences.getFloat("min_speed", 0.3f).toDouble(),
            maxSpeed =
                preferences.getFloat("max_speed", 2.5f).toDouble()
        )

    fun save(thresholds: ReplayThresholds) {
        preferences.edit()
            .putFloat("accuracy", thresholds.maxAccuracy)
            .putFloat("distance", thresholds.minDistance.toFloat())
            .putFloat("min_speed", thresholds.minSpeed.toFloat())
            .putFloat("max_speed", thresholds.maxSpeed.toFloat())
            .apply()
    }
}