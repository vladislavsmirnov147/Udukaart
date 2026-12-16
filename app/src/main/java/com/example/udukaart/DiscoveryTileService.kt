package com.example.udukaart

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.service.quicksettings.TileService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine

class DiscoveryTileService : TileService() {

    private val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.Main
        )

    private var listeningJob: Job? = null

    private var panelOpen = false

    private var previous:
            DiscoveryTileModel? = null

    private val preferences by lazy {
        getSharedPreferences(
            "discovery_settings",
            Context.MODE_PRIVATE
        )
    }

    private val changes =
        kotlinx.coroutines.flow.MutableStateFlow(0L)

    private val listener =
        android.content.SharedPreferences
            .OnSharedPreferenceChangeListener { _, _ ->
                changes.value += 1
            }

    override fun onStartListening() {
        super.onStartListening()

        panelOpen = true
        previous = null

        preferences
            .registerOnSharedPreferenceChangeListener(
                listener
            )

        listeningJob?.cancel()

        val database =
            (application as UdukaartApplication)
                .container.database

        listeningJob = scope.launch {
            combine(
                DiscoveryRuntime.recording,
                changes,
                database.networkDao().cityStorage()
            ) { recording, _, cities ->

                val visit =
                    database.visitDao().open()

                val totalSegments =
                    database.networkDao()
                        .allSegments()
                        .sumOf { it.lengthMeters }

                val opened =
                    cities.sumOf { it.openedMeters }

                val percent =
                    if (totalSegments > 0) {
                        (opened / totalSegments * 100)
                            .toInt()
                            .coerceIn(0, 100)
                    } else {
                        0
                    }

                val power =
                    getSystemService(
                        PowerManager::class.java
                    )

                DiscoveryStatus(
                    enabled = preferences.getBoolean(
                        "enabled",
                        false
                    ),
                    permissionsGranted =
                        discoveryPermissionsGranted(
                            this@DiscoveryTileService
                        ),
                    recording = recording,
                    openedMeters =
                        visit?.openedMeters?.toInt()
                            ?: 0,
                    percent = percent,
                    batteryExempt =
                        power.isIgnoringBatteryOptimizations(
                            packageName
                        )
                )
            }.collect { status ->
                val model =
                    discoveryTileModel(status)

                if (
                    shouldUpdateDiscoveryTile(
                        panelOpen,
                        previous,
                        model
                    )
                ) {
                    qsTile?.apply {
                        state = model.state
                        label = model.label
                        subtitle = model.subtitle
                        updateTile()
                    }

                    previous = model
                }
            }
        }
    }

    override fun onStopListening() {
        panelOpen = false

        preferences
            .unregisterOnSharedPreferenceChangeListener(
                listener
            )

        listeningJob?.cancel()
        listeningJob = null
        previous = null

        super.onStopListening()
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()

        val intent =
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(
                    android.net.Uri.parse(
                        "udukaart://kaart"
                    )
                )
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                )

        if (Build.VERSION.SDK_INT >= 34) {
            val pending =
                PendingIntent.getActivity(
                    this,
                    1403,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or
                            PendingIntent.FLAG_UPDATE_CURRENT
                )

            startActivityAndCollapse(pending)
        } else {
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        preferences
            .unregisterOnSharedPreferenceChangeListener(
                listener
            )

        scope.cancel()
        super.onDestroy()
    }
}